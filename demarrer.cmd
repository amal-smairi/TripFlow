@echo off
rem Ouvre une fenetre par microservice. Attendre "Listening on" dans les 5 fenetres.
rem   demarrer.cmd          HTTP,  ports 8081 a 8085
rem   demarrer.cmd https    HTTPS, ports 8441 a 8445 (certificat local cree au premier lancement)
cd /d "%~dp0"
set PROFIL=
if /i not "%~1"=="https" goto lancer
java scripts/Certificats.java || exit /b 1
set PROFIL=-Dquarkus.profile=https
set JAVA_TOOL_OPTIONS='-Djavax.net.ssl.trustStore=%USERPROFILE%\tripflow\tls\confiance.jks'
:lancer
for %%s in (auth-service paiement-service hotel-service vol-service tour-service) do (
  start "%%s" /D "%~dp0%%s" cmd /k "mvnw.cmd clean compile quarkus:dev -Ddebug=false %PROFIL%"
)
