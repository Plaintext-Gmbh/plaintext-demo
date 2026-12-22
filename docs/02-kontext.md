# Kontext

![Kontext](kontext.drawio.svg)

| Nachbar | Beziehung |
|---------|-----------|
| Besucher | melden sich mit einem der vier öffentlichen Konten an |
| plaintext-root (Hülle) | lädt die Module zur Laufzeit, Version darf nicht unter dem root-min der Module liegen |
| Module notizen, files, drawio | nutzen die eine Ablage der Demo über `DemoSchranke` |
| H2-Datei und Ordner `ablagen/` | liegen im Datenordner des Slots, sonst nirgends |
| demo-reset (Cron auf einer anderen Maschine) | hält den Container an, legt den Marker `.reset-requested` ab, startet und prüft |
