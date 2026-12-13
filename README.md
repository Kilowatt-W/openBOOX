# openBOOX

Deutsch · [English](README.en.md)

openBOOX ist eine lokale Android-App für BOOX-E-Reader. Sie soll das Weiterlesen nach dem Einschalten vereinfachen und Bücher unter anderem nach letzter Lektüre und letzter Änderung sortieren. Die installierten Lese-Apps verwalten die Leseposition. Das erste Zielgerät ist das **BOOX Go Color 7 Gen II**.

**[APK v0.2.7 herunterladen](https://github.com/Kilowatt-W/openBOOX/releases/download/v0.2.7/openBOOX-0.2.7.apk)** · [Versionshinweise](https://github.com/Kilowatt-W/openBOOX/releases/tag/v0.2.7)

## Screenshots

Die Screenshots zeigen die Android-App in einer Testumgebung mit fiktiven Büchern und Beispieldaten zur Lektüre.

| Lesen | Bibliothek |
| --- | --- |
| <img src="docs/screenshots/reading.png" width="290" alt="openBOOX-Startseite mit Buchcover und Weiterlesen"> | <img src="docs/screenshots/library.png" width="290" alt="openBOOX-Bibliothek mit Covern, Suche und Filtern"> |

| Sammlungen | Statistik |
| --- | --- |
| <img src="docs/screenshots/collections.png" width="290" alt="openBOOX-Sammlungen mit automatischen Ordnern und Serien"> | <img src="docs/screenshots/statistics.png" width="290" alt="openBOOX-Wochenstatistik mit Lesezeit und Leseseiten"> |

## Funktionen in openBOOX 0.2.7

- **Lesen** zeigt das aktuelle Buch, seinen Lesefortschritt und die zuletzt geöffneten Bücher. Wenn **Letzte Lese-App verwenden** aktiv ist, hat die zuletzt erkannte Kindle- oder KOReader-App Vorrang unter **Weiterlesen** und wird mit ihrem App-Icon dargestellt. Wenn deine Kindle-App das Widget für das zuletzt gelesene Buch anbietet, kannst du es unter **Einstellungen → Darstellung und Start → Kindle-Cover anzeigen** mit der Android-Freigabe einbinden. Das Widget zeigt die Daten direkt aus Kindle. [Android-Widget-Freigabe](https://developer.android.com/develop/ui/views/appwidgets/host)
- **Bibliothek** durchsucht Titel, Autoren, Serien und weitere Metadaten. Sie sortiert nach letzter Lektüre, Hinzufügung, Dateiänderung, Titel, Autor, Serie oder Fortschritt und bietet Listen-, Cover- und Kompaktansicht.
- **Buchdetails** zeigen Fortschritt und Serie. Hier lassen sich Favoriten, Lesestatus und die Zuordnung zu Leselisten ändern. **Öffnen mit …** bietet kompatible installierte Reader für das ausgewählte EPUB oder PDF an.
- **Sammlungen** bündeln Autoren, Serien und persönliche Leselisten. **Apps** zeigt die installierten Apps mit Original-Icons im Raster. Deaktivierte Apps öffnen ihre Android-App-Info.
- **Einstellungen** enthält Startansicht, Verzögerung, vier E-Ink-Designs und die BOOX-Diagnose.

Der lokale SQLite-Index liest EPUBs und PDFs aus dem freigegebenen Ordner und seinen Unterordnern. openBOOX aktualisiert den Index beim Öffnen der App sowie über **Einlesen** und speichert Cover im lokalen Cache.

Unter **Sammlungen → Ordner** erscheint jeder Ordner mit mindestens zwei Büchern, die direkt darin liegen. Tippe auf **Neu einlesen**, um Bücher und Gruppen aus dem freigegebenen Ordner zu aktualisieren. **Nur ungelesene Bücher** gilt gemeinsam für Bibliothek, Serien und Ordner. Begonnene Bücher bleiben sichtbar. Eine Serie oder ein Ordner wird ausgeblendet, sobald alle zugehörigen Bücher fertig sind. **Sammlungen → Serien** verwendet die Serienangaben aus den Metadaten und erkennt zusätzlich Reihen anhand von Titel und Dateiname. Zwei unterschiedliche Bandnummern mit demselben Titelanfang genügen für eine neue Serie. Die Bände erscheinen in numerischer Reihenfolge.

### Bücher importieren

- **Bibliothek → Bücher importieren → Calibre-Katalog** öffnet den OPDS-Katalog des Calibre Content Servers. Gib die Serveradresse oder die OPDS-Adresse ein. Du kannst im Katalog suchen, stöbern und EPUBs oder PDFs herunterladen. Bei Anmeldung sind HTTPS und Basic Auth erforderlich. Serienangaben aus dem Katalog stehen beim nächsten Einlesen zur Verfügung. [Calibre Content Server](https://manual.calibre-ebook.com/en/server.html)
- **Bibliothek → Bücher importieren → Vom PC per WLAN** zeigt eine Adresse für den Browser auf dem PC. PC und BOOX müssen im selben WLAN sein. Wähle im Browser einzelne EPUBs und PDFs oder einen ganzen Ordner. openBOOX übernimmt die Unterordner und liest die Bibliothek nach der Übertragung neu ein. Dateien mit demselben Namen im Zielordner werden übersprungen.
- Wenn der Bücherordner bisher nur zum Lesen freigegeben ist, fragt openBOOX beim ersten Import nach einer Ordnerfreigabe mit Schreibzugriff. Beide Importwege unterstützen Dateien bis 512 MiB.

### Serien und Anmerkungen

- In den **Buchdetails** zeigt ein als fertig erkanntes oder markiertes Buch den nächsten vorhandenen Band an, der noch offen ist. Über **Serie bearbeiten** lassen sich der Serienname und die Bandnummer korrigieren. Ein leeres Namensfeld nimmt das Buch aus der Serie. **Automatisch übernehmen** setzt die Korrektur zurück.
- **Buchdetails → NeoReader-Anmerkungen exportieren** speichert Markierungen und Textnotizen des ausgewählten Buchs als Markdown oder CSV. Der Zugriff auf den BOOX-Anmerkungsanbieter hängt vom Gerät und der Firmware ab. [BooxRichAnnotations](https://github.com/uroybd/BooxRichAnnotations)

### Lesestatistik

**Statistik** steht direkt hinter **Sammlungen**. Über die Pfeile kannst du frühere Tage, Wochen, Monate und Jahre aufrufen. openBOOX zählt die vom BOOX gemeldete Lesezeit und berücksichtigt dieselbe erfasste Buchseite pro Tag einmal. Die Übersicht enthält außerdem abgeschlossene Bücher, Lesetage in Folge und markierte Stellen. In openBOOX neu als fertig markierte Bücher erhalten ein Abschlussdatum. [BOOX-Lesestatistik](https://booxsupport.zendesk.com/hc/en-us/articles/10701454503572-Reading-Dashboard)

Mit Android-Nutzungszugriff speichert openBOOX die verfügbaren Tageswerte für die Vordergrundzeit in Kindle und KOReader lokal. Diese App-Zeiten umfassen auch Menüs und stehen getrennt von der BOOX-Lesezeit. [Android-Nutzungsstatistik](https://developer.android.com/reference/android/app/usage/UsageStats#getTotalTimeInForeground())

## Automatisch weiterlesen

1. Öffne im BOOX-Launcher **Apps → Freeze-Einstellungen** über das Schneeflockensymbol und schalte das Einfrieren für **openBOOX** aus.
2. Wähle in den openBOOX-Einstellungen unter **Bücherordner auswählen** den lokalen Ordner, in dem deine Bücher liegen. Die Lesefreigabe gilt auch für Unterordner.
3. Wähle unter **Start-App wechseln** openBOOX als Android-Start-App.
4. Aktiviere **Nach einem Neustart automatisch weiterlesen**. openBOOX startet beim nächsten Neustart nach dem Entsperren das zuletzt gelesene EPUB oder PDF aus dem freigegebenen Ordner. Die Wartezeit beträgt standardmäßig drei Sekunden und lässt sich in den Einstellungen ändern. Währenddessen kannst du den Start abbrechen.

openBOOX sortiert die BOOX-Metadaten nach `lastAccess` und öffnet das jüngste verfügbare EPUB oder PDF im freigegebenen Ordner. Einträge zu gelöschten Dateien und Büchern außerhalb des Ordners werden übersprungen. NeoReader übernimmt die gespeicherte Leseposition. Auf der Leseseite kannst du jederzeit **Jetzt weiterlesen** wählen. Über **Einstellungen → Start-App wechseln** lässt sich wieder der BOOX-Launcher wählen.

### Letzte Lese-App verwenden

Aktiviere zusätzlich **Letzte Lese-App verwenden**, um nach dem Neustart Kindle, NeoReader oder KOReader zu öffnen. openBOOX merkt sich erfolgreiche Aufrufe dieser Apps aus dem Apps-Raster oder den Buchdetails. Über **Nutzungszugriff öffnen** kannst du erlauben, dass es auch außerhalb von openBOOX geöffnete Lese-Apps erkennt. Dafür fragt openBOOX lokal Androids Vordergrundereignisse ab und speichert nur das zuletzt geöffnete unterstützte App-Paket und den Startzeitpunkt.

Für NeoReader bleibt die BOOX-Buchauswahl aktiv. Kindle und KOReader erhalten ihren normalen App-Start und verwalten Buch und Leseposition selbst.

## KOReader und Synchronisierung

KOReader lässt sich über **Buchdetails → Öffnen mit … → KOReader** starten. Auf dem getesteten BOOX benötigt KOReader selbst Androids **Zugriff auf alle Dateien**. openBOOX verwendet für KOReader bei freigegebenen lokalen Büchern den Pfad zur Originaldatei. Über **Letzte Lese-App verwenden** kann openBOOX KOReader auch beim Neustart öffnen.

Bei einer Synchronisierungsabfrage lässt sich die lokale Leseposition mit **Abbrechen** beibehalten. Auf dem Go Color 7 Gen II unter Firmware 4.3.1 blieb die Abfrage beim getesteten Buch aus, nachdem in der **BOOX-Bibliothek → Buch lange drücken → Synchronisieren → ONYX-Synchronisierung** der Schalter für dieses Buch ausgeschaltet wurde. Dadurch pausiert der ONYX-Sync für dieses Buch. [BOOX-Hilfe zur Lesedaten-Synchronisierung](https://booxsupport.zendesk.com/hc/en-us/articles/10701453841044-Reading-Data-Syncing)

KOReaders eigener Fortschritts-Sync verbindet KOReader-Installationen. Für NeoReader gibt es Community-Erweiterungen mit unterschiedlichem Umfang. Onyx Progress Sync schreibt KOReader-Fortschritt und Statistik in die BOOX-Bibliothek. KOSync for Boox kann über einen gemeinsamen KOSync-Server in beide Richtungen übertragen und rechnet dabei Positionen als Prozentwerte um. Der Austausch zwischen den Readern wurde auf diesem Gerät noch nicht getestet. [KOReader-Handbuch](https://koreader.rocks/user_guide/) · [Onyx Progress Sync](https://github.com/Tukks/onyxbooxsync.koplugin) · [KOSync for Boox](https://github.com/eszter007/boox-kosync)

## Diagnose in den Einstellungen

- **Diagnose starten** prüft auf dem Gerät, ob NeoReader sichtbar ist und ob openBOOX den BOOX-Metadaten-Endpunkt lesen kann.
- **Diagnosebericht teilen** öffnet den Android-Teilen-Dialog. Der Bericht enthält Gerätemodell, Android-Version, System-Build, NeoReader-Version, Zugriffsstatus und verfügbare Spaltennamen. Buchdaten und Dateipfade werden nicht in den Bericht übernommen.
- **EPUB oder PDF auswählen** versucht, das ausgewählte Buch über die Android-Dokumentauswahl direkt an NeoReader zu übergeben.

Auf dem Go Color 7 Gen II mit Firmware 4.3.1 wurden der Metadatenzugriff, die Auswahl nach letzter Lektüre und die Wiederaufnahme eines EPUBs nach einem Geräteneustart geprüft. Der automatische Start mit PDF ist noch offen.

## Bauen und installieren

Vorausgesetzt sind JDK 17 oder 21, Android SDK Platform 36 und Build Tools 36.0.0. Android Studio kann den Projektordner direkt öffnen. Beim Build per Kommandozeile muss das Android SDK über `ANDROID_HOME` oder eine lokale `local.properties` erreichbar sein.

```powershell
.\gradlew.bat :app:assembleDebug :app:lintDebug
```

Unter macOS oder Linux kann der Wrapper mit `sh ./gradlew` aufgerufen werden. Der Debug-Build erzeugt `app/build/outputs/apk/debug/app-debug.apk` für Android 10 oder neuer. Die APK kann auf dem BOOX aus dem Dateimanager oder bei aktiviertem USB-Debugging mit `adb install -r app/build/outputs/apk/debug/app-debug.apk` installiert werden.

Der Release-Build entsteht mit `:app:assembleRelease`. Für ein Update auf einem bereits eingerichteten BOOX muss die APK dieselbe Signatur wie die installierte Version tragen. [Android-App-Signierung](https://developer.android.com/studio/publish/app-signing)

Der [Gerätetest](docs/geraetetest.md) beschreibt den Ablauf und die erwarteten Ergebnisse. In der [Roadmap](ROADMAP.md) stehen die nächsten Entwicklungsstufen.
