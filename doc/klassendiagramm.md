# O2Ring Monitor - Klassenuebersicht

## Architektur-Diagramm

```
                         +-----------+
                         |  App.java |
                         | (extends  |
                         | Application)
                         +-----+-----+
                               |
                               v
                       +-------+--------+
                       | MainWindow     |
                       | (implements    |
                       | BleEventListener)
                       +---+---+---+---+
                           |   |   |   |
              +------------+   |   |   +------------+
              |                |   |                |
              v                v   v                v
    +---------+----+  +--------+  +--------+  +-----+------+
    |Connection    |  |LiveTab |  |History |  |DebugTab    |
    |Toolbar       |  |        |  |Tab     |  |            |
    +--------------+  +---+----+  +--------+  +------------+
                          |
               +----------+----------+
               |                     |
               v                     v
        +------+-------+    +-------+--------+
        |RealtimeLineChart|  |SessionLineChart |
        +--------------+    +----------------+

    +------------------+
    | BleBridge        |  <--- managed by MainWindow
    | (ProcessBuilder) |
    +--------+---------+
             |
             | stdin/stdout JSON-Lines
             |
    +--------+---------+
    | o2ring_ble.py    |
    | (Python/BLEAK)   |
    +------------------+
```

## Package: com.o2ring

### App.java
- **Typ**: Klasse (extends `javafx.application.Application`)
- **Zweck**: Einstiegspunkt, erzeugt MainWindow
- **Methoden**:
  - `start(Stage)` - Erzeugt MainWindow und zeigt es an
  - `stop()` - Ruft MainWindow.shutdown() auf
  - `main(String[])` - Startet JavaFX via launch()

---

## Package: com.o2ring.model

### OximetryReading.java
- **Typ**: Record
- **Felder**: `timestamp (long)`, `spo2 (int)`, `heartRate (int)`, `motion (int)`, `fingerOff (boolean)`
- **Methoden**:
  - `isValid()` - Prueft ob Werte in gueltigen Bereichen (SpO2 70-100, HR 30-250, Finger erkannt)

### DeviceInfo.java
- **Typ**: Record
- **Felder**: `name (String)`, `address (String)`, `rssi (int)`
- **Zweck**: Informationen ueber ein gefundenes BLE-Geraet

### SessionData.java
- **Typ**: Record
- **Felder**: `sessionIndex (int)`, `startTimestamp (long)`, `durationSeconds (int)`, `readings (List<OximetryReading>)`
- **Zweck**: Eine gespeicherte Aufnahme-Session vom Ring

### ConnectionState.java
- **Typ**: Enum
- **Werte**: `DISCONNECTED`, `SCANNING`, `CONNECTING`, `CONNECTED`, `ERROR`
- **Zweck**: Zustandsmaschine fuer die BLE-Verbindung

---

## Package: com.o2ring.ble

### BleEventListener.java
- **Typ**: Functional Interface
- **Methode**: `onBleEvent(BleEvent event)`
- **Zweck**: Callback fuer BLE-Events, implementiert von MainWindow

### BleCommand.java
- **Typ**: Sealed Interface
- **Implementierungen**:
  - `Scan(int timeoutSeconds)` - BLE-Scan starten
  - `Connect(String address)` - Mit Geraet verbinden
  - `Disconnect()` - Verbindung trennen
  - `ReadStored(int sessionIndex)` - Gespeicherte Session lesen
  - `Quit()` - Python-Prozess beenden
- **Methode**: `toJson()` - Serialisiert als JSON fuer Python stdin

### BleEvent.java
- **Typ**: Sealed Interface
- **Events von Python** (via fromJson):
  - `Ready()` - Python-Bridge bereit
  - `ScanStarted()` - Scan laeuft
  - `DeviceFound(DeviceInfo)` - Geraet gefunden
  - `ScanComplete(int deviceCount)` - Scan abgeschlossen
  - `Connecting(String address)` - Verbindungsaufbau
  - `Connected(String address, String name)` - Verbunden
  - `Data(OximetryReading reading)` - Echtzeit-Messwert
  - `StoredSession(SessionData session)` - Gespeicherte Session
  - `Disconnected(String reason)` - Getrennt
  - `Error(String message, String code)` - Fehler
