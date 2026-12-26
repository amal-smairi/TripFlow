# Preuve d'execution - scenarios normaux

Execute le 2026-12-26T14:11:59

## 1. Reservation reussie

- HTTP 201 (attendu 201), statut CONFIRMEE (attendu CONFIRMEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"chambreId":"0e180ec2-e2c7-4cb9-95f8-8d46b7e96e26","cleIdempotence":"c46ddd25-5e8b-4d59-b590-a6c5a36f7796","compteId":"227d7189-35ac-44ff-9817-25a50fd56f6b","creeLe":"2026-12-26T13:12:01.706907500Z","etatHotel":"FAITE","etatPaiement":"FAITE","etatVol":"FAITE","id":"ce94ed82-62e4-42ec-99f9-f6ea68cabe80","montant":300,"statut":"CONFIRMEE","volId":"7de355a5-cc00-4dd6-b9ee-80dbf4b26b2d"}
```

## 2. Meme requete renvoyee avec la meme Idempotency-Key : rien n'est refait

- HTTP 200 (attendu 200), statut CONFIRMEE (attendu CONFIRMEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"chambreId":"0e180ec2-e2c7-4cb9-95f8-8d46b7e96e26","cleIdempotence":"c46ddd25-5e8b-4d59-b590-a6c5a36f7796","compteId":"227d7189-35ac-44ff-9817-25a50fd56f6b","creeLe":"2026-12-26T13:12:01.706908Z","etatHotel":"FAITE","etatPaiement":"FAITE","etatVol":"FAITE","id":"ce94ed82-62e4-42ec-99f9-f6ea68cabe80","montant":300.00,"statut":"CONFIRMEE","volId":"7de355a5-cc00-4dd6-b9ee-80dbf4b26b2d"}
```

## 3. Solde insuffisant : hotel et vol sont liberes

- HTTP 409 (attendu 409), statut ANNULEE (attendu ANNULEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"causeEchec":"REFUS_METIER","chambreId":"0e180ec2-e2c7-4cb9-95f8-8d46b7e96e26","compteId":"227d7189-35ac-44ff-9817-25a50fd56f6b","creeLe":"2026-12-26T13:12:02.412929600Z","etatHotel":"ANNULEE","etatPaiement":"REFUSEE","etatVol":"ANNULEE","id":"eb3948aa-e50b-4126-ae94-9df9fd7d6c52","montant":5000,"motif":"paiement : solde insuffisant","statut":"ANNULEE","volId":"7de355a5-cc00-4dd6-b9ee-80dbf4b26b2d"}
```

## 4. Plus de chambre : le vol est libere, le compte n'est pas touche

- HTTP 409 (attendu 409), statut ANNULEE (attendu ANNULEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"causeEchec":"REFUS_METIER","chambreId":"a5affc75-3585-4eeb-b11b-d3cdf617a0d5","compteId":"227d7189-35ac-44ff-9817-25a50fd56f6b","creeLe":"2026-12-26T13:12:02.631360200Z","etatHotel":"REFUSEE","etatPaiement":"NON_FAITE","etatVol":"ANNULEE","id":"9e5ecf5f-d792-4c54-ae2c-ca3a51aaf13a","montant":300,"motif":"hotel : plus de chambre disponible","statut":"ANNULEE","volId":"7de355a5-cc00-4dd6-b9ee-80dbf4b26b2d"}
```

## 5. Annulation par le client : tout est rendu

- HTTP 200 (attendu 200), statut ANNULEE (attendu ANNULEE)
- sieges : 5 (attendu 5), chambres : 5 (attendu 5), solde : 1000.00 (attendu 1000.0)
- CONFORME

```json
{"chambreId":"0e180ec2-e2c7-4cb9-95f8-8d46b7e96e26","cleIdempotence":"c46ddd25-5e8b-4d59-b590-a6c5a36f7796","compteId":"227d7189-35ac-44ff-9817-25a50fd56f6b","creeLe":"2026-12-26T13:12:01.706908Z","etatHotel":"ANNULEE","etatPaiement":"ANNULEE","etatVol":"ANNULEE","id":"ce94ed82-62e4-42ec-99f9-f6ea68cabe80","montant":300.00,"motif":"annulation demandee par le client","statut":"ANNULEE","volId":"7de355a5-cc00-4dd6-b9ee-80dbf4b26b2d"}
```

**Resultat : tous les scenarios sont conformes.**
