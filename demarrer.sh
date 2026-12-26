#!/bin/sh
# Demarre les 5 microservices ; Ctrl+C les arrete tous. Journaux dans /tmp.
#   ./demarrer.sh          HTTP,  ports 8081 a 8085
#   ./demarrer.sh https    HTTPS, ports 8441 a 8445 (certificat local cree au premier lancement)
cd "$(dirname "$0")" || exit 1
profil=
if [ "$1" = https ]; then
  "${JAVA_HOME:+$JAVA_HOME/bin/}java" scripts/Certificats.java || exit 1
  profil=-Dquarkus.profile=https
  JAVA_TOOL_OPTIONS="$JAVA_TOOL_OPTIONS '-Djavax.net.ssl.trustStore=$HOME/tripflow/tls/confiance.jks'"
  export JAVA_TOOL_OPTIONS
fi
trap 'kill 0' INT TERM
for s in auth-service paiement-service hotel-service vol-service tour-service; do
  (cd "$s" && sh ./mvnw clean compile quarkus:dev -Ddebug=false $profil > "/tmp/$s.log" 2>&1 < /dev/null) &
  echo "$s : journal dans /tmp/$s.log"
done
wait
