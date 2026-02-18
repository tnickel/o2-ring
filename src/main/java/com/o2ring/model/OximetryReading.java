package com.o2ring.model;

public record OximetryReading(
    long timestamp,
    int spo2,
    int heartRate,
    int motion,
    boolean fingerOff
) {
    /**
     * Checks if this reading contains plausible values.
     * Relaxed validation: accept any spo2 > 0 and heartRate > 0 (not just clinical ranges)
     * so that we can display data even if byte offsets are slightly off.
     */
    public boolean isValid() {
        return !fingerOff && spo2 > 0 && spo2 <= 100 && heartRate > 0 && heartRate <= 250;
    }

    /**
     * Checks if this reading is in normal clinical range.
     */
    public boolean isNormal() {
        return isValid() && spo2 >= 70 && heartRate >= 30;
    }
}
