# Réservation de tour : saga, pannes et cohérence

`tour-service` est le seul point d'entrée du client. Il appelle les trois autres services en HTTP et ne lit jamais leur base.

```mermaid
flowchart LR
  C[Client] --> T["tour-service :8084<br/>orchestrateur + journal H2"]
  T -->|1. reserver / liberer| V["vol-service :8083"]
  T -->|2. reserver / liberer| H["hotel-service :8082"]
  T -->|3. payer / annuler| P["paiement-service :8081"]
```

## Orchestration : le pattern Saga

Chaque service a sa propre base, donc une transaction unique sur les trois est impossible. La **saga** la remplace par une suite de petites transactions locales. Chacune possède une opération inverse, sa **compensation**.

| Ordre | Étape | Action | Compensation |
|---|---|---|---|
| 1 | Vol | `reserver` | `liberer` |
| 2 | Hôtel | `reserver` | `liberer` |
| 3 | Paiement | `POST /api/paiements` | `POST /api/paiements/reservation/{id}/annulation` |

- **Orchestration plutôt que chorégraphie.** La classe `OrchestrateurTour` dirige tout : l'ordre des étapes se lit à un seul endroit et l'état de chaque réservation est visible.
- **Paiement en dernier.** Le client n'est débité que si le vol et l'hôtel sont réservés.
- **Compensation en ordre inverse.** Si le paiement échoue, on libère l'hôtel, puis le vol.
- **Annulation par le client.** Elle réutilise la même compensation, remboursement compris.

```mermaid
sequenceDiagram
  participant C as Client
  participant T as tour-service
  participant V as vol
  participant H as hotel
  participant P as paiement
  C->>T: POST /api/v1/tours
  T->>V: reserver
  V-->>T: 200
  T->>H: reserver
  H-->>T: 200
  T->>P: POST /api/paiements
  alt paiement accepté
    P-->>T: 200
    T-->>C: 201 CONFIRMEE
  else solde insuffisant
    P-->>T: 201 REFUSE
    T->>H: liberer
    T->>V: liberer
    T-->>C: 409 ANNULEE
  end
```

## Tolérance aux pannes

| Pattern | Réglage | Rôle |
|---|---|---|
| Timeout | 2 s | ne jamais attendre indéfiniment un service |
| Retry | 3 essais, attente croissante avec jitter | absorber une coupure très courte |
| Circuit breaker | ouvert après 3 échecs, pendant 10 s | ne plus appeler un service en panne, puis faire un essai |
| Isolation | un client et un circuit par service | une panne de l'hôtel ne bloque pas les appels au vol |

**Retry selon l'idempotence.** `reserver` (vol, hôtel) n'est réessayé que si la connexion n'a pas pu s'ouvrir. Le paiement et son annulation sont idempotents : ils sont aussi réessayés après un timeout ou un 5xx.

**Traçabilité.** La réservation enregistre `paiementId` et `remboursementId` ; le paiement enregistre `reservationId`. Un paiement au résultat inconnu est annulé par `reservationId`, et un paiement arrivant en retard est alors refusé. Tant que l'annulation n'est pas obtenue, l'étape reste `A_ANNULER`.

| Réponse du service | Ce que l'on sait | Réaction | Code renvoyé |
|---|---|---|---|
| 4xx, sauf 401 | opération refusée | compenser les étapes faites | 409 |
| Connexion impossible | rien n'a été exécuté | réessayer, puis compenser | 503 |
| 401 | jeton de service refusé, rien n'a été exécuté | renouveler le jeton et rejouer une fois, puis compenser | 503 |
| Timeout ou 5xx | résultat inconnu | compenser les étapes sûres, signaler l'autre | 504 |

## Garanties, convergence et cohérence

- **Cohérence à terme, pas isolation.** Pendant quelques instants, une place peut être prise pour une réservation qui sera annulée.
- **Journal de la saga.** L'état de chaque étape est enregistré avant et après chaque appel, dans une base H2 sur disque. Après un arrêt brutal, le service sait où il en était.
- **Convergence.** Au démarrage puis toutes les 5 secondes, `RepriseAutomatique` relance les compensations non terminées.
- **Pas de double réservation.** Une demande renvoyée avec la même `Idempotency-Key` retourne la réservation existante.
- **Pas de double compensation.** Un verrou par réservation empêche deux traitements en parallèle, et une étape annulée n'est jamais annulée deux fois.

| Statut | Signification |
|---|---|
| `EN_COURS` | étapes en cours d'exécution |
| `CONFIRMEE` | vol, hôtel et paiement réussis |
| `EN_COMPENSATION` | il reste des étapes à annuler |
| `ANNULEE` | tout ce qui avait été fait est annulé |
| `A_VERIFIER` | une étape au résultat inconnu demande une vérification humaine |

## Correspondance avec le module SOA

**MSA** : *Architectures en microservices, patrons de conception* (ch. 5, M. R. Haddad). **WS** : *Support de cours Web Services* v2.0, chapitre 4.

| Pattern du cours | Référence | Dans `tour-service` |
|---|---|---|
| SAGA orchestrée | MSA p.3 | appliqué : `OrchestrateurTour` |
| Database per service | MSA p.3 | appliqué : une base par service |
| Communication synchrone requête/réponse | MSA p.2 | appliqué |
| Timeout | MSA p.4, WS §4.3 | appliqué : 2 s |
| Retry | MSA p.4, WS §4.4 | appliqué si la connexion échoue : attente croissante avec jitter |
| Circuit breaker | MSA p.4, WS §4.4 | appliqué : classe `Disjoncteur` (sans MicroProfile Fault Tolerance) |
| Bulkhead | MSA p.5 | partiel : un client et un circuit par service, sans limite de concurrence |
| Idempotency-Key | WS §4.6 | partiel : à l’entrée de `tour-service` seulement |
| Traitement différé, 202 Accepted | WS §4.7 | partiel : réservation ou annulation non terminée |
| Fallback | MSA p.5 | non implémenté (`A_VERIFIER` évite seulement d’annoncer un faux succès) |
| Health check | MSA p.5 | appliqué : `/q/health` |
| Rate limiting | MSA p.5 | non implémenté |
| Chorégraphie, Transactional outbox, Inbox | MSA p.3-4 | non utilisés : aucun broker de messages |

## Limites connues

- **Résultat inconnu.** `A_VERIFIER` existe encore parce que les services vol et hôtel n'acceptent pas de clé d'idempotence. S'ils l'acceptaient, l'orchestrateur pourrait réessayer sans risque.
- **Une seule instance.** Le verrou est en mémoire : plusieurs instances de `tour-service` demanderaient un verrou en base.
- **Montant fourni par le client.** Les services vol et hôtel ne gèrent pas encore de prix.

[Retour au README](../README.md)
