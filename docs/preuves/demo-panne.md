# Preuve d'execution - paiement-service arrete

Execute le 2026-12-26T23:17:09

## Paiement arrete : vol et hotel sont liberes

- HTTP 503 (attendu 503), statut ANNULEE (attendu ANNULEE)
- sieges : 5 (attendu 5), chambres : 5 (attendu 5)
- CONFORME

```json
{"causeEchec":"SERVICE_INDISPONIBLE","chambreId":"d00915bb-e9b6-4a91-841d-441db84b9476","clientId":"d44dba82-ef49-47e0-aa61-8b29562a042f","compteId":"5bb58275-b3c5-4d47-ad10-79091339cd84","creeLe":"2026-12-26T22:17:10.686417Z","etatHotel":"ANNULEE","etatPaiement":"NON_FAITE","etatVol":"ANNULEE","id":"bd2a53d7-7211-4c94-93a2-3ea937d39317","montant":300,"motif":"service paiement injoignable","paiementConfirme":false,"statut":"ANNULEE","volId":"bb56bb38-3625-49c4-a882-e0a609fbcc0c"}
```

**Resultat : tous les scenarios sont conformes.**
