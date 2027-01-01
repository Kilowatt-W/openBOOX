# Projektwissen

## Bestätigte Anforderungen

- Zielgerät ist das BOOX Go Color 7 Gen II. Android 10 ist die Mindestversion für openBOOX.
- Kernziel ist das Wiederöffnen des zuletzt gelesenen Buchs an der letzten Position, möglichst schon beim Kaltstart. Standby, Home-Taste, Buchende und Kaltstart sind getrennte Fälle.
- NeoReader rendert Bücher. openBOOX ergänzt eine lokale E-Ink-Startseite und Bibliothek, später optional als Android-Launcher.
- Die Bibliothek soll nach letzter Lektüre, Hinzufügung, Dateiänderung, Titel, Autor und Fortschritt sortieren können. Ein lokaler Index soll später auch ohne BOOX-Metadaten nutzbar sein.
- Kotlin, native Android-Views mit XML und Storage Access Framework sind gesetzt. Room, DataStore und WorkManager kommen bei Bedarf mit den jeweiligen Funktionen hinzu.

## Technische Annahmen

- Aus anderen BOOX-Implementierungen stammt der Kandidat `content://com.onyx.content.database.ContentProvider/Metadata`. Verfügbarkeit, Rechte, Spaltennamen, Formate und Semantik müssen auf der installierten Firmware ermittelt werden.
- Die Probe für NeoReader verwendet `com.onyx.kreader` und Androids `ACTION_VIEW` mit einer freigegebenen `content://`-URI. Die Annahme durch Android allein bestätigt weder das Öffnen des Buchs noch die Wiederherstellung seiner Leseposition.
- Ein optionaler Standard-Launcher ist der geplante Prüfansatz für automatisches Weiterlesen beim Neustart. Auslöser, Abbruch, einmalige Ausführung pro Neustart und der Rückweg zum BOOX-Launcher gehören in den Gerätetest.
- GPLv3 war im Konzept als mögliche Lizenz vorgesehen. Die Entscheidung hängt von den später eingesetzten Komponenten ab.

## Stand am 6. Dezember 2026

Die Diagnose-APK 0.1.2-dev wurde per USB-ADB auf dem BOOX Go Color 7 Gen II installiert. Getestet wurden Android 13 (API 33), BOOX-Firmware 4.3.1, System-Build `2026-11-13_15-37_4.3.1-rel_1113_12291938f` und NeoReader `39334 - 0bf6c765c15`.

- **Metadaten.** openBOOX las den Endpunkt aus dem normalen App-Prozess. Der Cursor enthielt mindestens einen Eintrag. Unter den Spalten waren `lastAccess`, `lastModified`, `progress`, `readingStatus`, `title` und `nativeAbsolutePath`. Werte und Semantik von Zugriffsdaten und Fortschritt wurden noch nicht geprüft.
- **EPUB und Leseposition.** Im synthetischen Test-EPUB wurde nach zwei Seitenwechseln der Abschnitt **C3 BIRKE (1/1)** eingestellt. Nach dem normalen Verlassen zeigte ein Kontrollaufruf in NeoReader dieselbe Position. Die Übergabe aus openBOOX über den Android-Dateidialog mit temporärer Lesefreigabe zeigte ebenfalls **C3 BIRKE (1/1)**. Das Ergebnis blieb nach dem Beenden der inaktiven Reader-Prozesse per `adb shell am kill --user 0 com.onyx.kreader` und erneutem Öffnen aus openBOOX gleich.
- **BOOX-App-Freeze.** Die Firmware deaktivierte openBOOX beim ersten Start nach ADB-Installation. Die Diagnose lief nach dem erneuten Aktivieren dieses Pakets per `adb shell pm enable --user 0 org.openboox.app`.
## Automatisch weiterlesen · 0.1.4-dev

- **Auswahl.** Auf derselben Firmware lieferten zwei lokale Test-EPUBs positive, numerische `lastAccess`-Zeitstempel in Unix-Millisekunden. Beide Dateien hatten dasselbe Änderungsdatum. Testbuch B wurde zuletzt gelesen und deshalb anhand von `lastAccess` ausgewählt. Die Fortschrittswerte waren `2/4` für A und `3/4` für B. NeoReader verwaltet die eigentliche Leseposition.
- **Erster Neustart.** Mit aktivem BOOX-App-Freeze wurde openBOOX von der Firmware deaktiviert und `com.onyx/.StartupActivity` wieder als Standard aufgelöst. Unter **Apps → Freeze-Einstellungen** wurde nur openBOOX vom Einfrieren ausgenommen.
- **Erfolgreicher Neustart.** Mit openBOOX als Android-Start-App stieg der Neustartzähler von 71 auf 72. Android startete die HOME-Activity. openBOOX öffnete NeoReader selbstständig mit der Dateifreigabe aus dem freigegebenen Ordner. NeoReader zeigte Testbuch B bei **B3 LINDE (1/1)**. Nach der Home-Taste blieb der openBOOX-Startbildschirm sichtbar. In diesem Neustartzyklus wurde genau ein Öffnen-Aufruf an NeoReader beobachtet.
- **Gelöschte Dateien.** Beim nächsten Neustart (72 auf 73) war der Eintrag für das zuletzt gelesene Testbuch B noch vorhanden, die zugehörige Datei fehlte. Die aktualisierte App übersprang den Eintrag und öffnete automatisch Testbuch A bei **A2 KIEFER (1/1)**. Pro Neustartzyklus wurde erneut genau ein Öffnen-Aufruf an NeoReader beobachtet.
- **Offen.** PDF und vollständiges Ausschalten mit anschließendem Einschalten wurden in diesem Durchlauf nicht geprüft.

## Produktionsbetrieb und Version 0.2.0