- **Debug-Events** (intern erzeugt von BleBridge):
  - `PythonLog(String message)` - stderr vom Python-Prozess
  - `CommandSent(String json)` - An Python gesendeter Befehl
  - `RawReceived(String json)` - Rohe JSON-Zeile von Python
- **Statische Methode**: `fromJson(String jsonLine)` - Parst JSON zu Event

### BleBridge.java
- **Typ**: Klasse (implements AutoCloseable)
- **Zweck**: Verwaltet Python-Subprozess, bidirektionale JSON-Lines Kommunikation
- **Felder**:
  - `pythonProcess (Process)` - Der Python-Subprozess
  - `toProcess (BufferedWriter)` - Schreibt auf Python stdin
  - `fromProcess (BufferedReader)` - Liest von Python stdout
  - `listeners (List<BleEventListener>)` - Event-Empfaenger
  - `running (volatile boolean)` - Laufzustand
- **Methoden**:
  - `start()` - Findet Python, prueft BLEAK, startet Subprozess + Reader-Threads
  - `sendScan(int timeout)` - Sendet Scan-Befehl
  - `sendConnect(String address)` - Sendet Connect-Befehl
  - `sendDisconnect()` - Sendet Disconnect-Befehl
  - `sendReadStored(int sessionIndex)` - Sendet ReadStored-Befehl
  - `close()` - Sendet Quit, zerstoert Prozess
- **Interne Threads**:
  - `readerLoop()` - Liest stdout, dispatcht RawReceived + geparste Events
  - `stderrLoop()` - Liest stderr, dispatcht PythonLog Events

---

## Package: com.o2ring.ui

### MainWindow.java
- **Typ**: Klasse (implements BleEventListener)
- **Zweck**: Zentraler Koordinator - baut Layout, verdrahtet BLE-Events mit UI
- **Layout**: BorderPane (Top=Toolbar, Center=TabPane, Bottom=StatusBar)
- **Kernlogik**:
  - `handleConnect()` - Startet BleBridge + Scan in neuem Thread
  - `handleBleEvent(BleEvent)` - Switch ueber alle Event-Typen, aktualisiert UI
  - `connectToDevice(DeviceInfo)` - Verbindet nach Scan
- **Event-Fluss**: BleBridge Thread -> Platform.runLater() -> handleBleEvent() -> UI Updates

### ConnectionToolbar.java
- **Typ**: Klasse (extends HBox)
- **Elemente**: Verbinden-Button, Trennen-Button, ProgressIndicator, Status-Circle, Geraetename
- **Methoden**:
  - `setConnectionState(ConnectionState)` - Aktualisiert alle Elemente je nach Zustand
  - `setDeviceName(String)` - Zeigt Geraetename
  - `setOnConnectAction/setOnDisconnectAction(Runnable)` - Callbacks

### LiveTab.java
- **Typ**: Klasse (extends Tab)
- **Elemente**: Grosse SpO2/HR Zahlen (52px), Bewegungs-/Finger-Anzeige, 2 RealtimeLineCharts
- **Methoden**:
  - `addReading(OximetryReading)` - Aktualisiert Zahlen + Charts (nur bei isValid())
  - `reset()` - Setzt alles zurueck
- **Farbcodierung**: Gruen (normal), Gelb (Warnung), Rot (kritisch)

### HistoryTab.java
- **Typ**: Klasse (extends Tab)
- **Elemente**: Session-ComboBox, Laden-Button, ProgressBar, 2 SessionLineCharts, Info-Label
- **Methoden**:
  - `setSessionData(SessionData)` - Laedt Session in Charts
  - `setLoading(boolean)` - Zeigt/versteckt Ladebalken
  - `setOnLoadAction(IntConsumer)` - Callback fuer Session-Index

