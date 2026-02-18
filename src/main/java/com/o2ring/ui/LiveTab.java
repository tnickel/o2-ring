package com.o2ring.ui;

import com.o2ring.chart.RealtimeLineChart;
import com.o2ring.model.OximetryReading;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class LiveTab extends Tab {

    private final Label spo2Value;
    private final Label heartRateValue;
    private final Label motionValue;
    private final Label fingerStatusLabel;
    private final RealtimeLineChart spo2Chart;
    private final RealtimeLineChart heartRateChart;

    public LiveTab() {
        setText("Live");
        setClosable(false);

        spo2Value = new Label("--");
        spo2Value.getStyleClass().add("big-number");

        heartRateValue = new Label("--");
        heartRateValue.getStyleClass().add("big-number");

        motionValue = new Label("Bewegung: --");
        motionValue.getStyleClass().add("info-label");

        fingerStatusLabel = new Label("Finger: --");
        fingerStatusLabel.getStyleClass().add("info-label");

        spo2Chart = new RealtimeLineChart("SpO2 (%)", "SpO2 %", 70, 100);
        heartRateChart = new RealtimeLineChart("Herzfrequenz (bpm)", "bpm", 30, 200);

        setContent(buildLayout());
    }

    private VBox buildLayout() {
        HBox bigNumbers = buildBigNumbers();
        VBox charts = buildCharts();

        VBox layout = new VBox(10);
        layout.setPadding(new Insets(10));
        layout.getChildren().addAll(bigNumbers, charts);
        return layout;
    }

    private HBox buildBigNumbers() {
        VBox spo2Card = createCard(spo2Value, "SpO2", "#89b4fa");
        VBox hrCard = createCard(heartRateValue, "Herzfrequenz", "#f38ba8");

        VBox infoCard = new VBox(8);
        infoCard.setAlignment(Pos.CENTER);
        infoCard.setPadding(new Insets(15));
        infoCard.getStyleClass().add("info-card");
        infoCard.getChildren().addAll(motionValue, fingerStatusLabel);

        HBox box = new HBox(15);
        box.setAlignment(Pos.CENTER);
        HBox.setHgrow(spo2Card, Priority.ALWAYS);
        HBox.setHgrow(hrCard, Priority.ALWAYS);
        HBox.setHgrow(infoCard, Priority.ALWAYS);
        spo2Card.setMaxWidth(Double.MAX_VALUE);
        hrCard.setMaxWidth(Double.MAX_VALUE);
        infoCard.setMaxWidth(Double.MAX_VALUE);
        box.getChildren().addAll(spo2Card, hrCard, infoCard);
        return box;
    }

    private VBox createCard(Label valueLabel, String title, String color) {
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("card-title");

        Label unitLabel = new Label(title.equals("SpO2") ? "%" : "bpm");
        unitLabel.getStyleClass().add("card-unit");

        HBox valueRow = new HBox(4);
        valueRow.setAlignment(Pos.BASELINE_CENTER);
        valueRow.getChildren().addAll(valueLabel, unitLabel);

        VBox card = new VBox(4);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(15));
        card.getStyleClass().add("data-card");
        card.setStyle("-fx-border-color: " + color + "; -fx-border-width: 0 0 3 0;");
        card.getChildren().addAll(titleLabel, valueRow);
        return card;
    }

    private VBox buildCharts() {
        VBox box = new VBox(10);
        VBox.setVgrow(spo2Chart, Priority.ALWAYS);
        VBox.setVgrow(heartRateChart, Priority.ALWAYS);
        box.getChildren().addAll(spo2Chart, heartRateChart);
        return box;
    }

    public void addReading(OximetryReading reading) {
        // Always update big numbers - show whatever the device sends
        // so the user can see data flowing even if values are unexpected
        if (reading.spo2() > 0 && reading.spo2() <= 100) {
            spo2Value.setText(String.valueOf(reading.spo2()));
            applySpo2Style(reading.spo2());
        } else if (reading.spo2() > 0) {
            // Out-of-range: show with question mark in grey
            spo2Value.setText(reading.spo2() + "?");
            spo2Value.setStyle("-fx-text-fill: #6c7086;");
        }

        if (reading.heartRate() > 0 && reading.heartRate() <= 250) {
            heartRateValue.setText(String.valueOf(reading.heartRate()));
            applyHrStyle(reading.heartRate());
        } else if (reading.heartRate() > 0) {
            heartRateValue.setText(reading.heartRate() + "?");
            heartRateValue.setStyle("-fx-text-fill: #6c7086;");
        }

        // Charts only for plausible data
        if (reading.isValid()) {
            spo2Chart.addDataPoint(reading.timestamp(), reading.spo2());
            heartRateChart.addDataPoint(reading.timestamp(), reading.heartRate());
        }

        motionValue.setText("Bewegung: " + reading.motion());
        fingerStatusLabel.setText("Finger: " + (reading.fingerOff() ? "Nicht erkannt" : "OK"));
        fingerStatusLabel.setStyle(reading.fingerOff()
            ? "-fx-text-fill: #f38ba8;"
            : "-fx-text-fill: #a6e3a1;");
    }

    private void applySpo2Style(int spo2) {
        if (spo2 >= 95) {
            spo2Value.setStyle("-fx-text-fill: #a6e3a1;");
        } else if (spo2 >= 90) {
            spo2Value.setStyle("-fx-text-fill: #f9e2af;");
        } else {
            spo2Value.setStyle("-fx-text-fill: #f38ba8;");
        }
    }

    private void applyHrStyle(int hr) {
        if (hr >= 60 && hr <= 100) {
            heartRateValue.setStyle("-fx-text-fill: #a6e3a1;");
        } else if (hr >= 50 && hr <= 120) {
            heartRateValue.setStyle("-fx-text-fill: #f9e2af;");
        } else {
            heartRateValue.setStyle("-fx-text-fill: #f38ba8;");
        }
    }

    public void reset() {
        spo2Value.setText("--");
        spo2Value.setStyle("");
        heartRateValue.setText("--");
        heartRateValue.setStyle("");
        motionValue.setText("Bewegung: --");
        fingerStatusLabel.setText("Finger: --");
        fingerStatusLabel.setStyle("");
        spo2Chart.clear();
        heartRateChart.clear();
    }
}
