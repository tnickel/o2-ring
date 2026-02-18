package com.o2ring.model;

public record DeviceInfo(
    String name,
    String address,
    int rssi
) {
    @Override
    public String toString() {
        return name + " (" + address + ") [" + rssi + " dBm]";
    }
}