- **Dauerhafte Einrichtung.** Auf dem Go Color 7 Gen II mit Firmware 4.3.1 ist openBOOX als Android-Start-App ausgewählt. Der normale Bücherordner ist dauerhaft freigegeben und automatisches Weiterlesen ist aktiviert.
- **Neustart der finalen APK.** Beim Wechsel des Neustartzählers von 75 auf 76 wurde genau eine automatische Übergabe an NeoReader beobachtet. Seitenanzeige und Textbereich des zuletzt gelesenen EPUBs stimmten mit der Referenz vor dem Neustart überein. NeoReader zeigte zwischenzeitlich eine eigene Synchronisierungsabfrage.
- **Bibliothek.** Der SQLite-Index zeigte 374 Bücher und der lokale Cache enthielt 371 Cover. Suche, Lesestatusfilter, Autorensortierung, Coveransicht, Buchdetails mit Leselisten-Zuordnung, App-Übersicht und der Erhalt der Startkonfiguration beim Update wurden am Gerät geprüft. Die temporäre Testleseliste wurde entfernt.

## Reader-Auswahl und ONYX-Synchronisierung · 0.2.1

- **NeoReader.** Der buchbezogene ONYX-Sync war vor dem Test aktiv. Bei ausgeschaltetem Buchschalter blieb er nach Neustart 77 aus. openBOOX übergab das Buch genau einmal, der NeoReader-Sync-Dialog blieb aus und Textbereich sowie Positionsanzeige blieben identisch zur Referenz. Der ursprüngliche Buchschalter wurde wiederhergestellt.
- **KOReader.** Die offizielle ARM64-APK 2026.07.1 wurde auf dem Go Color 7 Gen II anhand der veröffentlichten SHA-256-Prüfsumme verifiziert und installiert. In den Buchdetails ließ sich ein separates EPUB über **Öffnen mit … → KOReader** öffnen. Nach erneutem Öffnen zeigte KOReader dieselbe Testseite.
- **Android-Dateizugriff.** KOReader 2026.07.1 löste auf dieser Firmware den Dateideskriptor einer SAF-URI zu einem internen Mount-Pfad auf und blieb dadurch im Browser. openBOOX gibt für KOReader bei einem Buch im freigegebenen Ordner den lokalen Originalpfad weiter. Andere Reader erhalten die Android-Dokumentfreigabe. Die Nutzerfreigabe **Zugriff auf alle Dateien** gilt für KOReader. Das automatische Weiterlesen verwendet weiterhin NeoReader.
- **Abschlusszustand.** Mit wieder aktivem Buch-Sync erschien die NeoReader-Abfrage nach Neustart 78 erneut. **Abbrechen** erhielt die lokale Leseposition. Nach erneutem Speichern des KOReader-Dateizugriffs überstand die Freigabe Neustart 79. KOReader blieb verfügbar, die BOOX-Freeze-Ausnahme galt für die geprüfte Ausgabe und NeoReader zeigte wieder dieselbe Leseposition. Das Test-EPUB und seine KOReader-Positionsdatei wurden entfernt.
- **Community-Sync.** Onyx Progress Sync spiegelt KOReader-Fortschritt in die BOOX-Bibliothek. KOSync for Boox beschreibt einen Austausch in beide Richtungen per Sync-Server und Prozentwerten. Beide Erweiterungen wurden in diesem Durchlauf recherchiert.

## App-Raster · 0.2.2

- Auf dem Go Color 7 Gen II mit BOOX-Firmware 4.3.1 und Android 13 geprüft. Das Raster zeigte vier Spalten mit Original-Icons. F-Droid und der bereits vorhandene KOReader erschienen mit dem Status **Deaktiviert**.
- Der Test öffnete die aktive Android-App **Einstellungen** aus dem Raster und die Android-App-Info von F-Droid. Nach der Rückkehr zeigte das Raster F-Droid weiterhin als deaktiviert. Android meldete openBOOX weiterhin als Standard-Start-App.

## Direktstart zuvor eingefrorener Apps

- Auf dem Go Color 7 Gen II mit BOOX-Firmware 4.3.1 und Android 13 aktivierte ein Tipp im BOOX-Launcher die zuvor eingefrorenen Pakete von F-Droid und KOReader (F-Droid-Ausgabe) und startete die jeweilige App. Das Systemrecht zur Änderung des Aktivierungszustands anderer Pakete ist dem BOOX-Launcher erteilt.
- In den BOOX-Freeze-Einstellungen wurden gezielt F-Droid und die vorhandene KOReader-Ausgabe vom Einfrieren ausgenommen. Nach erneutem Öffnen der Einstellungen waren beide Ausnahmen gespeichert. Beide App-Kacheln starteten anschließend mit einem Tipp in openBOOX 0.2.2. Android führte openBOOX weiterhin als Standard-Start-App.

## Letzte Lese-App · 0.2.3

- Auf dem Go Color 7 Gen II mit Firmware 4.3.1 und Android 13 wurde die optionale Erkennung eines außerhalb von openBOOX gestarteten Kindle-Aufrufs geprüft. Beim ersten Neustart erkannte openBOOX Kindle über die Android-Nutzungsereignisse und startete die App. BOOX beendete dabei den Kindle-Prozess im Zuge der App-Optimierung.
- Ein zweiter Startversuch mit längerer Wartezeit wurde durch den firmwareseitigen Neustart des openBOOX-Prozesses unterbrochen. openBOOX speichert den verarbeiteten Neustart seitdem erst bei einem Öffnungsversuch oder bei bewusstem Abbruch. Mit 15 Sekunden Wartezeit öffnete die korrigierte APK Kindle nach einem weiteren Neustart automatisch bis zur Buchansicht. Die erste Bildreferenz und die nach diesem Neustart gerenderte Ansicht unterschieden sich. Bei einem separaten Kontrollneustart mit zuvor geöffnetem Kindle-Buch startete openBOOX Kindle genau einmal. Kindle öffnete automatisch dasselbe Buch. Seine Positionsanzeige und der sichtbare Lesebereich wichen von der Referenz vor dem Neustart ab.
- F-Droid und KOReader (F-Droid-Ausgabe) starteten nach dem zweiten Neustart weiterhin mit je einem Tipp aus dem openBOOX-Raster.

