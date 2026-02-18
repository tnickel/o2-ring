package com.o2ring.ble;

import com.google.gson.JsonObject;

public sealed interface BleCommand {

    String toJson();

    record Scan(int timeoutSeconds) implements BleCommand {
        @Override
        public String toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("cmd", "scan");
            obj.addProperty("timeout", timeoutSeconds);
            return obj.toString();
        }
    }

    record Connect(String address) implements BleCommand {
        @Override
        public String toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("cmd", "connect");
            obj.addProperty("address", address);
            return obj.toString();
        }
    }

    record Disconnect() implements BleCommand {
        @Override
        public String toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("cmd", "disconnect");
            return obj.toString();
        }
    }

    record ReadStored(int sessionIndex) implements BleCommand {
        @Override
        public String toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("cmd", "read_stored");
            obj.addProperty("session_index", sessionIndex);
            return obj.toString();
        }
    }

    record Quit() implements BleCommand {
        @Override
        public String toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("cmd", "quit");
            return obj.toString();
        }
    }
}
