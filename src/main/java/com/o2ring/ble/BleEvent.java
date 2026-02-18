package com.o2ring.ble;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.o2ring.model.DeviceInfo;
import com.o2ring.model.OximetryReading;
import com.o2ring.model.SessionData;

import java.util.ArrayList;
import java.util.List;

public sealed interface BleEvent {

    record Ready() implements BleEvent {}

    record ScanStarted() implements BleEvent {}

    record DeviceFound(DeviceInfo device) implements BleEvent {}

    record ScanComplete(int deviceCount) implements BleEvent {}

    record Connecting(String address) implements BleEvent {}

    record Connected(String address, String name) implements BleEvent {}

    record Data(OximetryReading reading) implements BleEvent {}

    record StoredSession(SessionData session) implements BleEvent {}

    record Disconnected(String reason) implements BleEvent {}

    record Error(String message, String code) implements BleEvent {}

    // Debug events (not from JSON, generated internally by BleBridge)
    record PythonLog(String message) implements BleEvent {}
    record CommandSent(String json) implements BleEvent {}
    record RawReceived(String json) implements BleEvent {}

    static BleEvent fromJson(String jsonLine) {
        try {
            JsonObject obj = JsonParser.parseString(jsonLine).getAsJsonObject();
            String event = obj.get("event").getAsString();

            return switch (event) {
                case "ready" -> new Ready();
                case "scan_started" -> new ScanStarted();
                case "device_found" -> new DeviceFound(new DeviceInfo(
                    getStringOrDefault(obj, "name", "Unknown"),
                    getStringOrDefault(obj, "address", ""),
                    obj.has("rssi") ? obj.get("rssi").getAsInt() : 0
                ));
                case "scan_complete" -> new ScanComplete(
                    obj.has("device_count") ? obj.get("device_count").getAsInt() : 0
                );
                case "connecting" -> new Connecting(
                    getStringOrDefault(obj, "address", "")
                );
                case "connected" -> new Connected(
                    getStringOrDefault(obj, "address", ""),
                    getStringOrDefault(obj, "name", "O2Ring")
                );
                case "data" -> new Data(new OximetryReading(
                    obj.has("timestamp") ? obj.get("timestamp").getAsLong() : System.currentTimeMillis(),
                    obj.has("spo2") ? obj.get("spo2").getAsInt() : 0,
                    obj.has("heart_rate") ? obj.get("heart_rate").getAsInt() : 0,
                    obj.has("motion") ? obj.get("motion").getAsInt() : 0,
                    obj.has("finger_off") && obj.get("finger_off").getAsBoolean()
                ));
                case "stored_session" -> new StoredSession(parseSessionData(obj));
                case "disconnected" -> new Disconnected(
                    getStringOrDefault(obj, "reason", "unknown")
                );
                case "error" -> new Error(
                    getStringOrDefault(obj, "message", "Unknown error"),
                    getStringOrDefault(obj, "code", "UNKNOWN")
                );
                default -> new Error("Unknown event: " + event, "UNKNOWN_EVENT");
            };
        } catch (Exception e) {
            return new Error("Failed to parse: " + e.getMessage(), "PARSE_ERROR");
        }
    }

    private static String getStringOrDefault(JsonObject obj, String key, String defaultValue) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString() : defaultValue;
    }

    private static SessionData parseSessionData(JsonObject obj) {
        int sessionIndex = obj.has("session_index") ? obj.get("session_index").getAsInt() : 0;
        long startTimestamp = obj.has("start_timestamp") ? obj.get("start_timestamp").getAsLong() : 0;
        int durationSeconds = obj.has("duration_seconds") ? obj.get("duration_seconds").getAsInt() : 0;

        List<OximetryReading> readings = new ArrayList<>();
        if (obj.has("readings") && obj.get("readings").isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray("readings");
            for (JsonElement el : arr) {
                JsonObject r = el.getAsJsonObject();
                readings.add(new OximetryReading(
                    r.has("timestamp") ? r.get("timestamp").getAsLong() : 0,
                    r.has("spo2") ? r.get("spo2").getAsInt() : 0,
                    r.has("heart_rate") ? r.get("heart_rate").getAsInt() : 0,
                    r.has("motion") ? r.get("motion").getAsInt() : 0,
                    r.has("finger_off") && r.get("finger_off").getAsBoolean()
                ));
            }
        }
        return new SessionData(sessionIndex, startTimestamp, durationSeconds, readings);
    }
}
