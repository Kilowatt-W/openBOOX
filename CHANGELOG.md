# Änderungen

## 0.2.23

- Das **X** oben rechts schließt die Einstellungen und bleibt beim Scrollen sichtbar.

## 0.2.22

- Die Einstellungen bieten eine manuelle und eine optionale tägliche Update-Suche. openBOOX lädt die signierte APK aus dem zentralen öffentlichen Repository und öffnet nach der Prüfung Androids Installationsdialog.

- Das E-Ink-Design **Schwarzweiß** verwendet eine neutrale Oberfläche und zeigt Buchcover, App-Symbole und das Kindle-Widget in Graustufen.

## 0.2.21

- Serien, Ordner, Autoren und Leselisten zeigen ein Beispielcover und die Buchanzahl. Serien, Ordner und Leselisten zeigen auch den Autor oder einen Hinweis auf mehrere Autoren.
- **Nur ungelesene Bücher** blendet fertige Bücher und vollständig gelesene Serien oder Ordner aus. Cover, Autor und Anzahl richten sich nach den sichtbaren Büchern.

## 0.2.20

- Die kompaktere Weiterlesen-Karte zeigt ein größeres Cover links. Überschrift, Titel, Lesefortschritt und Schaltfläche sind rechts zentriert.

- Die KOReader-Karte unter **Weiterlesen** zeigt den gespeicherten Lesefortschritt in Prozent und aktualisiert ihn bei der Rückkehr zur Startseite.

## 0.2.19

- **Weiterlesen** zeigt Titel und Cover des aktuellen KOReader-Buchs aus der Bibliothek. Die Verknüpfung erfolgt über eine Lesefreigabe für die KOReader-Einstellungsdatei.

## 0.2.18

- **Weiterlesen** holt bei KOReader die laufende Sitzung zurück. Beim Kaltstart greift KOReaders Einstellung **Starte mit → Letzte Datei**.
- Im Tab **Apps** zeigt das Store-Symbol die installierten App-Stores Google Play, F-Droid und Aurora Store.
- Bei deaktivierten Apps bietet die Kachel die Android-App-Einstellungen und, auf BOOX, den BOOX-Launcher an. Eingefrorene Apps können über den BOOX-Launcher aktiviert und gestartet werden.
- Die E-Ink-Vollaktualisierung beim Tabwechsel wartet auf den gezeichneten neuen Tab, um Nachbilder der Weiterlesen-Karte zu reduzieren.
- Unter **Darstellung und Start → App-Schrift** stehen die Systemschrift, Atkinson Hyperlegible Next in Regular, Medium oder Bold sowie Source Sans 3 zur Auswahl. Die beiden Schriften sind lokal in openBOOX enthalten.

## 0.2.17 · 2026-12-14

- **Weiterlesen** hebt das aktuelle Buch, Comic oder die letzte Lese-App in einer zentrierten, gerahmten Karte hervor.
- Unter **Darstellung und Start → Bücher auf der Startseite** lässt sich der Leserverlauf durch die zuletzt hinzugefügten Bücher ersetzen.
- Die Haupttabs haben Icons mit Beschriftung. Die Einstellungen öffnen sich über das Zahnrad.

## 0.2.16 · 2026-12-14

- Unter **Einstellungen → Lese-Apps auswählen** legst du fest, welche installierten Apps für **Weiterlesen** und den automatischen Lesestart infrage kommen.

## 0.2.15 · 2026-12-14

- **Öffnen mit … → Für Mihon bereitstellen** kopiert lokale CBZ-Dateien in Mihons lokale Quelle. **Weiterlesen** zeigt Mihon mit App-Icon, wenn es als zuletzt verwendete Lese-App erkannt wurde.

## 0.2.14 · 2026-12-14

- Beim Wechsel zwischen den Haupttabs fordert openBOOX auf unterstützten BOOX-Geräten eine E-Ink-Vollaktualisierung an, um Nachbilder der vorherigen Ansicht zu entfernen.

## 0.2.13 · 2026-12-13

- **BookOrbit** und **Komga** sind unter **Bibliothek → Bücher importieren** als OPDS-Kataloge verfügbar. BookOrbit lädt EPUB und PDF, Komga bietet Suche und Downloads für Comics.
- Der OPDS-Import unterstützt CBZ und CBR mit offline verfügbaren Katalogcovern, Seriennamen und Bandnummern. Lokale CBZ-Dateien liefern bei Bedarf Cover und Metadaten aus `ComicInfo.xml` und den Bildseiten.
- **CDisplayEx** und **CDisplayEx Lite** öffnen Comics über **Öffnen mit …**. Mit **Letzte Lese-App verwenden** führt **Weiterlesen** über Home zur offenen Leseansicht zurück.
- **Onleihe 3 und Libby** erscheinen mit App-Icon unter **Weiterlesen**. Libby verwendet die Android-Verknüpfung zum zuletzt geöffneten Titel, wenn sie verfügbar ist. Die Statistik kann mit Android-Nutzungszugriff die Vordergrundzeit beider Apps erfassen.
- Das Apps-Raster öffnet Apps in einer eigenen Android-Aufgabe, damit eine offene Leseansicht im Hintergrund verfügbar bleiben kann.

## 0.2.7 · 2026-12-12

