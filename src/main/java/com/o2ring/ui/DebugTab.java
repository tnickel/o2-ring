package com.o2ring.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class DebugTab extends Tab {

    private static final int MAX_LINES = 1000;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    private final TextArea logArea;
    private final Label counterLabel;
    private final ToggleButton pauseButton;
    private boolean paused = false;
    private int lineCount = 0;
    private int dataCount = 0;
    private int validCount = 0;

    public DebugTab() {
        setText("Debug");
        setClosable(false);

        logArea = new TextArea();
        logArea.setEditable(false);
        logArea.setWrapText(false);
        logArea.getStyleClass().add("debug-log");

        Button clearButton = new Button("Loeschen");
        clearButton.setOnAction(e -> {
            logArea.clear();
            lineCount = 0;
            dataCount = 0;
            validCount = 0;
            updateCounter();
        });

        pauseButton = new ToggleButton("Pause");
        pauseButton.setOnAction(e -> paused = pauseButton.isSelected());

        counterLabel = new Label("Pakete: 0 | Gueltig: 0");
        counterLabel.getStyleClass().add("info-label");
        counterLabel.setStyle("-fx-font-family: 'Consolas', monospace; -fx-font-size: 12px;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox controls = new HBox(8);
        controls.setAlignment(Pos.CENTER_LEFT);
        controls.setPadding(new Insets(5, 10, 5, 10));
        controls.getChildren().addAll(clearButton, pauseButton, spacer, counterLabel);

        VBox layout = new VBox(0);
        VBox.setVgrow(logArea, Priority.ALWAYS);
        layout.getChildren().addAll(controls, logArea);

        setContent(layout);
    }

    public void log(String category, String message) {
        if (paused) return;

        String timestamp = LocalTime.now().format(TIME_FMT);
        String line = timestamp + " [" + category + "] " + message + "\n";

        logArea.appendText(line);
        lineCount++;

        // Trim old lines if over limit
        if (lineCount > MAX_LINES) {
            String text = logArea.getText();
            int firstNewline = text.indexOf('\n');
            if (firstNewline >= 0) {
                logArea.deleteText(0, firstNewline + 1);
                lineCount--;
            }
        }
    }

    public void logCommand(String json) {
        log("CMD", json);
    }

    public void logEvent(String json) {
        log("EVT", json);
    }

    public void logPython(String message) {
        log("PY", message);
    }

    public void logData(int spo2, int heartRate, int motion, boolean fingerOff, boolean valid) {
        dataCount++;
        if (valid) validCount++;
        updateCounter();

        String msg = String.format("spo2=%d hr=%d motion=%d fingerOff=%s valid=%s",
            spo2, heartRate, motion, fingerOff, valid);
        if (!valid) {
            msg += " << FILTERED";
        }
        log("DATA", msg);
    }

    public void logError(String message) {
        log("ERR", message);
    }

    public void logInfo(String message) {
        log("INFO", message);
    }

    private void updateCounter() {
        counterLabel.setText(String.format("Pakete: %d | Gueltig: %d", dataCount, validCount));
    }
}
