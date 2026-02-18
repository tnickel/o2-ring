# O2Ring Monitor

JavaFX-Desktop-Anwendung zur Echtzeit-Ueberwachung eines **Wellue/Viatom O2Ring** Pulsoximeter-Rings.

## Features

- **BLE-Verbindung** zum O2Ring ueber Bluetooth Low Energy (via Python/BLEAK Bridge)
- **Echtzeit-Anzeige** von SpO2 (Sauerstoffsaettigung) und Herzfrequenz als grosse Zahlen
- **Live-Charts** mit auto-scrollenden Liniendiagrammen (letzte 5 Minuten)
- **Verlaufs-Tab** zum Laden gespeicherter Sessions vom Ring
- **Debug-Konsole** zur Diagnose der BLE-Kommunikation (Raw Hex Packets, JSON-Events)
- **Dark Theme** mit farbcodierter Anzeige (gruen/gelb/rot je nach Wert)

## Voraussetzungen

- **Java 21** (JDK)
- **Python 3.7+** mit [BLEAK](https://github.com/hbldh/bleak) Bibliothek
- **Bluetooth** am PC aktiviert
- **Wellue O2Ring** eingeschaltet und in Reichweite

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

## Bedienung

1. **Verbinden**: Klick auf "Verbinden" startet den BLE-Scan
2. **Live-Tab**: Zeigt Echtzeit SpO2, Herzfrequenz und Bewegung
3. **Verlauf-Tab**: Session auswaehlen und "Laden" fuer gespeicherte Daten
4. **Debug-Tab**: Zeigt gesamte BLE-Kommunikation zur Fehlerdiagnose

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
kommen von Python zurueck. Python stderr wird fuer Debug-Logs genutzt.

## BLE Details

| Parameter | Wert |
|---|---|
| Service UUID | `14839AC4-7D7E-415C-9A42-167340CF2339` |
| Write Characteristic | `8B00ACE7-EB0B-49B0-BBE9-9AEE0A26E1A3` |
| Notify Characteristic | `0734594A-A8E7-4B1A-A6B1-CD5243059A57` |
| Datenintervall | ca. 4 Sekunden |
| SpO2-Bereich | 70-99% |
| Herzfrequenz-Bereich | 30-250 bpm |

## Projektstruktur

```
o2-ring/
  pom.xml
  README.md
  doc/
    klassendiagramm.md
  src/main/java/com/o2ring/
    App.java                          Einstiegspunkt (JavaFX Application)
    model/                            Datenmodelle
    ble/                              BLE-Bridge (Python-Prozess-Management)
    ui/                               JavaFX UI-Komponenten
    chart/                            Diagramm-Komponenten
    util/                             Hilfsfunktionen
  src/main/resources/
    com/o2ring/style.css              Dark-Theme Stylesheet
    python/o2ring_ble.py              Python BLE-Bridge Script
    python/requirements.txt           Python-Abhaengigkeiten
```

## Technologie-Stack

- **Java 21** mit Records, Sealed Interfaces, Pattern Matching
- **JavaFX 21.0.1** (Controls, FXML)
- **Gson 2.10.1** fuer JSON-Parsing
- **Python 3.12** + **BLEAK 2.1** fuer BLE-Kommunikation
- **Maven** als Build-System

## Lizenz

MIT License - siehe [LICENSE](LICENSE)
