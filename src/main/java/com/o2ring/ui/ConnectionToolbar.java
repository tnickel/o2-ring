package com.o2ring.ui;

import com.o2ring.model.ConnectionState;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.shape.Circle;

public class ConnectionToolbar extends HBox {

    private final Button connectButton;
    private final Button disconnectButton;
    private final Label deviceNameLabel;
    private final Label stateLabel;
    private final Circle statusIndicator;
    private final ProgressIndicator scanIndicator;

    private Runnable onConnectAction;
    private Runnable onDisconnectAction;

    public ConnectionToolbar() {
        setAlignment(Pos.CENTER_LEFT);
        setPadding(new Insets(8, 16, 8, 16));
        setSpacing(12);
        getStyleClass().add("connection-toolbar");

        connectButton = new Button("Verbinden");
        connectButton.getStyleClass().add("connect-button");
        connectButton.setOnAction(e -> {
            if (onConnectAction != null) onConnectAction.run();
        });

        disconnectButton = new Button("Trennen");
        disconnectButton.getStyleClass().add("disconnect-button");
        disconnectButton.setDisable(true);
        disconnectButton.setOnAction(e -> {
            if (onDisconnectAction != null) onDisconnectAction.run();
        });

        scanIndicator = new ProgressIndicator();
        scanIndicator.setPrefSize(20, 20);
        scanIndicator.setMaxSize(20, 20);
        scanIndicator.setVisible(false);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        statusIndicator = new Circle(6);
        statusIndicator.setStyle("-fx-fill: #6c7086;");

        deviceNameLabel = new Label("");
        deviceNameLabel.getStyleClass().add("device-name");

        stateLabel = new Label("Nicht verbunden");
        stateLabel.getStyleClass().add("state-label");

        getChildren().addAll(
            connectButton, disconnectButton, scanIndicator,
            spacer,
            deviceNameLabel, statusIndicator, stateLabel
        );

        setConnectionState(ConnectionState.DISCONNECTED);
    }

    public void setConnectionState(ConnectionState state) {
        switch (state) {
            case DISCONNECTED -> {
                connectButton.setDisable(false);
                disconnectButton.setDisable(true);
                scanIndicator.setVisible(false);
                statusIndicator.setStyle("-fx-fill: #6c7086;");
                stateLabel.setText("Nicht verbunden");
                deviceNameLabel.setText("");
            }
            case SCANNING -> {
                connectButton.setDisable(true);
                disconnectButton.setDisable(true);
                scanIndicator.setVisible(true);
                statusIndicator.setStyle("-fx-fill: #f9e2af;");
                stateLabel.setText("Suche...");
            }
            case CONNECTING -> {
                connectButton.setDisable(true);
                disconnectButton.setDisable(true);
                scanIndicator.setVisible(true);
                statusIndicator.setStyle("-fx-fill: #f9e2af;");
                stateLabel.setText("Verbinde...");
            }
            case CONNECTED -> {
                connectButton.setDisable(true);
                disconnectButton.setDisable(false);
                scanIndicator.setVisible(false);
                statusIndicator.setStyle("-fx-fill: #a6e3a1;");
                stateLabel.setText("Verbunden");
            }
            case ERROR -> {
                connectButton.setDisable(false);
                disconnectButton.setDisable(true);
                scanIndicator.setVisible(false);
                statusIndicator.setStyle("-fx-fill: #f38ba8;");
                stateLabel.setText("Fehler");
            }
        }
    }

    public void setDeviceName(String name) {
        deviceNameLabel.setText(name);
    }

    public void setOnConnectAction(Runnable action) {
        this.onConnectAction = action;
    }

    public void setOnDisconnectAction(Runnable action) {
        this.onDisconnectAction = action;
    }
}
