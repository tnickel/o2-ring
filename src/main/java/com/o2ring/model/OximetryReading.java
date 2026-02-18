package com.o2ring.model;

public record OximetryReading(
    long timestamp,
    int spo2,
    int heartRate,
    int motion,
    boolean fingerOff
) {
    public boolean isValid() {
        return !fingerOff && spo2 >= 70 && spo2 <= 100 && heartRate >= 30 && heartRate <= 250;
    }
}