## Bibliothekserweiterungen · 0.2.4-dev

- Am PC waren Debug-Build und Android Lint erfolgreich. Fünf Prüfungen mit Beispieldaten deckten Serienkorrekturen und die Auswahl des nächsten Bands, die Migration ab Bibliotheksschema 1, Calibre OPDS 1 und 2, Markdown- und CSV-Ausgabe sowie den HTTP-Upload mit Unterordnern ab.
- Auf dem BOOX Go Color 7 Gen II mit Android 13 und Firmware 4.3.1 (System-Build `2026-11-13_15-37_4.3.1-rel_1113_12291938f`) bestätigte ein separates Testpaket die Auswahl des nächsten Bands, die OPDS-Auswertung, den lesenden Zugriff auf das NeoReader-Anmerkungsschema mit einem fiktiven Trefferfilter und einen HTTP-Upload mit Unterordnern über die Loopback-Schnittstelle. Ein erster Instrumentierungsstart direkt nach der APK-Installation endete durch den firmwareseitigen Konfigurationswechsel. Der erneute Start nach einer kurzen Wartezeit lief durch. Das Testpaket wurde anschließend entfernt.
- Ein vollständiger WLAN-Import von einem zweiten Gerät in einen extern freigegebenen Ordner, der Download von einem realen Calibre-Server und der Export tatsächlich vorhandener NeoReader-Anmerkungen wurden in diesem Durchlauf noch nicht geprüft.

## Startseite und Lesefilter · 0.2.5-dev

- Debug-Build und Android Lint waren erfolgreich. Vier Prüfungen mit Beispieldaten deckten die Kindle-Aktion, die Auswahl unterstützter Lese-Apps, den Filter der Bibliothek und die Sichtbarkeit von Serien und Ordnern mit einem verbleibenden Buch ab.
- Auf dem BOOX Go Color 7 Gen II mit Android 13 und Firmware 4.3.1 (System-Build `2026-11-13_15-37_4.3.1-rel_1113_12291938f`) wurde die installierte Version neben dem App-Namen angezeigt. Bei aktivierter letzter Lese-App war **Weiterlesen in Kindle** sichtbar. Die Ordnerliste und der Lesefilter erschienen in den Sammlungen. **Neu einlesen** aktualisierte die Ansicht mit sichtbarer Ordnerliste. openBOOX blieb ausgewählte Start-App.

## Kindle-Cover und Lese-App-Karte · 0.2.6-dev

- Debug-Build und Android Lint waren erfolgreich. Drei Tests prüften die antippbare Lese-App-Karte, die Anzeige bei fehlendem Widget-Anbieter und den Ablauf von Widget-Freigabe, Abbruch, Einbindung und Entfernung.
- Auf dem Go Color 7 Gen II mit Android 13 und Firmware 4.3.1 war die große Kindle-Karte sichtbar und antippbar. Die installierte Kindle-App 8.161.0.100 stellte das Widget für das zuletzt gelesene Buch bereit. Nach einmaliger Android-Freigabe zeigte openBOOX die eingebundene Kindle-Ansicht mit einem Bildelement und einer Beschriftung. Die dauerhafte Freigabe zum Erstellen beliebiger Widgets blieb ausgeschaltet.

## Lesestatistik · 0.2.7-dev

- Debug-Build und Android Lint waren erfolgreich. Fünf Prüfungen mit Beispieldaten deckten Kalendergrenzen, Mitternachtswechsel, Seiten- und Buchzählung, die Migration ab Bibliotheksschema 3 und die Statistikansicht ab.
- Auf dem Go Color 7 Gen II mit Android 13 und Firmware 4.3.1 (System-Build `2026-11-13_15-37_4.3.1-rel_1113_12291938f`) zeigte openBOOX die vorhandenen BOOX-Lesezeiten und Seiten in der Wochen- und Monatsstatistik an. Der Tab stand direkt hinter den Sammlungen. Der Kindle-Cover-Schalter erschien in den Einstellungen unter **Darstellung und Start**. Das vor dem Update eingebundene Widget blieb aktiviert. openBOOX blieb ausgewählte Start-App.

## Lokaler Release · 0.2.7

- Debug- und Release-Build sowie Android Lint für beide Varianten waren erfolgreich. Die lokale Release-APK trägt Versionscode 14 und die Signatur der bisherigen Builds, damit Android sie als Update akzeptiert.
- Auf dem Go Color 7 Gen II mit Android 13 und BOOX-Firmware 4.3.1 wurde die Release-APK als Update installiert. Geprüft wurden die Anzeige von Version 0.2.7, das weiterhin aktive Kindle-Widget, die Ordnersammlungen und die Statistik mit BOOX-Daten. openBOOX blieb ausgewählte Start-App.

## Bibliotheks-Apps · 0.2.8-dev

