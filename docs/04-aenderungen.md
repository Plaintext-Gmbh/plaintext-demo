# Änderungen

| Datum | Version | Karte | Was und warum |
|-------|---------|-------|---------------|
| 24.12.2026 | 1.6.23 | 3108 | Vier Beispiel-Diagramme des erfundenen Projekts «Bike shop» für «Projekt im Raum», in beiden Mandaten, je mit fertigem Bild im Jar. Braucht drawio mit den Spalten `projekt` und `stockwerk` (ab 3.3.7), sinnvoll ab 3.4.0: vorher schneidet die Übersicht das oberste Stockwerk ab. Linie ab 1.6.2, ohne Karte 3095 |
| 23.12.2026 | 1.6.22 | 3130 | `plaintext-z-demo-daten` ist nicht mehr an eine drawio-Fassung gebunden: `DemoDateien` schreibt Einstellung und Beispiel per SQL, drawio steht nur noch im Scope `test`. Die Instanz wechselt drawio ohne neues Demo-Release. Das Bild des Beispiels liegt fertig im Jar |
| 23.12.2026 | 1.6.21 | 3124 | drawio 3.3.10 (mit files 1.7.1). In der Instanz nur zusammen mit dieser Version wechseln. Linie ab 1.6.2 wie 1.6.20 |
| 23.12.2026 | 1.6.20 | 3072, 3103 | drawio 3.3.9 (mit files 1.7.0: jeder Ordner der Ablage gehört genau einem Login) und plaintext-modul-demo 1.0.2. In der Instanz nur zusammen mit dieser Version wechseln. Eigene Linie ab 1.6.2 für demo.plaintext.ch: **1.6.3 (Karte 3095, Tokens `ui:…`) ist hier nicht enthalten.** Das nächste Release ab `main` ist 1.7.0 oder höher |
| 23.12.2026 | 1.6.2 | 3045 | drawio 3.3.6 (mit files 1.6.2) und notizen 1.4.3: Seiten auf der UI-Grundlage. In der Instanz nur zusammen mit dieser Version wechseln |
| 23.12.2026 | 1.6.0 | 3056 | Neues Modul `plaintext-z-demo-schutz`: Schreibschutz, ausgeschaltete Seiten und H2 aus `plaintext-z-demo-daten` herausgelöst, damit eine zweite öffentliche Demo sie ohne die Beispieldaten nutzen kann. `plaintext-z-demo-daten` zieht das Modul mit. Schalter `demo.selbst-startbar` (Vorgabe true) für den Hinweis «selber starten», `demo.erlaubte-seiten` (Vorgabe leer) für eine Liste erlaubter Seiten. Die freie Links-Seite von `plaintext-z-links` ist nur lesbar |
| 23.12.2026 | 1.5.5 | 3056 | Seiten zum Einrichten und Betreiben der Instanz sind in der Demo ausgeschaltet (Module, Konten, Rollen, Mandate, Einstellungen, Übersetzungen, Mailvorlagen, Aufgaben, Betriebsdaten) |
| 23.12.2026 | 1.5.4 | 3056 | Regeln für Seiten ohne Nutzen in der Demo ergänzt: Menü je Mandant, Mandantenlöschung und Diagnose |
| 22.12.2026 | 1.5.3 | 3032 | Nur Versionen: root 3.180.0, Jackson 3.3.1, Spring Security 7.2.1 |
| 22.12.2026 | 1.5.2 | 3032 | drawio 3.3.5: Meldungen und Hinweis der Editor-Seite in der Sprache des Besuchers |
| 22.12.2026 | 1.5.1 | 3032 | drawio 3.3.4 mit files 1.6.1: Diagramme und Startseite in der Sprache des Besuchers. drawio braucht neu kontakte-api 3.2.0 in der Ablage «demo» |
| 22.12.2026 | 1.5.1 | 3032 | Upload-Links von files ab 1.6 gesperrt (Seite und Hochladen), `/mcp` gesperrt, gesperrte Seiten auch in kodierter Schreibweise |
| 22.12.2026 | 1.5.1 | 3032 | Modul-Doku ergänzt, im Jar unter `META-INF/plaintext-doku` |
| 22.12.2026 | 1.5.0 | 3032 | `DemoSchranke` und `DemoDateien`, Rollen `files` (root) und `drawio` (user), root 3.163.0 wie die Hülle der Demo |

Ältere Änderungen stehen in der Git-Geschichte.
