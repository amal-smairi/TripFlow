# Preuve d'execution - scenarios normaux

Execute le 2026-12-26T23:15:21

## 1. Reservation reussie

- HTTP 201 (attendu 201), statut CONFIRMEE (attendu CONFIRMEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"chambreId":"88c1a607-27a3-42c1-9ee8-2a6cd6cd3b18","cleIdempotence":"3dbdece8-da62-43f2-896c-d02e0e69adae","clientId":"435aa606-af46-4664-891c-a76fd942ae9b","compteId":"872e9d65-a52f-4937-8c71-ae8e0dc64c4c","creeLe":"2026-12-26T22:15:23.803076Z","etatHotel":"FAITE","etatPaiement":"FAITE","etatVol":"FAITE","id":"cb94f30d-6c8b-475c-83ba-a0a2dc5d9571","montant":300,"paiementConfirme":true,"paiementId":"81ba5e06-d9df-4bd5-951f-ea16705de556","statut":"CONFIRMEE","volId":"40471a54-19b6-4a9b-8dd7-ff1b480af751"}
```

## 2. Meme requete renvoyee avec la meme Idempotency-Key : rien n'est refait

- HTTP 200 (attendu 200), statut CONFIRMEE (attendu CONFIRMEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"chambreId":"88c1a607-27a3-42c1-9ee8-2a6cd6cd3b18","cleIdempotence":"3dbdece8-da62-43f2-896c-d02e0e69adae","clientId":"435aa606-af46-4664-891c-a76fd942ae9b","compteId":"872e9d65-a52f-4937-8c71-ae8e0dc64c4c","creeLe":"2026-12-26T22:15:23.803076Z","etatHotel":"FAITE","etatPaiement":"FAITE","etatVol":"FAITE","id":"cb94f30d-6c8b-475c-83ba-a0a2dc5d9571","montant":300.00,"paiementConfirme":true,"paiementId":"81ba5e06-d9df-4bd5-951f-ea16705de556","statut":"CONFIRMEE","volId":"40471a54-19b6-4a9b-8dd7-ff1b480af751"}
```

## 3. Solde insuffisant : hotel et vol sont liberes

- HTTP 409 (attendu 409), statut ANNULEE (attendu ANNULEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"causeEchec":"REFUS_METIER","chambreId":"88c1a607-27a3-42c1-9ee8-2a6cd6cd3b18","clientId":"435aa606-af46-4664-891c-a76fd942ae9b","compteId":"872e9d65-a52f-4937-8c71-ae8e0dc64c4c","creeLe":"2026-12-26T22:15:24.174946Z","etatHotel":"ANNULEE","etatPaiement":"REFUSEE","etatVol":"ANNULEE","id":"75398f31-f924-4ce5-a78b-b23befe462dd","montant":5000,"motif":"paiement : REFUSE (solde insuffisant ?)","paiementConfirme":false,"paiementId":"a27e7178-507e-455f-81ee-efed238ac8c5","statut":"ANNULEE","volId":"40471a54-19b6-4a9b-8dd7-ff1b480af751"}
```

## 4. Plus de chambre : le vol est libere, le compte n'est pas touche

- HTTP 409 (attendu 409), statut ANNULEE (attendu ANNULEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"causeEchec":"REFUS_METIER","chambreId":"08aa531c-c39c-4865-86a4-acaa95543c98","clientId":"435aa606-af46-4664-891c-a76fd942ae9b","compteId":"872e9d65-a52f-4937-8c71-ae8e0dc64c4c","creeLe":"2026-12-26T22:15:24.271567Z","etatHotel":"REFUSEE","etatPaiement":"NON_FAITE","etatVol":"ANNULEE","id":"a0b8584d-27a1-4ae2-80b2-05b03a69eee4","montant":300,"motif":"hotel : plus de chambre disponible","paiementConfirme":false,"statut":"ANNULEE","volId":"40471a54-19b6-4a9b-8dd7-ff1b480af751"}
```

## 5. Annulation par le client : tout est rendu

- HTTP 200 (attendu 200), statut ANNULEE (attendu ANNULEE)
- sieges : 5 (attendu 5), chambres : 5 (attendu 5), solde : 1000.00 (attendu 1000.0)
- CONFORME

```json
{"chambreId":"88c1a607-27a3-42c1-9ee8-2a6cd6cd3b18","cleIdempotence":"3dbdece8-da62-43f2-896c-d02e0e69adae","clientId":"435aa606-af46-4664-891c-a76fd942ae9b","compteId":"872e9d65-a52f-4937-8c71-ae8e0dc64c4c","creeLe":"2026-12-26T22:15:23.803076Z","etatHotel":"ANNULEE","etatPaiement":"ANNULEE","etatVol":"ANNULEE","id":"cb94f30d-6c8b-475c-83ba-a0a2dc5d9571","montant":300.00,"motif":"annulation demandee par le client","paiementConfirme":true,"paiementId":"81ba5e06-d9df-4bd5-951f-ea16705de556","remboursementId":"d244869b-e62d-49a0-ade0-65a96dd421bb","statut":"ANNULEE","volId":"40471a54-19b6-4a9b-8dd7-ff1b480af751"}
```

## Trace du paiement de la reservation 1
[{"compteId":"872e9d65-a52f-4937-8c71-ae8e0dc64c4c","datePaiement":"2026-12-26T22:15:24.069127Z","description":"reservation de tour cb94f30d-6c8b-475c-83ba-a0a2dc5d9571","id":"81ba5e06-d9df-4bd5-951f-ea16705de556","methodePaiement":"SOLDE_COMPTE","montant":300.00,"reservationId":"cb94f30d-6c8b-475c-83ba-a0a2dc5d9571","statut":"REMBOURSE"}]

## Authentification

| Verification | Attendu | Obtenu | |
|---|---|---|---|
| Reserver sans jeton | 401 | 401 | CONFORME |
| Reserver avec un jeton falsifie | 401 | 401 | CONFORME |
| Mot de passe incorrect | 401 | 401 | CONFORME |
| Lire la reservation d'un autre client | 403 | 403 | CONFORME |
| Annuler la reservation d'un autre client | 403 | 403 | CONFORME |
| Consulter le compte d'un autre client | 403 | 403 | CONFORME |
| Payer avec le compte d'un autre client (tout est annule) | 409 | 409 | CONFORME |
| Client qui credite son compte | 403 | 403 | CONFORME |
| Client qui debite sans passer par la saga | 403 | 403 | CONFORME |
| Client qui prend une place directement | 403 | 403 | CONFORME |
| Consulter les vols sans jeton | 200 | 200 | CONFORME |
| Renouveler les jetons | 200 | 200 | CONFORME |
| Utiliser le nouveau jeton | 200 | 200 | CONFORME |
| Se deconnecter | 204 | 204 | CONFORME |
| Renouveler apres la deconnexion | 401 | 401 | CONFORME |

Apres ces refus : solde 1000.00 (attendu 1000), sieges 5 (attendu 5) - CONFORME

**Resultat : tous les scenarios sont conformes.**
