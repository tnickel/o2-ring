package com.o2ring.chart;

import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;

public class RealtimeLineChart extends LineChart<Number, Number> {

    private static final int MAX_DATA_POINTS = 75;

    private final XYChart.Series<Number, Number> dataSeries;
    private final NumberAxis xAxis;
    private long startTime = -1;

    public RealtimeLineChart(String title, String yAxisLabel, double yLower, double yUpper) {
        super(createXAxis(), createYAxis(yAxisLabel, yLower, yUpper));
        this.xAxis = (NumberAxis) getXAxis();
        this.dataSeries = new XYChart.Series<>();
        this.dataSeries.setName(title);
        getData().add(dataSeries);

        setTitle(title);
        setCreateSymbols(false);
        setAnimated(false);
        setLegendVisible(false);
        setPrefHeight(200);
    }

    private static NumberAxis createXAxis() {
        NumberAxis axis = new NumberAxis();
        axis.setLabel("Zeit (s)");
        axis.setAutoRanging(false);
        axis.setLowerBound(0);
        axis.setUpperBound(300);
        axis.setTickUnit(60);
        axis.setMinorTickVisible(false);
        return axis;
    }

    private static NumberAxis createYAxis(String label, double lower, double upper) {
        NumberAxis axis = new NumberAxis(lower, upper, (upper - lower) / 5);
        axis.setLabel(label);
        axis.setAutoRanging(false);
        return axis;
    }

    public void addDataPoint(long timestampMs, double value) {
        if (startTime < 0) {
            startTime = timestampMs;
        }
        double elapsedSeconds = (timestampMs - startTime) / 1000.0;
        dataSeries.getData().add(new XYChart.Data<>(elapsedSeconds, value));

        if (dataSeries.getData().size() > MAX_DATA_POINTS) {
            dataSeries.getData().remove(0);
        }

        if (elapsedSeconds > 300) {
            xAxis.setLowerBound(elapsedSeconds - 300);
            xAxis.setUpperBound(elapsedSeconds);
        }
    }

    public void clear() {
        dataSeries.getData().clear();
        startTime = -1;
        xAxis.setLowerBound(0);
        xAxis.setUpperBound(300);
    }
}
