# Sicherheit

- **Konten:** root, admin, user, extra sind öffentlich, auch ihre Passwörter. Jeder Besucher kann als root arbeiten. Mit `demo.alle-konten=true` sind alle Konten der Instanz so geschützt, nicht nur diese vier.
- **Schreibschutz:** `DemoWriteGuard` lehnt Änderungen an Einstellungen, Tokens, Freigabe-Links, Anmeldung und den
  Demo-Konten ab. `DemoBlockedViewsFilter` sperrt die Seiten dazu. Upload-Links von files ab 1.6 schreiben per JDBC am
  `DemoWriteGuard` vorbei, darum sperrt der Filter ihre Seite `files-links` und das Hochladen ohne Anmeldung.
  Ebenso die Seite `skripte` samt Herunterladen und Baseline (Karte 3439): plaintext-modul-skripte speichert auch per JDBC.
- **App-Tokens (Karte 3095):** Ausgenommen sind neue Tokens mit Namen `ui:…`, die eine App sich beim Öffnen selbst ausstellt. root nimmt sie
  nur auf Pfaden unter `ui-token-url-patterns` an, nie an `/mcp`. Die Seiten, auf denen man ein Token benennen kann, sind gesperrt.
- **MCP:** Der Server steckt in der Hülle, `/mcp` antwortet auch einer Browser-Sitzung mit CSRF-Token. Die Werkzeuge
  verlangen einen Token-Scope, der Filter sperrt `/mcp` zusätzlich ganz.
- **Ablage:** ein Ordner im eigenen Datenverzeichnis, keine Verbindung nach aussen. `DemoSchranke` erlaubt nur Notizen
  (`.md`) und Diagramme (`.drawio`, `.svg`, `.png`, `.xml`), 2 MB je Datei, 50 MB und 2000 Einträge gesamt. Dateien sind nur
  lesbar, HTML kommt nie hinein. SVG liefert drawio mit `sandbox` und `nosniff` aus.
- **Daten:** nur erfundene Beispieldaten. Was Besucher eingeben, sehen andere Besucher bis zum nächsten Zurücksetzen.
- **Geheimnisse:** nur in der Umgebung der Instanz (Vault), keine im Repo.
- **Bekanntes Risiko:** Ein Besucher kann den Ordner der Diagramme umstellen. Danach lassen sich in diesem Mandat keine
  Diagramme mehr speichern, bis die Demo zurückgesetzt wird.
