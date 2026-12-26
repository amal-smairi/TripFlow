#!/bin/sh
# Demarre les 4 microservices ; Ctrl+C les arrete tous. Journaux dans /tmp.
cd "$(dirname "$0")" || exit 1
trap 'kill 0' INT TERM
for s in paiement-service hotel-service vol-service tour-service; do
  (cd "$s" && sh ./mvnw clean compile quarkus:dev -Ddebug=false > "/tmp/$s.log" 2>&1 < /dev/null) &
  echo "$s : journal dans /tmp/$s.log"
done
wait