### DebugTab.java
- **Typ**: Klasse (extends Tab)
- **Zweck**: Scrollendes Debug-Log fuer gesamte BLE-Kommunikation
- **Elemente**: TextArea (monospace), Loeschen-Button, Pause-ToggleButton
- **Methoden**:
  - `log(String category, String message)` - Allgemeines Logging mit Timestamp
  - `logCommand(String json)` - [CMD] Gesendete Befehle
  - `logEvent(String json)` - [EVT] Empfangene JSON-Zeilen
  - `logPython(String message)` - [PY] Python stderr (Raw Hex etc.)
  - `logData(spo2, hr, motion, fingerOff, valid)` - [DATA] Geparste Werte
  - `logError(String message)` - [ERR] Fehler
  - `logInfo(String message)` - [INFO] Status-Meldungen
- **Limit**: Max 1000 Zeilen, aelteste werden entfernt

### StatusBar.java
- **Typ**: Klasse (extends HBox)
- **Elemente**: Timestamp-Label, Message-Label
- **Methoden**:
  - `setMessage(String)` - Normale Meldung (weiss)
  - `setError(String)` - Fehlermeldung (rot)

### DeviceSelectionDialog.java
- **Typ**: Klasse (extends Dialog<DeviceInfo>)
- **Zweck**: Auswahldialog wenn mehrere O2Rings gefunden werden
- **Statische Methode**: `showAndSelect(List<DeviceInfo>)` - Zeigt Dialog, gibt Auswahl zurueck

---

## Package: com.o2ring.chart

### RealtimeLineChart.java
- **Typ**: Klasse (extends LineChart<Number, Number>)
- **Zweck**: Auto-scrollender Chart fuer Live-Daten (letzte 5 Minuten)
- **Konfiguration**: Max 75 Datenpunkte, Animation deaktiviert, keine Symbole
- **Methoden**:
  - `addDataPoint(long timestampMs, double value)` - Fuegt Punkt hinzu, scrollt X-Achse
  - `clear()` - Loescht alle Daten

### SessionLineChart.java
- **Typ**: Klasse (extends LineChart<Number, Number>)
- **Zweck**: Statischer Chart fuer komplette gespeicherte Sessions
- **Konfiguration**: Downsampling auf max 500 Punkte, X-Achse in Minuten
- **Methoden**:
  - `loadSession(SessionData, ToDoubleFunction<OximetryReading>)` - Laedt Session mit Wert-Extraktor
  - `clear()` - Loescht alle Daten

---

## Package: com.o2ring.util

### PythonLocator.java
- **Typ**: Finale Klasse (Utility)
- **Zweck**: Findet Python 3 auf dem System und prueft BLEAK-Installation
- **Methoden**:
  - `findPython()` - Probiert "python", "python3", "py -3" durch
  - `isBleakInstalled(String pythonPath)` - Prueft `import bleak`

### TimeFormatter.java
- **Typ**: Finale Klasse (Utility)
- **Methoden**:
  - `formatElapsedMinutes(long ms)` - "5:30" oder "1:23:45"
  - `formatTimestamp(long epochMs)` - "22:15:30"
  - `formatDate(long epochMs)` - "2024-02-18"
  - `formatDateTime(long epochMs)` - "2024-02-18 22:15"
  - `formatDuration(int seconds)` - "8h 15m"

---

## Python-Script: o2ring_ble.py

### O2RingBridge Klasse
- **Zweck**: Async BLE-Kommunikation mit O2Ring via BLEAK
- **Protokoll**: JSON-Lines auf stdin (Befehle) / stdout (Events) / stderr (Debug)
- **BLE UUIDs**:
  - Service: `14839ac4-7d7e-415c-9a42-167340cf2339`
  - Write:   `8b00ace7-eb0b-49b0-bbe9-9aee0a26e1a3`
  - Notify:  `0734594a-a8e7-4b1a-a6b1-cd5243059a57`
