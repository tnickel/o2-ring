package com.o2ring.model;

import java.util.List;

public record SessionData(
    int sessionIndex,
    long startTimestamp,
    int durationSeconds,
    List<OximetryReading> readings
) {
}
