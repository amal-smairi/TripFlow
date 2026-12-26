# Preuve d'execution - paiement-service arrete

Execute le 2026-12-26T14:13:30

## Paiement arrete : vol et hotel sont liberes

- HTTP 503 (attendu 503), statut ANNULEE (attendu ANNULEE)
- sieges : 5 (attendu 5), chambres : 5 (attendu 5)
- CONFORME

```json
{"causeEchec":"SERVICE_INDISPONIBLE","chambreId":"e5be86be-6a0b-4b29-8426-aa17f98e0eaf","compteId":"6c169bc8-e4c8-4529-b39b-210fdf1a5f5d","creeLe":"2026-12-26T13:13:30.215170800Z","etatHotel":"ANNULEE","etatPaiement":"NON_FAITE","etatVol":"ANNULEE","id":"15d1eae6-ab42-43d5-8d4f-64fd1926df5f","montant":300,"motif":"service paiement injoignable","statut":"ANNULEE","volId":"fe85e0bb-f88b-407a-a80c-8c9e9a7406cd"}
```

**Resultat : tous les scenarios sont conformes.**
