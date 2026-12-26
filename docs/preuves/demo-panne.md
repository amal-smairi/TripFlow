# Preuve d'execution - paiement-service arrete

Execute le 2026-12-26T21:52:11

## Paiement arrete : vol et hotel sont liberes

- HTTP 503 (attendu 503), statut ANNULEE (attendu ANNULEE)
- sieges : 5 (attendu 5), chambres : 5 (attendu 5)
- CONFORME

```json
{"causeEchec":"SERVICE_INDISPONIBLE","chambreId":"46fb88ca-36ba-4451-90c2-b37285ab8a62","compteId":"8e792f59-a17b-4712-a53d-ec91754ccbba","creeLe":"2026-12-26T20:52:11.888956200Z","etatHotel":"ANNULEE","etatPaiement":"NON_FAITE","etatVol":"ANNULEE","id":"ebbc9ddb-71f1-45b2-b5e1-6213afa7a608","montant":300,"motif":"service paiement injoignable","paiementConfirme":false,"statut":"ANNULEE","volId":"af0eab19-0d97-4234-a0f3-b78d3d034878"}
```

**Resultat : tous les scenarios sont conformes.**
