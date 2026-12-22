# Umfang

plaintext-demo macht aus der Hülle plaintext-root die öffentliche Demo https://demo.plaintext.ch. Zwei Module:

- `plaintext-z-demo-daten`: Demo-Konten, Beispieldaten, Notizen, Dateien und Diagramme, Schreibschutz, H2-Anpassung der Migrationen.
- `plaintext-z-demo-oauth-mock`: Anmeldedienst der Demo (OIDC), nur für die vier Demo-Konten.

**Nicht dabei:** echte Kundendaten, Verbindungen zu anderen Instanzen, Präsentationen und Anforderungen (seit Karte 3032
nicht mehr in der Auswahl). Das nächtliche Zurücksetzen liegt ausserhalb, in `plaintext-devops/demo-reset`.
