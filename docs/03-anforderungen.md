# Anforderungen

| Datum | Karte | Anforderung | Analyse | Stand |
|-------|-------|-------------|---------|-------|
| 02.01.2027 | 3460 | Datenschutz und Impressum schon vor der Anmeldung erreichbar | `/login.html` springt sofort zur Seite «Demo identity provider», nur die sehen Besucher. Sie zeigt darum selbst `plaintext.oberflaeche.links` | umgesetzt mit der nächsten Version |
| 24.12.2026 | 3108 | «Projekt im Raum» zeigt in der Demo sofort ein Beispiel | `DemoDateien` schreibt vier Diagramme auf drei Stockwerken, die Seite steht in `demo.erlaubte-seiten` der Instanz | umgesetzt mit 1.6.23 |
| 23.12.2026 | 3056 | Schutz der Demo auch für eine zweite öffentliche Instanz nutzbar machen | Nur verschoben, gleiche Pakete und Regeln | umgesetzt mit 1.6.0 |
| 22.12.2026 | 3032 | Präsentationen und Anforderungen aus der Demo entfernen | Kein anderes Modul der Demo hängt daran | live |
| 22.12.2026 | 3032 | Werkzeuge › Dateien lauffähig, mit Beispieldateien | root bekommt die Rolle `files`, Dateien sind für Besucher nur lesbar | live |
| 22.12.2026 | 3032 | Diagramme für beide Mandate vorkonfiguriert, mit Beispiel | `DemoDateien` schreibt Einstellung und Beispiel, user bekommt die Rolle `drawio` | live |
| 22.12.2026 | 3032 | Doppelklick auf ein Diagramm öffnet den Editor | Alias im Seitenwächter fehlte (Konfiguration der Instanz) | live |
| 22.12.2026 | 3032 | Ganze Demo jede Nacht von aussen zurücksetzen | Marker und `start.sh` bleiben, Auslöser ist ein Cron ausserhalb der Demo | live, von Hand geprüft 22.12.2026 12:10 |
