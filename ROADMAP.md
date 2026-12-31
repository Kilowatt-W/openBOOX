# Roadmap

## Geplante Erweiterungen

### 1. Lese-Apps frei auswählen

Ab 0.2.16 lässt sich unter **Letzte Lese-App verwenden** festlegen, welche installierten Apps unter **Weiterlesen** und beim automatischen Lesestart berücksichtigt werden. Mit Android-Nutzungszugriff erkennt openBOOX auch ausgewählte Apps, die außerhalb von openBOOX geöffnet wurden. Ab 0.2.19 nutzt die KOReader-Karte eine Lesefreigabe für dessen Einstellungsdatei und zeigt die Buchdetails aus der lokalen Bibliothek. Für andere Reader kommen offizielle Widgets oder öffentliche Verknüpfungen infrage. [Android-Launcher-API](https://developer.android.com/reference/android/content/pm/LauncherApps)

### 2. Bibliotheks-Apps

- **Onleihe 3 und Libby** erscheinen ab **0.2.8-dev** unter **Weiterlesen**, wenn openBOOX sie als letzte Lese-App erkannt hat. Libby bietet eine Android-Verknüpfung zum zuletzt geöffneten Titel, die openBOOX als Standard-Start-App bevorzugt. Der BOOX-Test prüft mit einem ausgeliehenen E-Book, ob die Apps nach Home, offline und nach einem Neustart direkt zur Leseansicht zurückkehren. Anmeldung, Ausleihe, Rückgabe und Leseposition verwaltet die jeweilige Bibliotheks-App. divibib kündigt den schrittweisen Übergang von Onleihe zu Libby an. [Onleihe 3](https://hilfe.onleihe.de/onleihe-3-installation-der-onleihe-app/c-3567) · [Libby](https://help.libbyapp.com/en-us/6103.htm) · [divibib-FAQ](https://www.divibib.com/service-und-kontakt/faq-overdrive-divibib/c-5317)
- **Onleihe 2.0** als zusätzlichen Kandidaten führen, solange Bibliotheken das System verwenden und die App auf dem Zielgerät verfügbar ist. [Onleihe 2.0](https://hilfe.onleihe.de/hilfe-onleihe-de/onleihe-2-0-onleihe-app/c-3746)

### 3. Comics und Manga

- **CDisplayEx und CDisplayEx Lite** sind ab **0.2.13-dev** für lokale CBZ- und CBR-Dateien und **Weiterlesen** eingebunden. **Mihon** ist ab **0.2.15** als wiederaufnehmbare App eingebunden. Lokale CBZ-Dateien lassen sich aus den Buchdetails für Mihons lokale Quelle bereitstellen. [CDisplayEx](https://play.google.com/store/apps/details?id=com.progdigy.cdisplay) · [Mihon Local Source](https://mihon.app/docs/guides/local-source/)
- **CBZ ist ab 0.2.10-dev in der lokalen Bibliothek.** openBOOX übernimmt Cover und Serienangaben aus OPDS oder `ComicInfo.xml` und gruppiert Comics wie EPUB und PDF. Die Übergabe erfolgt an NeoReader oder über **Öffnen mit …** an eine kompatible Comic-App. Ab 0.2.11-dev unterstützt der OPDS-Import auch CBR mit lokal gespeichertem Katalogcover und Serienangaben. [ComicInfo-Dokumentation](https://anansi-project.github.io/docs/comicinfo/documentation) · [Android-Dateifreigaben](https://developer.android.com/training/package-visibility/use-cases)
- **Komga** steht ab **0.2.12-dev** als OPDS-2-Katalog mit Suche und lokalen CBZ- und CBR-Downloads zur Verfügung. openBOOX übernimmt Cover, Serie und Heftnummer. [Komga OPDS](https://komga.org/docs/guides/opds/)

Für jede App werden auf dem Go Color 7 Gen II der Start aus openBOOX, die Rückkehr zur App über **Weiterlesen**, ein Geräteneustart und das Verhalten bei BOOX-App-Freeze geprüft. Der Gerätetest hält fest, ob die App zur Leseansicht zurückkehrt oder ihre Startseite öffnet. Bei Comics werden zusätzlich die lokale Dateiübergabe und die Blättertasten geprüft. Android-Vordergrundzeit bleibt in der Statistik als App-Zeit gekennzeichnet.

### BookOrbit-Katalog

- **0.2.9-dev** ergänzt BookOrbit als OPDS-Quelle. EPUB und PDF werden lokal gespeichert. Das Katalogcover und die Bandnummer stehen offline in der Bibliothek zur Verfügung.
- **CBZ** ist ab **0.2.10-dev**, **CBR** ab **0.2.11-dev** im OPDS-Import verfügbar. Synchronisierung von Leseposition und Markierungen wird über das offizielle KOReader-Plugin erprobt. [BookOrbit OPDS](https://bookorbit.app/opds) · [KOReader-Plugin](https://bookorbit.app/koreader-plugin)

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
| 0.2.12-dev | Komga-OPDS-2-Katalog mit Suche, Cover und Heftnummer | CBZ und CBR auf dem Go Color 7 Gen II offline in NeoReader geprüft |
| 0.2.13 | BookOrbit, Komga, Comic-Import und weitere Lese-Apps | [GitHub-Release](https://github.com/Kilowatt-W/openBOOX/releases/tag/v0.2.13) |

Auf Firmware 4.3.1 liefert `lastAccess` die Reihenfolge der letzten Lektüre. NeoReader öffnet das EPUB über einen `ACTION_VIEW`-Intent mit Lesefreigabe aus dem freigegebenen Bücherordner.
