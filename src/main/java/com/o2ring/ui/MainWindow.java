package com.o2ring.ui;

import com.o2ring.ble.BleBridge;
import com.o2ring.ble.BleEvent;
import com.o2ring.ble.BleEventListener;
import com.o2ring.model.ConnectionState;
import com.o2ring.model.DeviceInfo;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MainWindow implements BleEventListener {

    private final Stage stage;
    private final BleBridge bleBridge;
    private final ConnectionToolbar connectionToolbar;
    private final LiveTab liveTab;
    private final HistoryTab historyTab;
    private final DebugTab debugTab;
    private final StatusBar statusBar;

    private final List<DeviceInfo> foundDevices = new ArrayList<>();
    private ConnectionState currentState = ConnectionState.DISCONNECTED;

    public MainWindow(Stage stage) {
        this.stage = stage;
        this.bleBridge = new BleBridge();
        this.connectionToolbar = new ConnectionToolbar();
        this.liveTab = new LiveTab();
        this.historyTab = new HistoryTab();
        this.debugTab = new DebugTab();
        this.statusBar = new StatusBar();

        setupActions();
        bleBridge.addListener(this);
    }

    private void setupActions() {
        connectionToolbar.setOnConnectAction(this::handleConnect);
        connectionToolbar.setOnDisconnectAction(this::handleDisconnect);
        historyTab.setOnLoadAction(this::handleLoadSession);
    }

    private void handleConnect() {
        foundDevices.clear();
        liveTab.reset();
        setState(ConnectionState.SCANNING);
        statusBar.setMessage("Starte BLE-Scan...");

        new Thread(() -> {
            try {
                if (!bleBridge.isRunning()) {
                    bleBridge.start();
                }
                bleBridge.sendScan(10);
            } catch (IOException e) {
                Platform.runLater(() -> {
                    setState(ConnectionState.ERROR);
                    statusBar.setError(e.getMessage());
                    showErrorDialog("Verbindungsfehler", e.getMessage());
                });
            }
        }, "ble-connect").start();
    }

    private void handleDisconnect() {
        bleBridge.sendDisconnect();
        setState(ConnectionState.DISCONNECTED);
        statusBar.setMessage("Verbindung getrennt.");
    }

    private void handleLoadSession(int sessionIndex) {
        if (currentState != ConnectionState.CONNECTED) {
            statusBar.setError("Nicht verbunden. Bitte zuerst verbinden.");
            return;
        }
        historyTab.setLoading(true);
        statusBar.setMessage("Lade Session " + (sessionIndex + 1) + "...");
        bleBridge.sendReadStored(sessionIndex);
    }

    @Override
    public void onBleEvent(BleEvent event) {
        Platform.runLater(() -> handleBleEvent(event));
    }

    private void handleBleEvent(BleEvent event) {
        switch (event) {
            // Debug events - only log, no UI action
            case BleEvent.CommandSent cmd ->
                debugTab.logCommand(cmd.json());

            case BleEvent.RawReceived raw ->
                debugTab.logEvent(raw.json());

            case BleEvent.PythonLog pyLog ->
                debugTab.logPython(pyLog.message());

            // Regular events
            case BleEvent.Ready ready -> {
                debugTab.logInfo("BLE-Bridge bereit");
                statusBar.setMessage("BLE-Bridge bereit.");
            }

            case BleEvent.ScanStarted scanStarted -> {
                debugTab.logInfo("Scan gestartet");
                statusBar.setMessage("Suche nach O2Ring-Geraeten...");
            }

            case BleEvent.DeviceFound df -> {
                foundDevices.add(df.device());
                debugTab.logInfo("Geraet: " + df.device().name() + " @ " + df.device().address() + " RSSI=" + df.device().rssi());
                statusBar.setMessage("Geraet gefunden: " + df.device().name());
            }

            case BleEvent.ScanComplete sc -> {
                debugTab.logInfo("Scan fertig, " + sc.deviceCount() + " Geraete gefunden");
                if (foundDevices.isEmpty()) {
                    setState(ConnectionState.DISCONNECTED);
                    statusBar.setMessage("Keine O2Ring-Geraete gefunden.");
                    showInfoDialog("Scan abgeschlossen",
                        "Keine O2Ring-Geraete gefunden.\n\n" +
                        "Stellen Sie sicher, dass:\n" +
                        "- Der O2Ring eingeschaltet ist\n" +
                        "- Bluetooth am PC aktiviert ist\n" +
                        "- Der Ring in Reichweite ist");
                } else if (foundDevices.size() == 1) {
                    connectToDevice(foundDevices.get(0));
                } else {
                    Optional<DeviceInfo> selected = DeviceSelectionDialog.showAndSelect(foundDevices);
                    if (selected.isPresent()) {
                        connectToDevice(selected.get());
                    } else {
                        setState(ConnectionState.DISCONNECTED);
                        statusBar.setMessage("Verbindung abgebrochen.");
                    }
                }
            }

            case BleEvent.Connecting connecting -> {
                debugTab.logInfo("Verbinde mit " + connecting.address());
                setState(ConnectionState.CONNECTING);
                statusBar.setMessage("Verbinde mit " + connecting.address() + "...");
            }

            case BleEvent.Connected connected -> {
                debugTab.logInfo("Verbunden mit " + connected.name() + " @ " + connected.address());
                setState(ConnectionState.CONNECTED);
                connectionToolbar.setDeviceName(connected.name());
                statusBar.setMessage("Verbunden mit " + connected.name());
            }

            case BleEvent.Data data -> {
                var r = data.reading();
                debugTab.logData(r.spo2(), r.heartRate(), r.motion(), r.fingerOff(), r.isValid());
                liveTab.addReading(r);
            }

            case BleEvent.StoredSession storedSession -> {
                debugTab.logInfo("Session " + storedSession.session().sessionIndex() + " geladen, " + storedSession.session().readings().size() + " Messwerte");
                historyTab.setSessionData(storedSession.session());
                statusBar.setMessage("Session " + (storedSession.session().sessionIndex() + 1) + " geladen.");
            }

            case BleEvent.Disconnected disconnected -> {
                debugTab.logInfo("Getrennt: " + disconnected.reason());
                setState(ConnectionState.DISCONNECTED);
                statusBar.setMessage("Verbindung getrennt: " + disconnected.reason());
            }

            case BleEvent.Error error -> {
                debugTab.logError(error.code() + ": " + error.message());
                statusBar.setError(error.message());
                if (currentState == ConnectionState.SCANNING || currentState == ConnectionState.CONNECTING) {
                    setState(ConnectionState.ERROR);
                }
            }
        }
    }

    private void connectToDevice(DeviceInfo device) {
        setState(ConnectionState.CONNECTING);
        statusBar.setMessage("Verbinde mit " + device.name() + "...");
        bleBridge.sendConnect(device.address());
    }

    private void setState(ConnectionState state) {
        this.currentState = state;
        connectionToolbar.setConnectionState(state);
    }

    public void show() {
        BorderPane root = new BorderPane();
        root.setTop(connectionToolbar);
        root.setCenter(buildTabs());
        root.setBottom(statusBar);

        Scene scene = new Scene(root, 1024, 768);
        scene.getStylesheets().add(
            getClass().getResource("/com/o2ring/style.css").toExternalForm()
        );

        stage.setScene(scene);
        stage.setTitle("O2Ring Monitor");
        stage.setMinWidth(800);
        stage.setMinHeight(600);
        stage.setOnCloseRequest(e -> shutdown());
        stage.show();
    }

    private TabPane buildTabs() {
        TabPane tabPane = new TabPane();
        tabPane.getTabs().addAll(liveTab, historyTab, debugTab);
        return tabPane;
    }

    public void shutdown() {
        bleBridge.close();
    }

    private void showErrorDialog(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void showInfoDialog(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
