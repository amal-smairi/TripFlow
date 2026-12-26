# Preuve d'execution - scenarios normaux

Execute le 2026-12-26T20:18:47

## 1. Reservation reussie

- HTTP 201 (attendu 201), statut CONFIRMEE (attendu CONFIRMEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"chambreId":"afb0e5c4-fa22-435a-b200-0b6275bd7ab4","cleIdempotence":"0f5d0da4-7355-4612-991b-162e0760d733","compteId":"42d4c415-b9a8-4ad5-a472-e3158d017725","creeLe":"2026-12-26T19:18:50.186120200Z","etatHotel":"FAITE","etatPaiement":"FAITE","etatVol":"FAITE","id":"64bae65f-3f62-4eb8-a665-9a102a9057ba","montant":300,"statut":"CONFIRMEE","volId":"397a2740-fbb2-45fa-9220-76b2a32ecf3c"}
```

## 2. Meme requete renvoyee avec la meme Idempotency-Key : rien n'est refait

- HTTP 200 (attendu 200), statut CONFIRMEE (attendu CONFIRMEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"chambreId":"afb0e5c4-fa22-435a-b200-0b6275bd7ab4","cleIdempotence":"0f5d0da4-7355-4612-991b-162e0760d733","compteId":"42d4c415-b9a8-4ad5-a472-e3158d017725","creeLe":"2026-12-26T19:18:50.186120Z","etatHotel":"FAITE","etatPaiement":"FAITE","etatVol":"FAITE","id":"64bae65f-3f62-4eb8-a665-9a102a9057ba","montant":300.00,"statut":"CONFIRMEE","volId":"397a2740-fbb2-45fa-9220-76b2a32ecf3c"}
```

## 3. Solde insuffisant : hotel et vol sont liberes

- HTTP 409 (attendu 409), statut ANNULEE (attendu ANNULEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"causeEchec":"REFUS_METIER","chambreId":"afb0e5c4-fa22-435a-b200-0b6275bd7ab4","compteId":"42d4c415-b9a8-4ad5-a472-e3158d017725","creeLe":"2026-12-26T19:18:50.903979500Z","etatHotel":"ANNULEE","etatPaiement":"REFUSEE","etatVol":"ANNULEE","id":"2841dac3-26de-48aa-9b3c-bfb41bb736b6","montant":5000,"motif":"paiement : solde insuffisant","statut":"ANNULEE","volId":"397a2740-fbb2-45fa-9220-76b2a32ecf3c"}
```

## 4. Plus de chambre : le vol est libere, le compte n'est pas touche

- HTTP 409 (attendu 409), statut ANNULEE (attendu ANNULEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"causeEchec":"REFUS_METIER","chambreId":"5799617f-4116-4bf0-ab8e-d115801947ee","compteId":"42d4c415-b9a8-4ad5-a472-e3158d017725","creeLe":"2026-12-26T19:18:51.083979400Z","etatHotel":"REFUSEE","etatPaiement":"NON_FAITE","etatVol":"ANNULEE","id":"b1bdf337-e34b-4be1-8155-ef4bc7fafe74","montant":300,"motif":"hotel : plus de chambre disponible","statut":"ANNULEE","volId":"397a2740-fbb2-45fa-9220-76b2a32ecf3c"}
```

## 5. Annulation par le client : tout est rendu

- HTTP 200 (attendu 200), statut ANNULEE (attendu ANNULEE)
- sieges : 5 (attendu 5), chambres : 5 (attendu 5), solde : 1000.00 (attendu 1000.0)
- CONFORME

```json
{"chambreId":"afb0e5c4-fa22-435a-b200-0b6275bd7ab4","cleIdempotence":"0f5d0da4-7355-4612-991b-162e0760d733","compteId":"42d4c415-b9a8-4ad5-a472-e3158d017725","creeLe":"2026-12-26T19:18:50.186120Z","etatHotel":"ANNULEE","etatPaiement":"ANNULEE","etatVol":"ANNULEE","id":"64bae65f-3f62-4eb8-a665-9a102a9057ba","montant":300.00,"motif":"annulation demandee par le client","statut":"ANNULEE","volId":"397a2740-fbb2-45fa-9220-76b2a32ecf3c"}
```

**Resultat : tous les scenarios sont conformes.**