- Debug- und Release-Build sowie Android Lint liefen am PC durch. Sieben Prüfungen der kompilierten Reader-Zuordnung deckten Onleihe 3, Libby, die bestehenden Reader und nicht unterstützte Paketnamen ab. Acht weitere Prüfungen mit Android-API-Testdoubles deckten Libbys Verknüpfungsaufruf, den regulären App-Start bei fehlendem Zugriff oder fehlender Verknüpfung und das Verhalten bei einer nicht verfügbaren App ab.
- Das Apps-Raster und **Weiterlesen** verwenden einen Android-App-Start mit `FLAG_ACTIVITY_NEW_TASK`. Android kann eine bestehende Aufgabe mit ihrer geöffneten Leseansicht wieder in den Vordergrund holen. Libby bietet mit Verknüpfungs-ID `2` einen Einstieg zum zuletzt geöffneten Titel. Der Befund stammt aus einem Test mit Libby 9.5.0 auf Android 11 außerhalb des BOOX. openBOOX startet die Verknüpfung über `LauncherApps`, wenn Android den Zugriff erlaubt. Bei fehlender Verknüpfung startet es die App regulär. Für Onleihe 3 verwendet openBOOX den regulären App-Start. [Android-Aufgaben](https://developer.android.com/guide/components/activities/tasks-and-back-stack) · [Onleihe-Navigation](https://hilfe.onleihe.de/onleihe-3-hauptmenue-navigation/c-3655) · [Libby-Testbericht](https://github.com/hissinger/readblio/issues/13)
- Beim Host-Test war kein BOOX per ADB erreichbar. Pro App steht der Gerätetest mit einer aktiven, heruntergeladenen E-Book-Ausleihe aus. Prüffälle sind die Rückkehr über Home und **Weiterlesen**, derselbe Wechsel ohne Netzwerk und der Start nach einem Neustart. Das Ergebnis unterscheidet dieselbe Leseposition, Leseansicht an einer anderen Position und App-Startseite.

## BookOrbit-OPDS · 0.2.9-dev

- Mit Robolectric und einem lokalen OPDS-Testserver im BookOrbit-Atom-Format wurden ein EPUB und ein PDF über den Android-Dokumentanbieter in einen Testordner importiert. Nach dem Abschalten des Servers las der lokale Index beide Dateien mit Bandnummer und jeweiligem Katalogcover ein. Der Test verglich die Dateiinhalte und prüfte die lokal decodierten Cover.
- Die weiteren Tests prüfen doppelte Downloads, die lokale Übernahme der Metadaten bei einem fehlenden Katalogcover, die Migration bestehender Import-Metadaten ab Schema 4 sowie die Calibre-Serienangaben und die Standardadressen beider Kataloge.
- Debug- und Release-Build sowie Android Lint liefen am PC durch. Der Test an einer laufenden BookOrbit-Instanz und das Öffnen mit NeoReader auf dem Go Color 7 Gen II stehen aus. Während des Host-Tests war kein BOOX per ADB erreichbar.

## Gerätetest für BookOrbit und Bibliotheks-Apps · 13. Dezember 2026

- openBOOX 0.2.9-dev (Versionscode 16) wurde als Update auf dem Go Color 7 Gen II mit Android 13 und BOOX-Firmware 4.3.1 installiert. Das Gerät behielt openBOOX als Android-Start-App. NeoReader hatte Version 39334.
- Die offizielle BookOrbit-Instanz 3.12.0 lief lokal mit PostgreSQL und einer synthetischen Bibliothek. Der OPDS-Relay über USB nutzte ein separates Testkonto. Beide Formate wurden am BOOX über das normale Importmenü geladen. Beide Katalogcover und die Bandnummern erschienen in den lokalen Buchdetails.
- Nach Trennung des USB-Relays sowie mit Flugmodus und ausgeschaltetem WLAN zeigte NeoReader für beide Dateien die jeweilige Testseite. Die vier automatisierten Importtests liefen erneut durch.
- **Weiterlesen** zeigte Onleihe 3 (3.9.10) und Libby (9.6.0) und öffnete die richtige App. Libby startete auch nach einem Prozessstopp. Beide Apps zeigten die Einrichtung beziehungsweise eine Kontoabfrage. Libby stellte nur Katalog- und Regal-Shortcuts bereit. Der direkte Sprung zur Ausleihe, die genaue Leseposition und das Verhalten bei einem Neustart müssen je App noch mit einer heruntergeladenen Ausleihe geprüft werden.

## BookOrbit-CBZ auf dem BOOX · 0.2.10-dev

- Das signierte Update mit Versionscode 17 wurde auf dem Go Color 7 Gen II mit Android 13 und BOOX-Firmware 4.3.1 installiert. Fünf Host-Tests und Android Lint liefen durch. Die Tests umfassen EPUB, PDF und CBZ sowie lokale ComicInfo-Angaben und die Wahl der eingebetteten Vorderseite.
- Ein öffentliches, vierseitiges CBZ wurde in einer isolierten offiziellen BookOrbit-Instanz 3.12.0 katalogisiert. Der OPDS-Import in openBOOX zeigte das Katalogcover und die Heftnummer in den lokalen Buchdetails. Der gespeicherte Download entsprach bytegenau dem ursprünglichen Archiv. [Öffentliche CBZ-Testdatei](https://github.com/clach04/sample_reading_media/releases/tag/v0.2)
- Bei ausgeschaltetem WLAN, aktiviertem Flugmodus und getrenntem USB-Relay öffnete NeoReader das CBZ. Ein Wisch wechselte von Seite eins auf Seite zwei. Nach Entfernen der separaten Direktkopie und dem Beenden des NeoReader-Prozesses öffnete **Öffnen mit … → NeoReader** das weiterhin offline verfügbare, importierte Archiv auf derselben zweiten Seite. Der importierte Demo-Comic blieb zum Nachlesen auf dem Gerät.

## Farb-CBZ auf dem BOOX · 0.2.10-dev

- Auf dem Go Color 7 Gen II mit Android 13 und BOOX-Firmware 4.3.1 wurde ein fünfseitiges CBZ mit unveränderten JPEGs aus einer temporären offiziellen BookOrbit-Instanz 3.12.0 importiert. Die Prüfsumme des lokalen Downloads entspricht der des Testarchivs. Cover, Serie und Heftnummer waren nach Trennung des OPDS-Relays verfügbar. [Quelle und Lizenz der Bildseiten](https://www.peppercarrot.com/en/webcomic-sources/ep01_Potion-of-Flight.html)
- Bei ausgeschaltetem WLAN und aktivem Flugmodus zeigten die BOOX-Screenshots ein farbiges Cover in openBOOX und mehrere farbige Seiten in NeoReader. Zwei Wischgesten wechselten das sichtbare Motiv. Nach erneutem Offline-Öffnen waren alle 5.280 Stichprobenpixel im Comicmotiv gleich. Die Seitenanzeige wechselte zwischen der Aufnahme direkt nach dem Blättern und der Aufnahme nach dem Wiederöffnen um eins. WLAN und Flugmodus wurden nach dem Test wiederhergestellt.

## BookOrbit-CBR auf dem BOOX · 0.2.11-dev

- NeoReader 39334 zeigte auf dem Go Color 7 Gen II mit Android 13 und BOOX-Firmware 4.3.1 ein öffentliches vierseitiges RAR5-CBR im Flugmodus. Der Seitenwechsel von Seite eins auf Seite zwei wurde mit getrennter WLAN-Verbindung geprüft. [CBR-Beispieldatei](https://github.com/clach04/sample_reading_media/releases/tag/v0.2)
- openBOOX 0.2.11-dev mit Versionscode 18 wurde als signiertes Update installiert. Eine offizielle lokale BookOrbit-Instanz 3.12.0 lieferte das CBR per OPDS aus. Die Prüfsumme des Downloads entspricht dem Original. Katalogcover und Serienangaben waren nach Trennung des USB-Relays im Flugmodus sichtbar.
- Die separate Direktkopie wurde vor dem zweiten Test entfernt. Nach einem Prozessstopp öffnete **Öffnen mit … → NeoReader** das importierte CBR offline. In NeoReader wurden die erste und zweite Seite gerendert. Das importierte Demo-CBR blieb auf dem BOOX.
- Sechs automatisierte Tests sowie Debug- und Release-Build und Android Lint liefen durch. Die Tests prüfen unter anderem RAR4- und RAR5-Signaturen, die Ablehnung eines in CBR umbenannten ZIP-Archivs und des abgeschnittenen RAR5-Headers sowie den Offline-Index mit Metadaten und Cover für EPUB, PDF, CBZ und CBR.

## Komga-OPDS auf dem BOOX · 0.2.12-dev

- Das signierte Update mit Versionscode 19 wurde auf dem Go Color 7 Gen II mit Android 13 und BOOX-Firmware 4.3.1 installiert. Debug- und Release-Build, Android Lint und sieben automatisierte Tests liefen durch. Der Komga-Test deckt die Suche, den OPDS-2-Download und die lokal gespeicherten Katalogcover und Heftnummern ab.
- Die offizielle lokale Komga-Instanz 1.30.3 wurde über einen USB-Relay durchsucht. Komga liefert für Dateiabrufe die Originalarchive, wenn der Client auch `application/octet-stream` akzeptiert. Die Prüfsummen der beiden am BOOX importierten Archive stimmten mit den öffentlichen Beispieldateien überein. [Komga OPDS](https://komga.org/docs/guides/opds/) · [Comic-Beispieldateien](https://github.com/clach04/sample_reading_media/releases/tag/v0.2)
- Bei getrenntem USB-Relay, aktivem Flugmodus und ausgeschaltetem WLAN zeigten die lokalen Buchdetails die unterschiedlich gefärbten Komga-Testcover und die jeweilige Heftnummer. NeoReader 39334 öffnete beide Archive über **In NeoReader öffnen** und wechselte jeweils von Seite 1 auf Seite 2. Die ursprünglichen Netzwerkeinstellungen wurden wiederhergestellt.

## CDisplayEx auf dem BOOX · 0.2.13-dev

- Das signierte Update mit Versionscode 20 wurde auf dem Go Color 7 Gen II mit Android 13 und BOOX-Firmware 4.3.1 installiert. Debug- und Release-Build, Android Lint und sieben automatisierte Importtests liefen durch.
- CDisplayEx Lite 1.3.96 aus dem Play Store öffnete im Flugmodus beide zuvor aus Komga importierten Comicformate über **Öffnen mit …**. Die Android-Dateifreigabe war ausreichend. Nach einem Seitenwechsel und dem Wechsel mit Home zu openBOOX holte **Weiterlesen** beide offenen Comics an exakt derselben Stelle zurück. Der Bildvergleich für beide Formate ergab im Comicmotiv keine Abweichungen. Die ursprünglichen Netzwerkeinstellungen wurden wiederhergestellt.
- Nach einem erzwungenen Stopp von CDisplayEx Lite öffnete **Weiterlesen** das CBR erneut, und der Reader zeigte Seite 1. Der gleiche Seiteneinstieg wurde für die im Hintergrund offene Leseansicht bestätigt. Der Gerätetest verwendete die Lite-Ausgabe. [CDisplayEx Lite im Play Store](https://play.google.com/store/apps/details?id=com.progdigy.cdisplay.free)

## Stabiler Release · 0.2.13

- Debug- und Release-Build, Android Lint und sieben automatisierte Importtests waren erfolgreich. Beide APKs tragen Versionscode 21 und die bisherige Signatur. Die Release-APK wurde als Update auf dem Go Color 7 Gen II mit BOOX-Firmware 4.3.1 installiert. Die Startseite zeigte 0.2.13 und das Importmenü bot Calibre, WLAN, BookOrbit und Komga an.

## E-Ink-Aktualisierung beim Tabwechsel · 0.2.14-dev

- openBOOX fordert nach dem Zeichnen eines neu gewählten Haupttabs einmal eine BOOX-Vollaktualisierung mit GC16 an. Laufende Aktualisierungen derselben Ansicht behalten die normale Bildschirmaktualisierung. [BOOX-Dokumentation zur E-Ink-Aktualisierung](https://github.com/onyx-intl/OnyxAndroidDemo/blob/master/doc/EPD-Screen-Update.md)
- Auf dem Go Color 7 Gen II mit BOOX-Firmware 4.3.1 wurde das signierte Update mit Versionscode 22 installiert. In der Android-Ansicht fehlte die Weiterlesen-Karte außerhalb des Lesen-Tabs. Fünf echte Tabwechsel riefen jeweils die BOOX-Refresh-Schnittstelle auf. Ein erneuter Tipp auf den aktiven Tab löste keine Vollaktualisierung aus. Der Nutzer bestätigte am 14. Dezember 2026, dass beim Wechsel von Lesen zur Bibliothek das Nachbild auf dem Display verschwunden ist.
- Debug-Build, Android Lint und sieben automatisierte Tests liefen erfolgreich durch.

- Die stabile Version 0.2.14 wurde mit Versionscode 23 signiert und auf demselben BOOX installiert. Versionsanzeige und genau eine Vollaktualisierung beim Wechsel von Lesen zur Bibliothek wurden erneut geprüft. Debug- und Release-Build, Android Lint und sieben automatisierte Tests liefen erfolgreich durch.

## Mihon auf dem BOOX · 0.2.15-dev

- Auf dem Go Color 7 Gen II mit Android 13 und BOOX-Firmware 4.3.1 wurde das offizielle Mihon 0.21.3 eingerichtet. Mihon liest CBZ aus seiner lokalen Quelle und bietet für diese Archive keinen Android-Dateieinstieg. openBOOX kopiert den gewählten CBZ über die Android-Ordnerfreigabe in die lokale Quelle. Die SHA-256-Prüfsumme der Kopie stimmte mit dem zuvor aus Komga importierten Archiv überein. [Mihon Local Source](https://mihon.app/docs/guides/local-source/)
- Mit aktivem Flugmodus und ausgeschaltetem WLAN öffnete Mihon das lokale Testkapitel und blätterte von Seite 1 auf Seite 2. Nach Home kehrte **Weiterlesen in Mihon** zur offenen Seite 2 zurück. Alle 6.840 geprüften Pixel im Comicbereich stimmten überein. Die ursprünglichen Netzwerkeinstellungen wurden wiederhergestellt.
- Der abschließende Build mit Versionscode 24 bestätigte den Offline-Rücksprung erneut. Debug-Build, Android Lint und acht automatisierte Tests liefen erfolgreich durch. Der neue Test prüft die Kopie in die Serienstruktur und dass ein erneuter Export eine vorhandene Datei erhält.

- Die stabile Version 0.2.15 mit Versionscode 25 wurde mit der bisherigen Signatur als Update installiert. Debug- und Release-Build, Android Lint und acht automatisierte Tests waren erfolgreich. BOOX hatte Mihon beim ersten Versuch deaktiviert. Nach dem Wiederaktivieren zeigte **Weiterlesen in Mihon** im Flugmodus denselben Seiteninhalt. [BOOX-App-Verwaltung](https://help.boox.com/653d4/914cc/c5927)

## Lese-App-Auswahl · 0.2.16-dev

- Das signierte Update mit Versionscode 26 wurde auf dem Go Color 7 Gen II mit BOOX-Firmware 4.3.1 installiert. Debug-Build, Android Lint und zehn automatisierte Tests liefen erfolgreich durch. Zwei neue Tests prüfen die Filterung des paketweisen Verlaufs einschließlich des bisherigen Speicherformats und die ausdrücklich leere Auswahl.
- Mit aktivem Android-Nutzungszugriff zeigte **Weiterlesen** bei allein ausgewähltem Kindle weiter Kindle, nachdem der Rechner in den Vordergrund gekommen war. Bei allein ausgewähltem Rechner blieb der Rechner nach dem Öffnen von Kindle die einzige Karte und ließ sich darüber starten. Bei keiner ausgewählten App fehlten sowohl die App-Karte als auch der NeoReader-Rückgriff. Die Standardauswahl wurde danach wiederhergestellt.

- Die stabile Version 0.2.16 mit Versionscode 27 wurde mit der bisherigen Signatur auf dem BOOX als Update installiert. Debug- und Release-Build, Android Lint und zehn automatisierte Tests liefen erfolgreich durch. Die Startseite zeigte 0.2.16. Der Auswahldialog ließ sich öffnen, und das Abbrechen einer Änderung behielt die bisherige Auswahl bei.

## Startseite und Navigation · 0.2.17

- Die stabile Version 0.2.17 mit Versionscode 28 wurde auf dem Go Color 7 Gen II mit BOOX-Firmware 4.3.1 installiert. Debug- und Release-Build, Android Lint und zwölf automatisierte Tests liefen erfolgreich durch.
- Auf dem BOOX wurden das zentrierte Cover, der Titel und die Schaltfläche anhand eines Beispielcomics geprüft. Das Einstellungszahnrad und Icons mit Beschriftung erschienen in der Navigation. Unter **Bücher auf der Startseite** ersetzten neu hinzugefügte Bücher den Leseverlauf. Die aktuelle Comic-Karte blieb dabei sichtbar. Die ursprüngliche Listeneinstellung wurde nach der Prüfung wiederhergestellt.

## App-Schriften und Literata · 0.2.18-dev

- Auf dem Go Color 7 Gen II mit BOOX-Firmware 4.3.1 wurde das signierte Update mit Versionscode 29 installiert. Debug-Build, Android Lint und zwölf automatisierte Tests liefen erfolgreich durch. Der Bildvergleich für die Systemschrift, Atkinson Hyperlegible Next und Source Sans 3 zeigte unterschiedliche Schriftformen im openBOOX-Kopfbereich.
- Die Atkinson-Auswahl verwendet unveränderte statische Schnitte aus dem offiziellen Projekt. Auf dem BOOX stieg die Zahl dunkler Pixel im gleichen Versionsschriftzug von Regular über Medium zu Bold. Medium wurde nach dem Test ausgewählt. [Atkinson Hyperlegible Next](https://github.com/googlefonts/atkinson-hyperlegible-next)
- NeoReader erkannte den statischen Literata-Regular-Schnitt aus dem BOOX-Schriftordner. Der Text eines synthetischen EPUBs wurde damit gerendert. Die vorherige Darstellung wurde wiederhergestellt und Literata anschließend unter **Nur für dieses Buch** im Test-EPUB gewählt. [BOOX-Schriftimport](https://shop.boox.com/blogs/news/fight-dyslexia)
- Die Kindle-App 8.161.0.100 zeigte im Aa-Menü **Atkinson Hyperlegible** als einen Eintrag. Im geprüften Menü gab es für diese Schrift keine Auswahl von Medium oder Bold. [Amazon-Hilfe zum Aa-Menü](https://digprjsurvey.amazon.com/csad/help/node/TABlJ4ot69emTO8jJG)

Die ursprünglichen Entwürfe sind unter [design/mockups](design/mockups/README.md) beschrieben.

## Lesestil und Tabwechsel in 0.2.18-dev

- Auf dem Go Color 7 Gen II mit BOOX-Firmware 4.3.1 ist der signierte Build mit Versionscode 30 installiert. Beim Wechsel Lesen → Bibliothek → Lesen → Bibliothek wurde je Wechsel eine E-Ink-Vollaktualisierung protokolliert. Die Weiterlesen-Karte war in der Bibliothek aus der Android-Oberfläche entfernt. Der Nutzer bestätigte anschließend, dass das Nachbild auf dem Display verschwunden ist.
- NeoReader 4.3.1 gruppiert die regulären Atkinson-Dateien unter einem Namen. Zusätzlich liegt der Medium-Schnitt (Gewicht 500, identische Glyphen und Metriken) mit eigenen Namen als Fonts/AtkinsonNextMedium-NeoReader.ttf auf dem Testgerät. Die Textkörperschrift im gemeinsamen Lesethema **Thema KW** ist **Atkinson Next Medium**. Ein frisch geöffnetes zweites Test-EPUB übernahm diese Wahl automatisch.
- Build, Lint und 12 lokale Tests liefen durch.

## Stabile 0.2.18

- Die Release-APK mit Versionscode 31 wurde mit demselben Zertifikat wie 0.2.16 signiert und auf dem Go Color 7 Gen II mit BOOX-Firmware 4.3.1 installiert. Debug- und Release-Build, Android Lint und zwölf Tests liefen durch.
- Das Store-Menü zeigte Google Play und F-Droid, die sich beide öffnen ließen. Der Eintrag für das testweise deaktivierte F-Droid führte in die Android-App-Info und zum BOOX-Launcher. Die Android-App-Info bot für diese App keine Aktivierung an. Über die F-Droid-Kachel im BOOX-Launcher konnte die App aktiviert und geöffnet werden. Der ursprüngliche Aktivierungszustand wurde wiederhergestellt.
- In KOReader (F-Droid) stand **Starte mit** auf **Dateimanager**. Nach der Wahl von **Letzte Datei** zeigte **Weiterlesen** beim Warm- und Kaltstart denselben Lesebereich im Beispiel-EPUB. Das obere Lesemenü enthielt die Befehle zum Speichern und Zurücksetzen der Dokumentstandards.

## KOReader-Buchkarte · 0.2.19-dev

- Auf dem Go Color 7 Gen II mit BOOX-Firmware 4.3.1 ist der signierte Build mit Versionscode 32 installiert. KOReaders Einstellungsdatei wurde per Android-Dateiauswahl dauerhaft zum Lesen freigegeben.
- Zwei fiktive EPUBs mit unterschiedlichen Covern wurden direkt im KOReader-Dateibrowser abwechselnd geöffnet. Nach der Rückkehr zeigte **Weiterlesen** jeweils den passenden Titel und das passende Cover. Die Verknüpfung blieb nach dem Neustart von openBOOX erhalten. Ein Buch außerhalb der freigegebenen Bibliothek zeigte die KOReader-App-Karte. Das zuvor geöffnete Buch wurde wiederhergestellt.
- Debug-Build, Android Lint und 14 Tests liefen erfolgreich durch. Zwei Tests prüfen das Auslesen des obersten Dateieintrags und die Ablehnung von relativen Pfaden und Lua-Ausdrücken.

## Stabile 0.2.19

- Die Release-APK mit Versionscode 33 wurde mit demselben Zertifikat wie 0.2.18 signiert und auf dem Go Color 7 Gen II mit BOOX-Firmware 4.3.1 installiert. Debug- und Release-Build, Android Lint und 14 Tests liefen durch.
- Die Startseite zeigte 0.2.19 und die KOReader-Karte zeigte Titel und Cover des Beispiel-EPUBs. Die Schaltfläche öffnete KOReader. Der Screenshot mit Beispieldaten steht in beiden READMEs. Das vorherige Buch wurde wiederhergestellt.

## KOReader-Lesefortschritt · 0.2.20-dev

- Der mit dem bisherigen Zertifikat signierte Debug-Build mit Versionscode 34 ist auf dem Go Color 7 Gen II unter BOOX-Firmware 4.3.1 installiert. Debug-Build, Android Lint und 17 Tests liefen erfolgreich durch.
- Auf dem BOOX las openBOOX den Fortschritt aus der von KOReader neben dem Test-EPUB abgelegten Metadatendatei. Nach vier vorwärtsgeblätterten Seiten stieg die Anzeige von 8 auf 38 Prozent. Nach zwei Seiten zurück zeigte die Karte 23 Prozent. Alle drei Anzeigen stimmten mit dem gerundeten gespeicherten KOReader-Wert überein. Das zuvor geöffnete Buch wurde wiederhergestellt und seine Prozentanzeige war sichtbar.

## Stabile 0.2.20

- Der Release mit Versionscode 35 ist auf dem Go Color 7 Gen II unter BOOX-Firmware 4.3.1 installiert und mit demselben Zertifikat wie 0.2.19 signiert. Debug- und Release-Build, Android Lint und 17 Tests waren erfolgreich.
- Im finalen Layout füllte das Cover die linke Spalte. Die Überschrift, Titel, Autor, Prozentanzeige und Schaltfläche waren rechts zentriert. Der gleich zugeschnittene Beispiel-Screenshot war 519 statt 840 Pixel hoch. Beim Umblättern im Beispiel-EPUB stieg die Anzeige von 46 auf 54 Prozent. Beide READMEs enthalten den Screenshot mit Beispieldaten, und das vorherige Buch wurde wiederhergestellt.

## Stabile 0.2.21

- Der Release-Build mit Versionscode 36 trägt dasselbe Zertifikat wie 0.2.20 und ist auf dem Go Color 7 Gen II unter BOOX-Firmware 4.3.1 installiert. Debug- und Release-Build, Android Lint und 19 Tests waren erfolgreich.
- Mit vier fiktiven EPUBs wurden Cover, Autor, Band- und Buchanzahl in der Sammlungsansicht geprüft. **Nur ungelesene Bücher** entfernte fertige Bücher sowie vollständig gelesene Gruppen in Serien und Ordnern. In der verbleibenden Reihe wechselten Cover, Autor und Anzahl zum sichtbaren Band. Beide READMEs enthalten den Screenshot mit Beispieldaten.
- Die getestete signierte Datei openBOOX-0.2.21.apk hat SHA-256 cd00f7904524e163aaff11b1180bdba8c9ab75da453b3e7f699bd55ca34c683c. Der Nutzer bestätigte die Sammlungsansicht und den Filter auf dem BOOX und gab damit diese APK zur Veröffentlichung frei.

## Schwarzweiß in 0.2.22 · erster Geräte-Build

- Der Release-Build mit Versionscode 37 hat dasselbe Zertifikat wie 0.2.21 und wurde auf dem Go Color 7 Gen II unter BOOX-Firmware 4.3.1 installiert. Debug- und Release-Build, Android Lint und 19 Tests waren erfolgreich.
- **Schwarzweiß** unter **Darstellung und Start → Design** rendert Cover und App-Symbole in Graustufen. Am BOOX waren unter den geprüften Pixeln des Beispielcovers und des Play-Store-Symbols keine farbigen Pixel mehr. Nach dem Wechsel zum vorherigen Design war das Symbol wieder farbig. Screenshot mit Beispieldaten in beiden READMEs.
- Die getestete signierte Datei openBOOX-0.2.22.apk hat SHA-256 5f2452f1c7ea989e6926b1975797b8cf02ca497979dd6375be4c474ed2431d2a. Dieser Build wurde durch Versionscode 38 ersetzt.

## Zentrale Releases und App-Updates · 0.2.22

- Die bestätigte 0.2.21 wurde unverändert im zentralen öffentlichen Repository veröffentlicht. Der öffentliche Release-Abruf und der APK-Download funktionierten ohne Token. Die zentrale APK-Prüfsumme entspricht der bestätigten Datei.
- Der signierte Release-Build mit Versionscode 38 wurde auf dem Go Color 7 Gen II unter Firmware 4.3.1 installiert. Die manuelle Update-Suche lieferte **openBOOX ist aktuell**, da die öffentliche Version 0.2.21 niedriger ist. Die automatische Suche ließ sich aktivieren und blieb beim erneuten Öffnen der Einstellungen gespeichert. Androids Installationsdialog wurde als Empfänger des Installationsaufrufs erkannt. Der vollständige Versionssprung wurde nach der Veröffentlichung von 0.2.23 im Android-13-Emulator bestätigt.
- Debug- und Release-Build, Android Lint und 21 Tests waren erfolgreich. Beide READMEs enthalten die Update-Anleitung und den Beispiel-Screenshot.
- Die auf dem BOOX geprüfte signierte APK openBOOX-0.2.22.apk hat SHA-256 a56e59263838839385a4d52ae86aec9c3cb1cb731e205e6147c333b4c46dce46. Der Nutzer bestätigte Schwarzweiß und die Update-Suche auf dem BOOX und gab damit diese Datei für die Veröffentlichung in Kilowatt-W/kw-releases frei.

## Stabile 0.2.23

- Die bestätigte 0.2.22 wurde unverändert im zentralen Repository veröffentlicht. Der öffentliche Download ohne Token hatte dieselbe SHA-256-Prüfsumme wie die geprüfte APK. Die tatsächlich installierte 0.2.22 meldete mit dem öffentlichen Update-Katalog **openBOOX ist aktuell**.
- Die signierte 0.2.23 mit Versionscode 39 wurde auf dem Go Color 7 Gen II unter Firmware 4.3.1 installiert. Das **X** blieb beim Scrollen oben rechts sichtbar, und ein Tipp führte von den Einstellungen zurück zu **Sammlungen**. Debug- und Release-Build, Android Lint und 21 Tests waren erfolgreich.
- Die geprüfte signierte Datei openBOOX-0.2.23.apk hat SHA-256 ab71848f8771036d51203cda5f023ea2bac016c106191511e7bedf43c70d7dc3. Der Nutzer hat das X auf dem BOOX bestätigt und diese APK zur Veröffentlichung freigegeben. Im separaten Android-13-Emulator bot die veröffentlichte 0.2.22 die 0.2.23 aus kw-releases an. Download, APK-Prüfung, Android-Freigabe, Bestätigung im Paketinstaller und Neustart von openBOOX wurden vollständig durchlaufen. Die installierte APK hatte Versionscode 39 und dieselbe SHA-256-Prüfsumme wie der bestätigte Download. Das X war in der aktualisierten App funktionsfähig.
