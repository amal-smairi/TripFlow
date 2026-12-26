@echo off
rem Ouvre une fenetre par microservice. Attendre "Listening on" dans les 4 fenetres.
cd /d "%~dp0"
for %%s in (paiement-service hotel-service vol-service tour-service) do (
  start "%%s" /D "%~dp0%%s" cmd /k "mvnw.cmd clean compile quarkus:dev -Ddebug=false"
)
