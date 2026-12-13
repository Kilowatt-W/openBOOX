# Roadmap

## Geplante Erweiterungen

### 1. Lese-Apps frei auswählen

Die vorhandene Funktion **Letzte Lese-App verwenden** soll sich auf eine persönliche Auswahl installierter Lese-Apps erweitern lassen. Ausgewählte Apps erhalten ihr eigenes Icon unter **Weiterlesen**. openBOOX kann sie nach einem Neustart öffnen und bei erteiltem Android-Nutzungszugriff auch Aufrufe erkennen, die außerhalb von openBOOX gestartet wurden. Buchbezogene Karten kommen infrage, wenn die App dafür ein offizielles Widget oder eine öffentliche Verknüpfung bereitstellt. [Android-Launcher-API](https://developer.android.com/reference/android/content/pm/LauncherApps)

### 2. Bibliotheks-Apps

- **Onleihe 3 und Libby** zuerst als Lese-Apps prüfen. Das Öffnen und Wiederaufnehmen auf dem BOOX soll mit einem ausgeliehenen E-Book auch offline getestet werden. Anmeldung, Ausleihe, Rückgabe und Leseposition verwaltet die jeweilige Bibliotheks-App. divibib kündigt den schrittweisen Übergang von Onleihe zu Libby an. [Onleihe 3](https://hilfe.onleihe.de/onleihe-3-installation-der-onleihe-app/c-3567) · [Libby](https://help.libbyapp.com/en-us/6103.htm) · [divibib-FAQ](https://www.divibib.com/service-und-kontakt/faq-overdrive-divibib/c-5317)
- **Onleihe 2.0** als zusätzlichen Kandidaten führen, solange Bibliotheken das System verwenden und die App auf dem Zielgerät verfügbar ist. [Onleihe 2.0](https://hilfe.onleihe.de/hilfe-onleihe-de/onleihe-2-0-onleihe-app/c-3746)

### 3. Comics und Manga

- **CDisplayEx** für die Übergabe lokaler Comic-Dateien prüfen. **Mihon** zunächst als wiederaufnehmbare App prüfen. Für eigene Kapitel unterstützt Mihon eine lokale Quelle mit eigener Ordnerstruktur. [CDisplayEx](https://play.google.com/store/apps/details?id=com.progdigy.cdisplay) · [Mihon Local Source](https://mihon.app/docs/guides/local-source/)
- **CBZ zuerst in die lokale Bibliothek aufnehmen.** Cover aus einer Vorschauseite erzeugen und Titel, Serie und Heftnummer gegebenenfalls aus `ComicInfo.xml` übernehmen. Serien und Ordner sollen sich wie bei EPUB und PDF gruppieren lassen. Die Übergabe erfolgt über **Öffnen mit …** und Androids Lesefreigabe an eine kompatible Comic-App. CBR folgt nach einem eigenen Gerätetest. [ComicInfo-Dokumentation](https://anansi-project.github.io/docs/comicinfo/documentation) · [Android-Dateifreigaben](https://developer.android.com/training/package-visibility/use-cases)
- **Komga** danach als Quelle für eigene Comic-Sammlungen prüfen. Der vorhandene OPDS-Katalogimport ist der Ausgangspunkt für Suche und Download. [Komga](https://komga.org/docs/introduction/)

Für jede App werden auf dem Go Color 7 Gen II der Start aus openBOOX, die Rückkehr zur App über **Weiterlesen**, ein Geräteneustart und das Verhalten bei BOOX-App-Freeze geprüft. Der Gerätetest hält fest, ob die App zur Leseansicht zurückkehrt oder ihre Startseite öffnet. Bei Comics werden zusätzlich die lokale Dateiübergabe und die Blättertasten geprüft. Android-Vordergrundzeit bleibt in der Statistik als App-Zeit gekennzeichnet.

## Bisherige Versionen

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
| 0.2.7 | Automatische Sammlungen, Kindle-Widget, Bücherimport und Lesestatistik | [GitHub-Release](https://github.com/Kilowatt-W/openBOOX/releases/tag/v0.2.7) |

Auf Firmware 4.3.1 liefert `lastAccess` die Reihenfolge der letzten Lektüre. NeoReader öffnet das EPUB über einen `ACTION_VIEW`-Intent mit Lesefreigabe aus dem freigegebenen Bücherordner.