- **Einstellungen → Darstellung und Start** enthält den Schalter für das Kindle-Cover.
- **Statistik** steht hinter **Sammlungen** und zeigt Lesedauer, Seiten, gelesene und abgeschlossene Bücher, Lesetage, Markierungen sowie den Zeitverlauf für Tag, Woche, Monat, Jahr und Gesamt.
- Die Statistik führt Android-Vordergrundzeiten für Kindle und KOReader separat auf und zählt neu in openBOOX als fertig markierte Bücher.

## 0.2.6-dev · 2026-12-12

- **Weiterlesen** zeigt für Kindle und KOReader eine große Karte mit dem installierten App-Icon.
- **Kindle-Cover anzeigen** bindet nach Android-Freigabe das offizielle Widget für das zuletzt gelesene Kindle-Buch ein.

## 0.2.5-dev · 2026-12-12

- Die Startseite zeigt die Version neben openBOOX. **Weiterlesen** öffnet die zuletzt erkannte externe Lese-App, wenn **Letzte Lese-App verwenden** aktiv ist.
- **Sammlungen** startet in der Ordneransicht und bietet sichtbare Kategorien sowie **Neu einlesen**.
- **Nur ungelesene Bücher** blendet fertige Bücher in der Bibliothek, in Serien und in Ordnern aus. Sammlungen mit offenen Büchern bleiben sichtbar.

## 0.2.4-dev · 2026-12-12

- Überträgt EPUBs und PDFs per WLAN aus dem PC-Browser in den Bücherordner und erhält ausgewählte Ordnerstrukturen.
- Exportiert NeoReader-Markierungen und Notizen pro Buch als Markdown oder CSV.
- Importiert EPUB und PDF aus einem Calibre-OPDS-Katalog mit vorhandenen Serienangaben.
- Buchdetails schlagen für abgeschlossene Bücher den nächsten verfügbaren ungelesenen Band vor. Serienname und Bandnummer lassen sich pro Buch korrigieren.

- **Sammlungen → Ordner** gruppiert Bücher aus demselben Ordner.
- **Sammlungen → Serien** erkennt nummerierte Reihen anhand von Titel und Dateiname und sortiert ihre Bände numerisch.

## 0.2.3 · 2026-12-12

- **Letzte Lese-App verwenden** ergänzt den automatischen Neustart um Kindle und KOReader. NeoReader kann weiterhin das zuletzt gelesene lokale Buch aus den BOOX-Metadaten öffnen.
- Optionaler Android-Nutzungszugriff für Lese-Apps, die außerhalb von openBOOX gestartet wurden.
- Ein unterbrochener Countdown kann fortgesetzt werden, wenn BOOX openBOOX beim Hochfahren neu startet.

## 0.2.2 · 2026-12-06

- **Apps** zeigt die installierten Apps mit Original-Icons und Namen in einem alphabetischen Raster.
- Deaktivierte Apps bleiben mit ihrem Status sichtbar. Ein Tipp auf die Kachel öffnet ihre Android-App-Info.

## 0.2.1 · 2026-12-06

- **Öffnen mit …** in den Buchdetails zur Auswahl kompatibler Android-Reader.
- Übergabe der Originaldatei an KOReader auf BOOX. Die lokale Leseposition wird von der gewählten Reader-App verwaltet.
- Gerätebefunde zum buchbezogenen ONYX-Sync und zu KOReader dokumentiert.

## 0.2.0 · 2026-12-06

- E-Ink-Startseite mit Cover, Fortschritt und zuletzt gelesenen Büchern.
- Lokaler SQLite-Index für EPUB und PDF mit Unterordnern, Suche, Sortierung, Filtern und drei Ansichten.
- Buchdetails mit bearbeitbarem Lesestatus, Favoriten, Autoren- und Seriengruppen und persönlichen Leselisten.
- App-Übersicht, vier Designs und Einstellungen für Startansicht und Verzögerung.
- Die eingerichtete Ordnerfreigabe und das automatische Weiterlesen bleiben beim Update von 0.1.4-dev erhalten.

## 0.1.4-dev · 2026-12-06

- Optionaler Android-Startbildschirm mit automatischem Buchstart in NeoReader nach einem Geräteneustart.
- Einmaliger Startversuch pro Neustart mit drei Sekunden Wartezeit und Abbruchmöglichkeit.
- Auswahl des nächsten verfügbaren Buchs, falls BOOX beim zuletzt gelesenen Buch noch einen Eintrag zu einer gelöschten Datei führt.

## 0.1.3 · 2026-12-06

- Auswahl des zuletzt gelesenen lokalen Buchs anhand von `lastAccess` aus BOOX-Metadaten.
- Dauerhafte Lesefreigabe für einen Bücherordner über die Android-Dateiauswahl.

## 0.1.2-dev · 2026-12-06

- Manueller NeoReader-Test für EPUB und PDF über Androids Dokumentauswahl und vorübergehende Lesefreigabe.

## 0.1.1 · 2026-12-06

- Diagnoseansicht zum Prüfen des BOOX-Metadaten-Endpunkts und der NeoReader-Paketsichtbarkeit. Bericht kann auf Wunsch über Android geteilt werden.

## 0.1.0 · 2026-12-06

- Android-Projekt mit Kotlin, nativen Views und Gradle-Wrapper angelegt.
- Projektwissen, Roadmap, Gerätetest und Beschreibung der Mockups im Projekt abgelegt.
