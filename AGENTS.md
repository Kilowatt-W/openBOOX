# openBOOX entwickeln

- Lies `PROJECT_MEMORY.md` und `ROADMAP.md` vor Änderungen an Integrationen oder App-Start.
- Schreibe Kotlin und native Android-Views mit XML. Die Mindestversion ist Android 10, API 29.
- Kapsle BOOX- und NeoReader-Aufrufe im Integrationscode. Verwende Android-Dateifreigaben per Storage Access Framework und beschränke die Paketsichtbarkeit auf benötigte Schnittstellen.
- Halte Host-Builds, Beobachtungen auf anderen Geräten und bestätigte Ergebnisse auf dem Go Color 7 Gen II auseinander. Dokumentiere Gerätebefunde mit der getesteten Firmware in `PROJECT_MEMORY.md`.
- Halte Berichte frei von Buchtiteln, Dokument-URIs, Dateipfaden, Seriennummern und Lesedaten. Die App arbeitet lokal. Root, Firmware-Eingriffe und externe Veröffentlichungen erfordern einen gesonderten Auftrag.
- Verwende für Gerätetests die signierte Release-APK mit der vorgesehenen stabilen Versionsnummer. Installiere sie zuerst auf dem BOOX und halte ihre SHA-256-Prüfsumme fest. Veröffentliche erst nach ausdrücklicher Nutzerbestätigung des Tests genau diese APK auf GitHub. Bei einem neuen Build gilt die Bestätigung erst nach erneutem Test.
- Lade die bestätigte APK für die Update-Funktion nach Kilowatt-W/kw-releases hoch. Verwende den Tag openboox-vX.Y.Z und den APK-Namen openBOOX-X.Y.Z.apk. Verwende einen Release-Token ausschließlich beim Veröffentlichen.
- Prüfe Android-Änderungen mit `./gradlew :app:assembleDebug :app:lintDebug`. Aktualisiere `CHANGELOG.md` bei sichtbaren Änderungen.

- Aktualisiere die deutsche und englische README gemeinsam, wenn sich Funktionen, Einrichtung oder unterstützte Versionen ändern. Halte den Changelog und Screenshots bei sichtbaren Änderungen aktuell. Verwende für öffentliche Screenshots ausschließlich Beispieldaten.