- **Startbefehl**: `0xAA 0x17 0xE8 0x00 0x00 0x00 0x00 0x1B` — wird nach connect an Write-Characteristic gesendet, damit der Ring mit dem Datenstream beginnt
- **Methoden**:
  - `scan(timeout)` - Sucht nach O2Ring/Viatom Geraeten
  - `connect(address)` - Verbindet, abonniert Notify-Characteristic, sendet Startbefehl
  - `disconnect()` - Trennt Verbindung
  - `_handle_notification(sender, data)` - Parst 20-Byte BLE-Pakete
  - `read_stored_session(index)` - Liest gespeicherte Session (Protokoll WIP)
  - `process_command(json)` - Verarbeitet Befehl von Java
  - `run()` - Hauptschleife mit stdin-Reader-Thread

### Datenpaket-Format (verifiziert mit echtem Geraet)
```
Byte  7: SpO2 in Prozent (70-100, 255 = kein Finger)
Byte  8: Herzfrequenz in bpm (30-250, 255 = kein Finger)
Byte 14: Batterie in Prozent
Byte 16: Bewegungsindex
Byte 17: Perfusion Index
Byte 18: Tragestatus (0 = nicht getragen, >0 = getragen)
```
Protokoll basiert auf dem Reverse-Engineering von [ecostech/viatom-ble](https://github.com/ecostech/viatom-ble) und wurde mit einem echten O2Ring erfolgreich getestet.

---

## Ressourcen

### style.css
- Dark Theme (Catppuccin Mocha Farbpalette)
- Styling fuer: Root, Toolbar, Tabs, Charts, Buttons, StatusBar, Debug-Log

### requirements.txt
- `bleak>=0.21.0`

---

## Datenfluss

```
1. User klickt "Verbinden"
2. MainWindow.handleConnect() -> BleBridge.start() + sendScan()
3. BleBridge startet Python-Prozess, sendet {"cmd":"scan"} auf stdin
4. Python scannt via BLEAK, sendet device_found Events auf stdout
5. BleBridge.readerLoop() liest JSON, dispatcht Events
6. MainWindow.onBleEvent() -> Platform.runLater() -> handleBleEvent()
7. Bei 1 Geraet: auto-connect / Bei mehreren: DeviceSelectionDialog
8. Python verbindet, abonniert Notify-Characteristic
9. Python sendet Startbefehl (0xAA 0x17 0xE8 ...) auf Write-Characteristic
10. O2Ring beginnt Echtzeit-Datenstream (20-Byte-Pakete, alle 1-4s)
11. Python parst Bytes (SpO2=Byte7, HR=Byte8, ...), sendet data Events
12. LiveTab.addReading() aktualisiert Zahlen + Charts
13. DebugTab loggt alles mit (CMD, EVT, PY, DATA, ERR, Paketzaehler)
```

---

## Screenshots der Anwendung

### Live-Tab
![Live-Tab](images/screenshot-live-tab.png)

*Echtzeit-Anzeige von SpO2, Herzfrequenz und Bewegung mit farbcodierten Charts.*

### Debug-Tab
![Debug-Tab](images/screenshot-debug-tab.png)

*Debug-Konsole zeigt die gesamte BLE-Kommunikation: Befehle, Events, Raw-Hex-Daten.*

---

## Bilder aktualisieren

Screenshots koennen mit folgenden Schritten aktualisiert werden:
1. App starten: `mvn javafx:run`
2. Screenshots mit Windows Snipping Tool (Win+Shift+S) erstellen
3. Bilder speichern als PNG in `doc/images/`:
   - `screenshot-live-tab.png` - Live-Tab mit aktiver Messung
   - `screenshot-debug-tab.png` - Debug-Tab mit BLE-Daten
   - `o2ring-device.jpg` - Foto des O2Ring-Geraets
