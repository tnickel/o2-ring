package com.o2ring.ui;

import com.o2ring.chart.SessionLineChart;
import com.o2ring.model.OximetryReading;
import com.o2ring.model.SessionData;
import com.o2ring.util.TimeFormatter;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.function.IntConsumer;

public class HistoryTab extends Tab {

    private final ComboBox<String> sessionSelector;
    private final Button loadButton;
    private final ProgressBar loadProgress;
    private final Label sessionInfoLabel;
    private final SessionLineChart spo2Chart;
    private final SessionLineChart heartRateChart;

    private IntConsumer onLoadAction;

    public HistoryTab() {
        setText("Verlauf");
        setClosable(false);

        sessionSelector = new ComboBox<>();
        sessionSelector.getItems().addAll("Session 1", "Session 2", "Session 3", "Session 4");
        sessionSelector.getSelectionModel().selectFirst();

        loadButton = new Button("Laden");
        loadButton.setOnAction(e -> {
            if (onLoadAction != null) {
                onLoadAction.accept(sessionSelector.getSelectionModel().getSelectedIndex());
            }
        });

        loadProgress = new ProgressBar();
        loadProgress.setPrefWidth(200);
        loadProgress.setVisible(false);

        sessionInfoLabel = new Label("");
        sessionInfoLabel.getStyleClass().add("session-info");

        spo2Chart = new SessionLineChart("SpO2 (%)", "SpO2 %", 70, 100);
        heartRateChart = new SessionLineChart("Herzfrequenz (bpm)", "bpm", 30, 200);

        setContent(buildLayout());
    }

    private VBox buildLayout() {
        HBox controls = new HBox(10);
        controls.setAlignment(Pos.CENTER_LEFT);
        controls.setPadding(new Insets(10));
        controls.getChildren().addAll(
            new Label("Session:"), sessionSelector, loadButton, loadProgress
        );

        HBox infoBox = new HBox();
        infoBox.setPadding(new Insets(0, 10, 5, 10));
        infoBox.getChildren().add(sessionInfoLabel);

        VBox layout = new VBox(5);
        layout.setPadding(new Insets(5));
        VBox.setVgrow(spo2Chart, Priority.ALWAYS);
        VBox.setVgrow(heartRateChart, Priority.ALWAYS);
        layout.getChildren().addAll(controls, infoBox, spo2Chart, heartRateChart);
        return layout;
    }

    public void setSessionData(SessionData session) {
        loadProgress.setVisible(false);
        loadButton.setDisable(false);

        if (session.readings().isEmpty()) {
            sessionInfoLabel.setText("Keine Daten in dieser Session.");
            spo2Chart.clear();
            heartRateChart.clear();
            return;
        }

        sessionInfoLabel.setText(String.format("Aufnahme: %s | Dauer: %s | %d Messwerte",
            TimeFormatter.formatDateTime(session.startTimestamp()),
            TimeFormatter.formatDuration(session.durationSeconds()),
            session.readings().size()));

        spo2Chart.loadSession(session, OximetryReading::spo2);
        heartRateChart.loadSession(session, OximetryReading::heartRate);
    }

    public void setLoading(boolean loading) {
        loadProgress.setVisible(loading);
        loadProgress.setProgress(-1);
        loadButton.setDisable(loading);
    }

    public void setOnLoadAction(IntConsumer action) {
        this.onLoadAction = action;
    }
}
