package com.o2ring.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class StatusBar extends HBox {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Label timestampLabel;
    private final Label messageLabel;

    public StatusBar() {
        setAlignment(Pos.CENTER_LEFT);
        setPadding(new Insets(4, 12, 4, 12));
        setSpacing(10);
        getStyleClass().add("status-bar");

        timestampLabel = new Label();
        timestampLabel.getStyleClass().add("status-timestamp");

        messageLabel = new Label("Bereit");
        messageLabel.getStyleClass().add("status-message");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        getChildren().addAll(timestampLabel, messageLabel, spacer);
        setMessage("Bereit");
    }

    public void setMessage(String message) {
        timestampLabel.setText(LocalTime.now().format(TIME_FMT));
        messageLabel.setText(message);
        messageLabel.setStyle("-fx-text-fill: #cdd6f4;");
    }

    public void setError(String error) {
        timestampLabel.setText(LocalTime.now().format(TIME_FMT));
        messageLabel.setText(error);
        messageLabel.setStyle("-fx-text-fill: #f38ba8;");
    }
}
