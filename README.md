# openBOOX

Deutsch · [English](README.en.md)

openBOOX ist eine lokale Android-App für BOOX-E-Reader. Sie soll das Weiterlesen nach dem Einschalten vereinfachen und Bücher unter anderem nach letzter Lektüre und letzter Änderung sortieren. Die installierten Lese-Apps verwalten die Leseposition. Das erste Zielgerät ist das **BOOX Go Color 7 Gen II**.

**[APK v0.2.23 herunterladen](https://github.com/Kilowatt-W/kw-releases/releases/download/openboox-v0.2.23/openBOOX-0.2.23.apk)** · [Versionshinweise](https://github.com/Kilowatt-W/kw-releases/releases/tag/openboox-v0.2.23)

Ab **0.2.23** schließt das **X** oben rechts die Einstellungen und führt zum vorherigen Tab zurück. Es bleibt beim Scrollen sichtbar.

<img src="docs/screenshots/settings-close-0.2.23.png" width="520" alt="Einstellungen mit X oben rechts">

## Updates

Ab **0.2.22** kannst du unter **Einstellungen → Updates** manuell suchen oder **Automatisch nach Updates suchen** einschalten. Die automatische Suche prüft beim Öffnen von openBOOX höchstens einmal täglich. Ist eine neue Version verfügbar, kannst du die signierte APK herunterladen und die Installation im Android-Dialog bestätigen. [Zentrale Releases von Kilowatt-W](https://github.com/Kilowatt-W/kw-releases/releases)

<img src="docs/screenshots/updates-0.2.22.png" width="520" alt="Update-Suche in den openBOOX-Einstellungen">

## Screenshots

Die Screenshots zeigen die Android-App in einer Testumgebung mit fiktiven Büchern und Beispieldaten zur Lektüre.

| Lesen | Bibliothek |
| --- | --- |
| <img src="docs/screenshots/reading-0.2.17.png" width="290" alt="openBOOX-Startseite mit Buchcover und Weiterlesen"> | <img src="docs/screenshots/library.png" width="290" alt="openBOOX-Bibliothek mit Covern, Suche und Filtern"> |

| Sammlungen | Statistik |
| --- | --- |
| <img src="docs/screenshots/collections-0.2.21.png" width="290" alt="openBOOX-Sammlungen mit automatischen Ordnern und Serien"> | <img src="docs/screenshots/statistics.png" width="290" alt="openBOOX-Wochenstatistik mit Lesezeit und Leseseiten"> |

## Funktionen in openBOOX 0.2.23

Beim Wechsel zwischen den Haupttabs fordert openBOOX auf unterstützten BOOX-Geräten eine E-Ink-Vollaktualisierung an.

- **Lesen** zeigt das aktuelle Buch, seinen Lesefortschritt und die zuletzt geöffneten Bücher. Wenn **Letzte Lese-App verwenden** aktiv ist, hat die zuletzt erkannte unterstützte Lese-App Vorrang unter **Weiterlesen** und wird mit ihrem App-Icon dargestellt. Unterstützt werden unter anderem Kindle, KOReader, Onleihe 3, Libby und CDisplayEx. Wenn deine Kindle-App das Widget für das zuletzt gelesene Buch anbietet, kannst du es unter **Einstellungen → Darstellung und Start → Kindle-Cover anzeigen** mit der Android-Freigabe einbinden. Das Widget zeigt die Daten direkt aus Kindle. [Android-Widget-Freigabe](https://developer.android.com/develop/ui/views/appwidgets/host)
- **Bibliothek** durchsucht Titel, Autoren, Serien und weitere Metadaten. Sie sortiert nach letzter Lektüre, Hinzufügung, Dateiänderung, Titel, Autor, Serie oder Fortschritt und bietet Listen-, Cover- und Kompaktansicht.
- **Buchdetails** zeigen Fortschritt und Serie. Hier lassen sich Favoriten, Lesestatus und die Zuordnung zu Leselisten ändern. **Öffnen mit …** bietet kompatible installierte Reader für EPUB, PDF, CBZ und CBR an.
- **Sammlungen** bündeln Autoren, Serien und persönliche Leselisten. **Apps** zeigt die installierten Apps mit Original-Icons im Raster. Bei deaktivierten Apps öffnet die Kachel die Android-App-Einstellungen oder den BOOX-Launcher. Falls Android **Aktivieren** anbietet, öffnet sich die App bei der Rückkehr zu openBOOX. Auf BOOX lässt sich eine eingefrorene App über ihre Kachel im BOOX-Launcher starten. Das Store-Symbol zeigt die installierten Stores Google Play, F-Droid und Aurora Store.

<img src="docs/screenshots/app-stores-0.2.18.png" width="240" alt="Store-Menü mit F-Droid und Play Store">
- **Einstellungen** enthält Startansicht, Verzögerung, fünf E-Ink-Designs und die BOOX-Diagnose.

Der lokale SQLite-Index liest EPUBs, PDFs, CBZ und CBR aus dem freigegebenen Ordner und seinen Unterordnern. openBOOX aktualisiert den Index beim Öffnen der App sowie über **Einlesen** und speichert Cover im lokalen Cache.

Ab **0.2.21** zeigen die Sammlungszeilen ein Cover, die Buchanzahl und bei Serien, Ordnern und Leselisten den Autor. Bei verschiedenen Autoren steht **Mehrere Autoren**. Unter **Nur ungelesene Bücher** kommen Cover, Autor und Anzahl aus den sichtbaren Büchern.

Unter **Sammlungen → Ordner** erscheint jeder Ordner mit mindestens zwei Büchern, die direkt darin liegen. Tippe auf **Neu einlesen**, um Bücher und Gruppen aus dem freigegebenen Ordner zu aktualisieren. **Nur ungelesene Bücher** gilt gemeinsam für Bibliothek, Serien und Ordner. Begonnene Bücher bleiben sichtbar. Eine Serie oder ein Ordner wird ausgeblendet, sobald alle zugehörigen Bücher fertig sind. **Sammlungen → Serien** verwendet die Serienangaben aus den Metadaten und erkennt zusätzlich Reihen anhand von Titel und Dateiname. Zwei unterschiedliche Bandnummern mit demselben Titelanfang genügen für eine neue Serie. Die Bände erscheinen in numerischer Reihenfolge.

### Bücher importieren

<img src="docs/screenshots/import-catalogs.png" width="390" alt="Importmenü mit Calibre, WLAN, BookOrbit und Komga">

- **Bibliothek → Bücher importieren → Calibre-Katalog** öffnet den OPDS-Katalog des Calibre Content Servers. Gib die Serveradresse oder die OPDS-Adresse ein. Du kannst im Katalog suchen, stöbern und EPUBs oder PDFs herunterladen. Bei Anmeldung sind HTTPS und Basic Auth erforderlich. Serienangaben aus dem Katalog stehen beim nächsten Einlesen zur Verfügung. [Calibre Content Server](https://manual.calibre-ebook.com/en/server.html)
- **Bibliothek → Bücher importieren → Vom PC per WLAN** zeigt eine Adresse für den Browser auf dem PC. PC und BOOX müssen im selben WLAN sein. Wähle im Browser einzelne EPUBs und PDFs oder einen ganzen Ordner. openBOOX übernimmt die Unterordner und liest die Bibliothek nach der Übertragung neu ein. Dateien mit demselben Namen im Zielordner werden übersprungen.
- **Bibliothek → Bücher importieren → BookOrbit-Katalog** öffnet den BookOrbit-Katalog. Aktiviere in BookOrbit unter **Einstellungen → OPDS** den Katalog und lege ein separates OPDS-Konto an. Gib in openBOOX die HTTPS-Adresse des Servers oder den vollständigen OPDS-Link mit `/api/v1/opds` und die Zugangsdaten dieses Kontos ein. Heruntergeladene EPUBs und PDFs erscheinen in der lokalen Bibliothek. Katalogcover, Serienname und Bandnummer bleiben offline verfügbar, wenn BookOrbit sie bereitstellt. [BookOrbit-OPDS-Dokumentation](https://bookorbit.app/opds)
- Wenn der Bücherordner bisher nur zum Lesen freigegeben ist, fragt openBOOX beim ersten Import nach einer Ordnerfreigabe mit Schreibzugriff. Die Importwege unterstützen Dateien bis 512 MiB.

### Serien und Anmerkungen

- In den **Buchdetails** zeigt ein als fertig erkanntes oder markiertes Buch den nächsten vorhandenen Band an, der noch offen ist. Über **Serie bearbeiten** lassen sich der Serienname und die Bandnummer korrigieren. Ein leeres Namensfeld nimmt das Buch aus der Serie. **Automatisch übernehmen** setzt die Korrektur zurück.
- **Buchdetails → NeoReader-Anmerkungen exportieren** speichert Markierungen und Textnotizen des ausgewählten Buchs als Markdown oder CSV. Der Zugriff auf den BOOX-Anmerkungsanbieter hängt vom Gerät und der Firmware ab. [BooxRichAnnotations](https://github.com/uroybd/BooxRichAnnotations)

### Lesestatistik

**Statistik** steht direkt hinter **Sammlungen**. Über die Pfeile kannst du frühere Tage, Wochen, Monate und Jahre aufrufen. openBOOX zählt die vom BOOX gemeldete Lesezeit und berücksichtigt dieselbe erfasste Buchseite pro Tag einmal. Die Übersicht enthält außerdem abgeschlossene Bücher, Lesetage in Folge und markierte Stellen. In openBOOX neu als fertig markierte Bücher erhalten ein Abschlussdatum. [BOOX-Lesestatistik](https://help.boox.com/653d4/609a8/925e3)

Mit Android-Nutzungszugriff speichert openBOOX die verfügbaren Tageswerte für die Vordergrundzeit in Kindle und KOReader lokal. Diese App-Zeiten umfassen auch Menüs und stehen getrennt von der BOOX-Lesezeit. [Android-Nutzungsstatistik](https://developer.android.com/reference/android/app/usage/UsageStats#getTotalTimeInForeground())

### Comics als CBZ und CBR

Du kannst lokale CBZ in den Buchdetails über **Öffnen mit … → Für Mihon bereitstellen** in den in Mihon eingerichteten Speicherordner kopieren. Der Comic liegt dort unter `local/Serie/Comic.cbz` und erscheint in Mihon unter **Stöbern → Lokale Quelle**. Öffne Mihon zunächst über **Apps** in openBOOX oder aktiviere den Android-Nutzungszugriff. Wenn **Letzte Lese-App verwenden** aktiv ist, erscheint Mihon unter **Weiterlesen**. [Mihon Lokale Quelle](https://mihon.app/docs/guides/local-source/)

Wenn BOOX Mihon einfriert, aktiviere Mihon in der BOOX-App-Verwaltung oder nimm es vom Einfrieren aus. [BOOX-App-Verwaltung](https://help.boox.com/653d4/914cc/c5927)

<img src="docs/screenshots/mihon.png" width="520" alt="Weiterlesen in Mihon auf der openBOOX-Startseite">

Du kannst lokale CBZ und CBR in den Buchdetails über **Öffnen mit … → CDisplayEx** oder **CDisplayEx Lite** öffnen. Aktiviere **Letzte Lese-App verwenden**, damit **Weiterlesen** die zuletzt genutzte Ausgabe von CDisplayEx anbietet. Mit der Android-Home-Taste kannst du zu openBOOX wechseln. **Weiterlesen** holt die offene Leseansicht an derselben Stelle zurück. Nach einem erzwungenen Stopp von CDisplayEx Lite öffnete sich der Testcomic wieder auf Seite 1. [Offizielle Android-App](https://www.cdisplayex.com/mobile/)

<img src="docs/screenshots/cdisplayex.png" width="520" alt="Weiterlesen in CDisplayEx Lite auf der openBOOX-Startseite">

Du findest **Komga-Katalog** unter **Bibliothek → Bücher importieren**. Gib die HTTPS-Adresse deines Komga-Servers und die E-Mail-Adresse samt Passwort deines Kontos ein. Wenn dein Server unter einem Unterpfad läuft, gib die vollständige OPDS-2-Adresse mit `/opds/v2/catalog` am Ende ein. Du kannst im Katalog nach Comics und Serien suchen. Heruntergeladene CBZ und CBR sind mit Cover und Heftnummer offline verfügbar und lassen sich in NeoReader öffnen. [Komga-OPDS-Dokumentation](https://komga.org/docs/guides/opds/)

<img src="docs/screenshots/komga.png" width="640" alt="Zwei aus Komga importierte Comics mit farbigen Katalogcovern und Bandnummern in openBOOX">

Du kannst CBZ-Comics aus einem OPDS-Katalog wie BookOrbit in den lokalen Bücherordner laden. openBOOX verwendet das Katalogcover, das in ComicInfo markierte Cover oder die erste Comicseite. Serien- und Heftnummern stammen aus dem Katalog oder der eingebetteten `ComicInfo.xml`. Tippe auf **In NeoReader öffnen** oder wähle unter **Öffnen mit …** eine kompatible Comic-App. [BookOrbit-Downloadformate](https://bookorbit.app/opds#downloads)

openBOOX importiert auch CBR aus BookOrbit und anderen kompatiblen OPDS-Katalogen. Das RAR-Archiv bleibt unverändert im Bücherordner. openBOOX zeigt die vom Katalog gelieferten Cover und Serienangaben auch offline an. [BookOrbit-Downloadformate](https://bookorbit.app/opds#downloads)

## Automatisch weiterlesen

Ab **0.2.22** gibt es unter **Einstellungen → Darstellung und Start → Design** die Auswahl **Schwarzweiß**. Das Design nutzt eine neutrale Oberfläche mit schwarzer Schrift auf Weiß und zeigt Cover, App-Symbole sowie das Kindle-Widget in Graustufen.

<img src="docs/screenshots/monochrome-0.2.22.png" width="520" alt="Buchcover und Sammlungsansicht im Schwarzweiß-Design">

Ab 0.2.18 kannst du unter **Einstellungen → Darstellung und Start → App-Schrift** Atkinson Hyperlegible Next in Regular, Medium oder Bold, Source Sans 3 oder die Systemschrift wählen. Die App-Schrift gilt für openBOOX. Für NeoReader kopierst du die gewünschten TTF-Dateien in den BOOX-Ordner `Fonts` und wählst sie im EPUB unter **Stil → Schriftart für den Textkörper → Importieren**. NeoReader 4.3.1 zeigt Atkinson Hyperlegible Next als eine Schriftfamilie an. [BOOX-Schriftimport](https://shop.boox.com/blogs/news/fight-dyslexia) Die beiden mitgelieferten Schriften stehen unter der SIL Open Font License. [Atkinson-Lizenz](app/src/main/res/raw/atkinson_hyperlegible_next_ofl.txt) · [Source-Sans-Lizenz](app/src/main/res/raw/source_sans_3_ofl.txt)

<img src="docs/screenshots/app-font-weights.png" width="520" alt="Atkinson Hyperlegible Next in Regular, Medium und Bold in den openBOOX-Einstellungen">

Ab 0.2.17 hebt eine zentrierte, gerahmte Karte das aktuelle Buch, Comic oder die letzte Lese-App hervor. Das Zahnrad öffnet die Einstellungen. Unter **Darstellung und Start → Bücher auf der Startseite** wählst du zwischen zuletzt gelesenen und neu hinzugefügten Büchern.

Mit **Letzte Lese-App verwenden → Lese-Apps auswählen** kannst du jede installierte App mit Android-Starteintrag für **Weiterlesen** auswählen. openBOOX überspringt abgewählte und deaktivierte Apps. Ist NeoReader abgewählt, entfällt auch der automatische Rückgriff auf das zuletzt gelesene lokale Buch. Ohne Auswahl startet **Weiterlesen** keine App.

<img src="docs/screenshots/reader-selection.png" width="520" alt="Beispiel für die Lese-App-Auswahl mit Kindle und KOReader">

1. Öffne im BOOX-Launcher **Apps → Freeze-Einstellungen** über das Schneeflockensymbol und schalte das Einfrieren für **openBOOX** aus.
2. Wähle in den openBOOX-Einstellungen unter **Bücherordner auswählen** den lokalen Ordner, in dem deine Bücher liegen. Die Lesefreigabe gilt auch für Unterordner.
3. Wähle unter **Start-App wechseln** openBOOX als Android-Start-App.
4. Aktiviere **Nach einem Neustart automatisch weiterlesen**. openBOOX startet beim nächsten Neustart nach dem Entsperren das zuletzt gelesene EPUB oder PDF aus dem freigegebenen Ordner. Die Wartezeit beträgt standardmäßig drei Sekunden und lässt sich in den Einstellungen ändern. Währenddessen kannst du den Start abbrechen.

openBOOX sortiert die BOOX-Metadaten nach `lastAccess` und öffnet das jüngste verfügbare EPUB oder PDF im freigegebenen Ordner. Einträge zu gelöschten Dateien und Büchern außerhalb des Ordners werden übersprungen. NeoReader übernimmt die gespeicherte Leseposition. Auf der Leseseite kannst du jederzeit **Jetzt weiterlesen** wählen. Über **Einstellungen → Start-App wechseln** lässt sich wieder der BOOX-Launcher wählen.

### Letzte Lese-App verwenden

Aktiviere zusätzlich **Letzte Lese-App verwenden**, um nach dem Neustart Kindle, NeoReader oder KOReader zu öffnen. openBOOX merkt sich erfolgreiche Aufrufe dieser Apps aus dem Apps-Raster oder den Buchdetails. Über **Nutzungszugriff öffnen** kannst du erlauben, dass es auch außerhalb von openBOOX geöffnete Lese-Apps erkennt. Dafür fragt openBOOX lokal Androids Vordergrundereignisse ab und speichert nur das zuletzt geöffnete unterstützte App-Paket und den Startzeitpunkt.

Für NeoReader bleibt die BOOX-Buchauswahl aktiv. Kindle und KOReader erhalten ihren normalen App-Start und verwalten Buch und Leseposition selbst.

**KOReader.** **Weiterlesen** kehrt zur laufenden Sitzung zurück. Für den Start nach einem Neustart stelle in KOReaders Dateibrowser **Menü → Dateibrowser → Starte mit → Letzte Datei** ein. KOReader verwaltet das zuletzt geöffnete Buch und seine Leseposition. [KOReader-Handbuch](https://koreader.rocks/koreader-user-guide.pdf#page=8)

Ab **0.2.19** kann **Weiterlesen** Titel und Cover des aktuellen KOReader-Buchs anzeigen. Unter **Einstellungen → KOReader-Titel und Cover verbinden** wählst du die lokale Datei `settings.reader.lua` im Ordner `koreader`. Aktiviere **Letzte Lese-App verwenden** und wähle KOReader als Lese-App aus. Mit Android-Nutzungszugriff erkennt openBOOX auch KOReader-Aufrufe außerhalb von openBOOX. Das Buch muss im freigegebenen Bücherordner liegen. Beim Zurückkehren aus KOReader aktualisiert openBOOX die Karte. Wenn das Buch nicht in der Bibliothek gefunden wird, erscheint die KOReader-App-Karte.

<img src="docs/screenshots/koreader-resume-0.2.19.png" width="520" alt="Weiterlesen in KOReader mit Beispieltitel und Cover">

Ab **0.2.20** zeigt die Karte auch den gespeicherten KOReader-Fortschritt in Prozent. Dafür muss KOReader die Buch-Metadaten neben der Buchdatei speichern. Beim Zurückkehren zur Startseite liest openBOOX den aktuellen Wert aus dem freigegebenen Bücherordner.

<img src="docs/screenshots/koreader-progress-0.2.20.png" width="520" alt="KOReader-Buchkarte mit 54 Prozent Lesefortschritt">

Für einheitliche Schriftart, Größe und Stärke richte ein EPUB wie gewünscht ein. Im oberen Lesemenü unter **Dokumenteinstellungen** wählst du **Dokumenteinstellungen als Standard speichern**. Neue Bücher übernehmen die Vorgaben. Bei bereits geöffneten Büchern wählst du im selben Menü **Dokumenteinstellungen auf Standard zurücksetzen**. [KOReader-Handbuch zur Formatierung](https://koreader.rocks/koreader-user-guide.pdf#page=38)

**Onleihe 3 und Libby.** Öffne die installierte Bibliotheks-App zunächst über **Apps** in openBOOX oder aktiviere den Nutzungszugriff für Android. Ist **Letzte Lese-App verwenden** an, erscheint die zuletzt erkannte Lese-App unter **Weiterlesen**. Ist openBOOX die Android-Start-App, versucht es in Libby zuerst die Android-Verknüpfung zum zuletzt geöffneten Titel. Falls die Verknüpfung fehlt, öffnet openBOOX Libby über den regulären App-Start. Onleihe 3 wird über ihren regulären App-Start geöffnet. Android kann dabei eine noch offene Leseansicht wieder anzeigen. In Onleihe 3 lässt sich **Meine Medien** als Startseite wählen. Der direkte Sprung zur Ausleihe und das Verhalten offline werden auf dem BOOX gesondert geprüft. [Libby-Verknüpfung](https://github.com/hissinger/readblio/issues/13) · [Onleihe-Navigation](https://hilfe.onleihe.de/onleihe-3-hauptmenue-navigation/c-3655)

## KOReader und Synchronisierung

KOReader lässt sich über **Buchdetails → Öffnen mit … → KOReader** starten. Auf dem getesteten BOOX benötigt KOReader selbst Androids **Zugriff auf alle Dateien**. openBOOX verwendet für KOReader bei freigegebenen lokalen Büchern den Pfad zur Originaldatei. Über **Letzte Lese-App verwenden** kann openBOOX KOReader auch beim Neustart öffnen.

Bei einer Synchronisierungsabfrage lässt sich die lokale Leseposition mit **Abbrechen** beibehalten. Auf dem Go Color 7 Gen II unter Firmware 4.3.1 blieb die Abfrage beim getesteten Buch aus, nachdem in der **BOOX-Bibliothek → Buch lange drücken → Synchronisieren → ONYX-Synchronisierung** der Schalter für dieses Buch ausgeschaltet wurde. Dadurch pausiert der ONYX-Sync für dieses Buch. [BOOX-Hilfe zur Lesedaten-Synchronisierung](https://help.boox.com/fa5fa/f5293/46563)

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
