# Roadmap

| Version | Umfang | Stand |
| --- | --- | --- |
| 0.1.0 | Kotlin-Projekt, Gradle-Wrapper und lokale Projektdokumentation | Angelegt |
| 0.1.1 | BOOX-Metadaten aus dem App-Prozess prüfen und Diagnosebericht anbieten | Auf Firmware 4.3.1 bestätigt |
| 0.1.2 | Lokales EPUB und PDF per Android-Intent an NeoReader übergeben und Leseposition prüfen | EPUB samt Leseposition auf Firmware 4.3.1 bestätigt. PDF-Test offen |
| 0.1.3 | Letztes Buch aus BOOX-Metadaten ermitteln | Auswahl nach `lastAccess` auf Firmware 4.3.1 bestätigt |
| 0.1.4 | Optionaler Launcher, automatischer Buchstart nach Neustart und Abbruch | Neustart mit EPUB auf Firmware 4.3.1 bestätigt |
| 0.1.5 | Diagnose-APK mit dokumentierten Ergebnissen für die getestete Firmware | Diagnose und Ergebnisse in 0.2.0 enthalten |
| 0.2.0 | E-Ink-Startseite, lokaler Bücherindex, Bibliothek, Details, Sammlungen, Apps und Einstellungen | Implementiert und auf Firmware 4.3.1 geprüft |
| 0.2.1 | Reader-Auswahl und KOReader auf BOOX | Öffnen und Wiederaufnahme eines EPUBs auf Firmware 4.3.1 geprüft |

Auf Firmware 4.3.1 liefert `lastAccess` die Reihenfolge der letzten Lektüre. NeoReader öffnet das EPUB über einen `ACTION_VIEW`-Intent mit Lesefreigabe aus dem freigegebenen Bücherordner.
