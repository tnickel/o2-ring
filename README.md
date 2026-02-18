# O2Ring Monitor

**Ein Testprojekt, das zeigt, was mit KI-gestuetzter Entwicklung in kurzer Zeit moeglich ist — inklusive Bluetooth-Hardwareansteuerung.**

JavaFX-Desktop-Anwendung zur Echtzeit-Ueberwachung eines **Wellue/Viatom O2Ring** Pulsoximeter-Rings ueber Bluetooth Low Energy.

<!-- O2Ring Geraet -->
![O2Ring Pulsoximeter](doc/images/o2ring-device.jpg)

## Ueber dieses Projekt

Dieses Projekt wurde als Experiment mit **Claude Code** (Anthropic) erstellt — komplett von der ersten Zeile bis zur funktionierenden Hardware-Anbindung in nur **ca. 2 Stunden**. Das beinhaltet die Einrichtung von Claude Code selbst, die Nachinstallation aller benoetigten Tools (Maven, JavaFX, BLEAK, GitHub CLI) sowie die vollstaendige Implementierung mit 20 Java-Klassen und einem Python-BLE-Bridge-Script.

**Das Ergebnis:** Die Verbindung zum O2Ring funktioniert, Sauerstoffsaettigung und Herzfrequenz werden live angezeigt — echte Bluetooth-Hardwareansteuerung eines medizinischen Geraets, umgesetzt mit KI-Unterstuetzung.

Das Projekt ist bewusst als **offene Basis** angelegt. Wer einen O2Ring besitzt, kann es gerne ausprobieren, forken und nach Belieben erweitern — z.B. um Datenlogging, Alarme, historische Auswertungen oder eine komplett eigene Oberflaeche.

## Features

- **BLE-Verbindung** zum O2Ring ueber Bluetooth Low Energy (via Python/BLEAK Bridge)
- **Echtzeit-Anzeige** von SpO2 (Sauerstoffsaettigung) und Herzfrequenz als grosse, farbcodierte Zahlen
- **Live-Charts** mit auto-scrollenden Liniendiagrammen (letzte 5 Minuten)
- **Batterie- und Tragestatus** direkt vom Geraet
- **Debug-Konsole** zur Diagnose der BLE-Kommunikation (Raw Hex Packets, JSON-Events, Paketzaehler)
- **Dark Theme** im modernen Design (Catppuccin Mocha Farbpalette)

## Voraussetzungen

