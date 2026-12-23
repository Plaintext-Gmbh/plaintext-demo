# Anforderungen

| Datum | Karte | Anforderung | Analyse | Stand |
|-------|-------|-------------|---------|-------|
| 23.12.2026 | 3056 | Schutz der Demo auch für eine zweite öffentliche Instanz nutzbar machen | Nur verschoben, gleiche Pakete und Regeln | umgesetzt, nicht released |
| 22.12.2026 | 3032 | Präsentationen und Anforderungen aus der Demo entfernen | Kein anderes Modul der Demo hängt daran | live |
| 22.12.2026 | 3032 | Werkzeuge › Dateien lauffähig, mit Beispieldateien | root bekommt die Rolle `files`, Dateien sind für Besucher nur lesbar | live |
| 22.12.2026 | 3032 | Diagramme für beide Mandate vorkonfiguriert, mit Beispiel | `DemoDateien` schreibt Einstellung und Beispiel, user bekommt die Rolle `drawio` | live |
| 22.12.2026 | 3032 | Doppelklick auf ein Diagramm öffnet den Editor | Alias im Seitenwächter fehlte (Konfiguration der Instanz) | live |
| 22.12.2026 | 3032 | Ganze Demo jede Nacht von aussen zurücksetzen | Marker und `start.sh` bleiben, Auslöser ist ein Cron ausserhalb der Demo | live, von Hand geprüft 22.12.2026 12:10 |
