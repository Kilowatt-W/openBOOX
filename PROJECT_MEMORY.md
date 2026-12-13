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

Die ursprünglichen Entwürfe sind unter [design/mockups](design/mockups/README.md) beschrieben.