- **Java 21** (JDK)
- **Python 3.7+** mit [BLEAK](https://github.com/hbldh/bleak) Bibliothek
- **Bluetooth** am PC aktiviert
- **Wellue O2Ring** eingeschaltet und am Finger tragend

## Installation

### 1. Repository klonen

```bash
git clone https://github.com/tnickel/o2-ring.git
cd o2-ring
```

### 2. Python-Abhaengigkeit installieren

```bash
pip install bleak
```

### 3. Projekt bauen

```bash
mvn compile
```

## Starten

### Via Maven (empfohlen)

```bash
mvn javafx:run
```

### Via Eclipse

1. **File > Import > Existing Maven Projects** > Verzeichnis `o2-ring` auswaehlen
2. Rechtsklick auf `App.java` > **Run As > Java Application**
3. Falls JavaFX-Fehler: Run Configuration > VM Arguments:
   ```
   --add-modules javafx.controls,javafx.fxml
   ```

## Screenshots

### Live-Tab: Echtzeit-Ueberwachung
![Live-Tab mit SpO2 und Herzfrequenz](doc/images/screenshot-live-tab.png)

### Debug-Tab: BLE-Kommunikation
![Debug-Konsole mit Raw-Daten](doc/images/screenshot-debug-tab.png)

## Bedienung

1. **O2Ring an den Finger** stecken und warten bis die gruene LED stabil leuchtet
2. **Verbinden**: Klick auf "Verbinden" startet den BLE-Scan
3. **Live-Tab**: Zeigt Echtzeit SpO2, Herzfrequenz, Bewegung und Batteriestatus
4. **Debug-Tab**: Zeigt die gesamte BLE-Kommunikation zur Fehlerdiagnose

## Architektur

```
JavaFX GUI (Java 21)
    |
    | Platform.runLater() / BleEventListener
    |
BleBridge (ProcessBuilder, stdin/stdout JSON-Lines)
    |
    | Subprozess
    |
o2ring_ble.py (Python + BLEAK)
    |
    | Bluetooth Low Energy
    |
Wellue O2Ring
```

Die Kommunikation zwischen Java und Python erfolgt ueber **JSON-Lines** auf stdin/stdout.
Befehle (scan, connect, disconnect) gehen von Java an Python. Events (device_found, data, error)
kommen von Python zurueck. Nach dem Verbinden wird ein Startbefehl (`0xAA 0x17 0xE8 ...`) an den
Ring gesendet, damit dieser mit dem Echtzeit-Datenstream beginnt.

## BLE-Protokoll

| Parameter | Wert |
|---|---|
| Service UUID | `14839AC4-7D7E-415C-9A42-167340CF2339` |
| Write Characteristic | `8B00ACE7-EB0B-49B0-BBE9-9AEE0A26E1A3` |
| Notify Characteristic | `0734594A-A8E7-4B1A-A6B1-CD5243059A57` |
| Startbefehl | `0xAA 0x17 0xE8 0x00 0x00 0x00 0x00 0x1B` |
| Datenintervall | ca. 1-4 Sekunden |

### Datenpaket (20 Bytes)

| Byte | Inhalt |
|---|---|
| 7 | SpO2 (%) |
| 8 | Herzfrequenz (bpm) |
| 14 | Batterie (%) |
| 16 | Bewegung |
| 17 | Perfusion Index |
| 18 | Tragestatus (0 = nicht getragen) |

## Projektstruktur

```
o2-ring/
  pom.xml
  README.md
  doc/
    klassendiagramm.md              Interne Klassenreferenz
    images/                         Screenshots und Geraetebild
  src/main/java/com/o2ring/
    App.java                        Einstiegspunkt (JavaFX Application)
    model/                          Datenmodelle (Records, Enums)
    ble/                            BLE-Bridge (Sealed Interfaces, Python-Prozess)
    ui/                             JavaFX UI-Komponenten (6 Klassen)
    chart/                          Echtzeit- und Session-Diagramme
    util/                           Hilfsfunktionen (Python-Suche, Zeitformatierung)
  src/main/resources/
    com/o2ring/style.css            Dark-Theme Stylesheet
    python/o2ring_ble.py            Python BLE-Bridge Script
    python/requirements.txt         Python-Abhaengigkeiten
```

## Technologie-Stack

- **Java 21** mit Records, Sealed Interfaces, Pattern Matching
- **JavaFX 21.0.1** fuer die grafische Oberflaeche
- **Gson 2.10.1** fuer JSON-Parsing
- **Python 3** + **BLEAK** fuer BLE-Kommunikation
- **Maven** als Build-System

## Ideen zur Erweiterung

Dieses Projekt ist eine solide Basis, die nach Belieben weiterentwickelt werden kann:

- **Datenlogging** — Messwerte in CSV oder Datenbank speichern
- **Alarme** — Warnung bei SpO2 unter einem Schwellwert
- **Nachtaufzeichnung** — Langzeitaufnahme ueber mehrere Stunden mit Auswertung
- **Gespeicherte Sessions** — Aufnahmen vom Ring herunterladen und anzeigen
- **Statistiken** — Min/Max/Durchschnitt, Trendanalyse
- **Export** — PDF-Reports oder Integration mit Gesundheits-Apps

## Entstehung

Dieses Projekt entstand als Testprojekt mit **Claude Code** von Anthropic. Vom leeren Repository bis zur funktionierenden Bluetooth-Hardware-Anbindung vergingen nur etwa 2 Stunden — inklusive der Einrichtung der gesamten Entwicklungsumgebung (Claude Code, Maven, GitHub CLI, BLEAK).

Bemerkenswert ist, dass das Projekt echte **Hardwareansteuerung** beinhaltet: Bluetooth Low Energy Kommunikation mit einem medizinischen Geraet, Reverse-Engineering des Viatom-BLE-Protokolls und Echtzeit-Datenverarbeitung. Claude Code hat dabei nicht nur den Code geschrieben, sondern auch das BLE-Protokoll recherchiert, Fehler diagnostiziert und iterativ Loesungen gefunden.

## Lizenz

MIT License — frei verwendbar, auch kommerziell.
