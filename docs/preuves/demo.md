# Preuve d'execution - scenarios normaux

Execute le 2026-12-26T21:49:41

## 1. Reservation reussie

- HTTP 201 (attendu 201), statut CONFIRMEE (attendu CONFIRMEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"chambreId":"0d877770-2010-4803-89d2-d428a133b56e","cleIdempotence":"ff9852a0-ae67-4169-9de0-754f896cf9b9","compteId":"48f89279-1f38-45a0-aaa3-a7710cb7bafb","creeLe":"2026-12-26T20:49:44.373543100Z","etatHotel":"FAITE","etatPaiement":"FAITE","etatVol":"FAITE","id":"852fdc44-bccf-4f66-ab35-122f85ab490b","montant":300,"paiementConfirme":true,"paiementId":"1e504320-35c2-4606-bb11-afa71d909862","statut":"CONFIRMEE","volId":"667b1df6-bfdc-43da-899e-864dff86e7da"}
```

## 2. Meme requete renvoyee avec la meme Idempotency-Key : rien n'est refait

- HTTP 200 (attendu 200), statut CONFIRMEE (attendu CONFIRMEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"chambreId":"0d877770-2010-4803-89d2-d428a133b56e","cleIdempotence":"ff9852a0-ae67-4169-9de0-754f896cf9b9","compteId":"48f89279-1f38-45a0-aaa3-a7710cb7bafb","creeLe":"2026-12-26T20:49:44.373543Z","etatHotel":"FAITE","etatPaiement":"FAITE","etatVol":"FAITE","id":"852fdc44-bccf-4f66-ab35-122f85ab490b","montant":300.00,"paiementConfirme":true,"paiementId":"1e504320-35c2-4606-bb11-afa71d909862","statut":"CONFIRMEE","volId":"667b1df6-bfdc-43da-899e-864dff86e7da"}
```

## 3. Solde insuffisant : hotel et vol sont liberes

- HTTP 409 (attendu 409), statut ANNULEE (attendu ANNULEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"causeEchec":"REFUS_METIER","chambreId":"0d877770-2010-4803-89d2-d428a133b56e","compteId":"48f89279-1f38-45a0-aaa3-a7710cb7bafb","creeLe":"2026-12-26T20:49:45.218947400Z","etatHotel":"ANNULEE","etatPaiement":"REFUSEE","etatVol":"ANNULEE","id":"5e454f52-4025-4457-8318-cce8287a9ddf","montant":5000,"motif":"paiement : REFUSE (solde insuffisant ?)","paiementConfirme":false,"paiementId":"3117e330-6f95-470d-8713-df8c6f873e55","statut":"ANNULEE","volId":"667b1df6-bfdc-43da-899e-864dff86e7da"}
```

## 4. Plus de chambre : le vol est libere, le compte n'est pas touche

- HTTP 409 (attendu 409), statut ANNULEE (attendu ANNULEE)
- sieges : 4 (attendu 4), chambres : 4 (attendu 4), solde : 700.00 (attendu 700.0)
- CONFORME

```json
{"causeEchec":"REFUS_METIER","chambreId":"72d268ac-a4b0-4235-8714-da6f73ade9ec","compteId":"48f89279-1f38-45a0-aaa3-a7710cb7bafb","creeLe":"2026-12-26T20:49:45.611941900Z","etatHotel":"REFUSEE","etatPaiement":"NON_FAITE","etatVol":"ANNULEE","id":"52233c21-7095-40bb-a935-83c325654211","montant":300,"motif":"hotel : plus de chambre disponible","paiementConfirme":false,"statut":"ANNULEE","volId":"667b1df6-bfdc-43da-899e-864dff86e7da"}
```

## 5. Annulation par le client : tout est rendu

- HTTP 200 (attendu 200), statut ANNULEE (attendu ANNULEE)
- sieges : 5 (attendu 5), chambres : 5 (attendu 5), solde : 1000.00 (attendu 1000.0)
- CONFORME

```json
{"chambreId":"0d877770-2010-4803-89d2-d428a133b56e","cleIdempotence":"ff9852a0-ae67-4169-9de0-754f896cf9b9","compteId":"48f89279-1f38-45a0-aaa3-a7710cb7bafb","creeLe":"2026-12-26T20:49:44.373543Z","etatHotel":"ANNULEE","etatPaiement":"ANNULEE","etatVol":"ANNULEE","id":"852fdc44-bccf-4f66-ab35-122f85ab490b","montant":300.00,"motif":"annulation demandee par le client","paiementConfirme":true,"paiementId":"1e504320-35c2-4606-bb11-afa71d909862","remboursementId":"711b9b38-7bfe-452c-8176-40f62d1dd197","statut":"ANNULEE","volId":"667b1df6-bfdc-43da-899e-864dff86e7da"}
```

## Trace du paiement de la reservation 1
[{"compteId":"48f89279-1f38-45a0-aaa3-a7710cb7bafb","datePaiement":"2026-12-26T20:49:44.962939Z","description":"reservation de tour 852fdc44-bccf-4f66-ab35-122f85ab490b","id":"1e504320-35c2-4606-bb11-afa71d909862","methodePaiement":"SOLDE_COMPTE","montant":300.00,"reservationId":"852fdc44-bccf-4f66-ab35-122f85ab490b","statut":"REMBOURSE"}]

**Resultat : tous les scenarios sont conformes.**
