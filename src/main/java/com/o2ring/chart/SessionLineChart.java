package com.o2ring.chart;

import com.o2ring.model.OximetryReading;
import com.o2ring.model.SessionData;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;

import java.util.List;
import java.util.function.ToDoubleFunction;

public class SessionLineChart extends LineChart<Number, Number> {

    private static final int MAX_DISPLAY_POINTS = 500;

    private final XYChart.Series<Number, Number> dataSeries;

    public SessionLineChart(String title, String yAxisLabel, double yLower, double yUpper) {
        super(createXAxis(), createYAxis(yAxisLabel, yLower, yUpper));
        this.dataSeries = new XYChart.Series<>();
        this.dataSeries.setName(title);
        getData().add(dataSeries);

        setTitle(title);
        setCreateSymbols(false);
        setAnimated(false);
        setLegendVisible(false);
        setPrefHeight(250);
    }

    private static NumberAxis createXAxis() {
        NumberAxis axis = new NumberAxis();
        axis.setLabel("Zeit (min)");
        axis.setAutoRanging(true);
        axis.setMinorTickVisible(false);
        return axis;
    }

    private static NumberAxis createYAxis(String label, double lower, double upper) {
        NumberAxis axis = new NumberAxis(lower, upper, (upper - lower) / 5);
        axis.setLabel(label);
        axis.setAutoRanging(false);
        return axis;
    }

    public void loadSession(SessionData session, ToDoubleFunction<OximetryReading> valueExtractor) {
        dataSeries.getData().clear();
        List<OximetryReading> readings = session.readings();
        if (readings.isEmpty()) return;

        long baseTime = readings.get(0).timestamp();
        int step = Math.max(1, readings.size() / MAX_DISPLAY_POINTS);

        for (int i = 0; i < readings.size(); i += step) {
            OximetryReading r = readings.get(i);
            if (r.isValid()) {
                double minutesElapsed = (r.timestamp() - baseTime) / 60000.0;
                double value = valueExtractor.applyAsDouble(r);
                dataSeries.getData().add(new XYChart.Data<>(minutesElapsed, value));
            }
        }
    }

    public void clear() {
        dataSeries.getData().clear();
    }
}
