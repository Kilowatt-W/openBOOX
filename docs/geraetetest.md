# Diagnose auf dem BOOX Go Color 7 Gen II

Für den Test werden ein lokales EPUB und PDF benötigt. Beide zunächst in der BOOX-Bibliothek mit NeoReader öffnen, jeweils zu einer wiedererkennbaren Position blättern und den Reader normal verlassen. Die APK und die Installationswege stehen in der [README](../README.md).

1. openBOOX öffnen und **Diagnose starten** wählen. System-Build, NeoReader-Version, Ergebnis der Metadatenabfrage und gegebenenfalls Spaltennamen festhalten. Falls der Endpunkt leer ist, beide Bücher nacheinander in NeoReader öffnen und die Diagnose wiederholen.
2. **EPUB oder PDF auswählen** wählen und dasselbe lokale EPUB im Android-Dateidialog auswählen. Festhalten, ob NeoReader startet, das richtige Dokument öffnet und die bekannte Leseposition wieder anzeigt. Nach der Rückkehr zur App den Status festhalten.
3. Schritt 2 mit dem PDF wiederholen. Bei blockiertem Intent den Status in openBOOX festhalten. Bei sichtbarem NeoReader-Fehler zusätzlich die dort angezeigte Meldung notieren.
4. Über **Diagnosebericht teilen** bei Bedarf einen Textbericht erzeugen. Die Beobachtungen zur Leseposition und die in den BOOX-Einstellungen angezeigte Firmware-Version ergänzen.

## Auswertung

| Prüfung | Was das Ergebnis belegt |
| --- | --- |
| BOOX-Metadaten lesbar | Der getestete Endpunkt ist für openBOOX auf dieser Firmware lesbar. Die Spaltennamen liefern Kandidaten für spätere Abfragen. |
| BOOX-Metadaten leer | Der Endpunkt hat einen Cursor ohne Zeilen geliefert. |
| Provider unsichtbar oder Zugriff verweigert | openBOOX konnte den Endpunkt unter den Berechtigungen der App nicht auslesen. |
| Öffnen an NeoReader übergeben | Android hat den Startaufruf akzeptiert. Buch und Position werden in NeoReader kontrolliert. |
| NeoReader nimmt diese Dokument-URI nicht an | Android konnte den paketgebundenen Öffnen-Intent für das Dokument nicht zustellen. |
| Android verweigert Start oder Lesefreigabe | Beim Aufruf wurde eine Berechtigungsprüfung abgelehnt. |

## Automatisch weiterlesen nach Neustart

1. Zwei Testbücher im selben lokalen Bücherordner in NeoReader nacheinander öffnen. Leseposition im zweiten Buch eindeutig markieren und NeoReader normal verlassen.
2. In den BOOX-Freeze-Einstellungen das Einfrieren für openBOOX ausschalten. Den Testordner in openBOOX freigeben, openBOOX als Android-Start-App auswählen und **Nach einem Neustart automatisch weiterlesen** aktivieren. Vor dem Neustart kann über **Jetzt weiterlesen** das zuletzt gelesene Buch geprüft werden.
3. Das Gerät neu starten und gegebenenfalls entsperren. In NeoReader prüfen, ob das zweite Buch an der bekannten Leseposition erscheint.
4. Die Android-Home-Taste betätigen. openBOOX soll im selben Neustartzyklus kein weiteres Buch automatisch öffnen.
5. Für den Test mit gelöschter Datei das zuletzt gelesene Testbuch lokal entfernen und prüfen, ob der nächste Neustart das ältere, noch vorhandene Buch öffnet.
6. Die ursprüngliche Start-App über **Start-App wechseln** wieder auswählen. Abbruch während der Verzögerung, Standby, PDF und vollständiges Ausschalten lassen sich separat prüfen.

## Bibliothek in 0.2.0

1. **Bibliothek** öffnen und nach Abschluss des Einlesens die Gesamtzahl prüfen. In **Lesen** kontrollieren, ob Cover und Fortschritt der zuletzt gelesenen Titel sichtbar sind.
2. Nach einem eindeutigen Testbegriff ohne Treffer suchen und den Suchtext leeren. Danach Sortierung, Filter und Coveransicht ausprobieren.
3. Eine Testleseliste anlegen, ihr über die Buchdetails ein Buch zuordnen und die Zuordnung in **Sammlungen** prüfen. Anschließend die Testleseliste entfernen.
4. Über **Apps** die Liste der installierten Apps öffnen. In **Einstellungen** prüfen, ob die Ordnerfreigabe und die Einstellung für automatisches Weiterlesen beim APK-Update erhalten geblieben sind.

## Reader-Auswahl und Sync-Abfrage in 0.2.1

1. Ein separates EPUB in den freigegebenen Ordner kopieren, in openBOOX auswählen und **Öffnen mit … → KOReader** wählen. Prüfen, ob KOReader die Originaldatei öffnet und nach erneutem Start die dort gespeicherte Leseposition zeigt.
2. In NeoReader die lokale Position des letzten Buchs erfassen. In der BOOX-Bibliothek das Buch lange drücken und im Reiter **Synchronisieren** den ONYX-Schalter für dieses Buch ausschalten.
3. Das Gerät neu starten. Abfrage, einmaligen Start und die Leseposition prüfen. Danach den ursprünglichen Buchschalter wiederherstellen, sofern der Test vorübergehend sein soll.

## Technische Referenzen

- Android-Dokumentauswahl und Dokumentfreigaben. [Android Intent API](https://developer.android.com/reference/android/content/Intent)
- Sichtbarkeit von Paketen und Inhaltsanbietern. [Android Package Visibility](https://developer.android.com/training/package-visibility/use-cases)
- Frühere BOOX-Integrationen als Referenz für die Diagnose. [SuperBOOX](https://github.com/rn-os/superboox) und [Onyx Progress Sync](https://github.com/Tukks/onyxbooxsync.koplugin)
