package com.o2ring.ble;

@FunctionalInterface
public interface BleEventListener {
    void onBleEvent(BleEvent event);
}
