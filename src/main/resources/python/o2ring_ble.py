#!/usr/bin/env python3
"""
O2Ring BLE Bridge Script
Communicates with the Java application via JSON lines on stdin/stdout.
Uses BLEAK for Bluetooth Low Energy communication on Windows.

Protocol based on: https://github.com/ecostech/viatom-ble
Byte offsets verified from Viatom protocol reverse engineering.
"""

import asyncio
import json
import sys
import time
import threading
from typing import Optional

try:
    from bleak import BleakClient, BleakScanner
except ImportError:
    print(json.dumps({
        "event": "error",
        "message": "BLEAK nicht installiert. Bitte ausfuehren: pip install bleak",
        "code": "MISSING_BLEAK"
    }), flush=True)
    sys.exit(1)

# O2Ring BLE UUIDs
SERVICE_UUID    = "14839ac4-7d7e-415c-9a42-167340cf2339"
WRITE_CHAR_UUID = "8b00ace7-eb0b-49b0-bbe9-9aee0a26e1a3"
NOTIFY_CHAR_UUID = "0734594a-a8e7-4b1a-a6b1-cd5243059a57"

# Viatom protocol: command to request real-time data streaming
# This must be sent AFTER subscribing to notifications
REALTIME_DATA_CMD = bytearray([0xAA, 0x17, 0xE8, 0x00, 0x00, 0x00, 0x00, 0x1B])

# Viatom packet data offsets (20-byte notification packets)
# Based on ecostech/viatom-ble reverse engineering
BYTE_SPO2     = 7   # SpO2 percentage (70-100)
BYTE_HR       = 8   # Heart rate in bpm (30-250)
BYTE_BATTERY  = 14  # Battery percentage
BYTE_MOTION   = 16  # Motion/movement index
BYTE_PI       = 17  # Perfusion Index
BYTE_WEARING  = 18  # Wear status (0 = not worn)


class O2RingBridge:
    """Main bridge class handling BLE operations and stdio communication."""

    def __init__(self):
        self.client: Optional[BleakClient] = None
        self.running: bool = True
        self.connected_address: Optional[str] = None
        self.connected_name: Optional[str] = None
        self.packet_count: int = 0

    def send_event(self, event: dict):
        """Send a JSON event to stdout (to Java)."""
        try:
            line = json.dumps(event, ensure_ascii=False)
            print(line, flush=True)
        except Exception as e:
            sys.stderr.write(f"Error sending event: {e}\n")
            sys.stderr.flush()

    async def scan(self, timeout: int = 10):
        """Scan for O2Ring devices."""
        self.send_event({"event": "scan_started"})
        devices_found = []

        try:
            devices = await BleakScanner.discover(timeout=timeout)
            for device in devices:
                name = device.name or ""
                if "O2Ring" in name or "Viatom" in name or "O2" in name:
                    info = {
                        "event": "device_found",
                        "name": name,
                        "address": device.address,
                        "rssi": device.rssi if hasattr(device, 'rssi') else -100
                    }
                    self.send_event(info)
                    devices_found.append(info)

            self.send_event({"event": "scan_complete", "device_count": len(devices_found)})

        except Exception as e:
            self.send_event({
                "event": "error",
                "message": f"Scan fehlgeschlagen: {e}",
                "code": "SCAN_FAILED"
            })
            self.send_event({"event": "scan_complete", "device_count": 0})

    async def connect(self, address: str):
        """Connect to a specific O2Ring device."""
        self.send_event({"event": "connecting", "address": address})

        try:
            self.client = BleakClient(address, disconnected_callback=self._on_disconnect)
            await self.client.connect()
            self.connected_address = address
            self.packet_count = 0

            # Try to get device name from services
            name = "O2Ring"
            for service in self.client.services:
                if service.uuid.lower() == SERVICE_UUID.lower():
                    name = "O2Ring"
                    break
            self.connected_name = name

            # List all services and characteristics for debugging
            sys.stderr.write(f"Connected to {address}. Discovering services...\n")
            for service in self.client.services:
                sys.stderr.write(f"  Service: {service.uuid}\n")
                for char in service.characteristics:
                    props = ', '.join(char.properties)
                    sys.stderr.write(f"    Char: {char.uuid} [{props}]\n")
            sys.stderr.flush()

            # Step 1: Subscribe to notifications on the notify characteristic
            sys.stderr.write(f"Step 1: Subscribing to notify characteristic: {NOTIFY_CHAR_UUID}\n")
            sys.stderr.flush()
            await self.client.start_notify(NOTIFY_CHAR_UUID, self._handle_notification)
            sys.stderr.write(f"Notification subscription active.\n")
            sys.stderr.flush()

            # Step 2: Send the real-time data request command
            # This is the KEY step that was missing! The O2Ring does NOT
            # send data automatically - you must request it.
            sys.stderr.write(f"Step 2: Sending real-time data request command: {REALTIME_DATA_CMD.hex()}\n")
            sys.stderr.flush()
            await self.client.write_gatt_char(WRITE_CHAR_UUID, REALTIME_DATA_CMD, response=False)
            sys.stderr.write(f"Real-time data command sent. Data should start flowing...\n")
            sys.stderr.flush()

            self.send_event({
                "event": "connected",
                "address": address,
                "name": name
            })

        except Exception as e:
            self.send_event({
                "event": "error",
                "message": f"Verbindung fehlgeschlagen: {e}",
                "code": "CONNECTION_FAILED"
            })

    async def disconnect(self):
        """Disconnect from the current device."""
        if self.client and self.client.is_connected:
            try:
                await self.client.disconnect()
            except Exception as e:
                sys.stderr.write(f"Disconnect error: {e}\n")
                sys.stderr.flush()
        self.client = None
        self.connected_address = None
        self.connected_name = None
        self.send_event({"event": "disconnected", "reason": "user_request"})

    def _on_disconnect(self, client):
        """Called when the device disconnects unexpectedly."""
        self.connected_address = None
        self.connected_name = None
        self.send_event({"event": "disconnected", "reason": "device_disconnected"})

    def _handle_notification(self, sender, data: bytearray):
        """Parse O2Ring BLE notification data packet.

        Viatom protocol (20-byte packets):
          Byte  7: SpO2 (%)
          Byte  8: Heart Rate (bpm)
          Byte 14: Battery (%)
          Byte 16: Motion index
          Byte 17: Perfusion Index
          Byte 18: Wearing status (0 = not worn)
        """
        self.packet_count += 1
        hex_str = ' '.join(f'{b:02x}' for b in data)

        # Compact logging: show hex dump and key bytes
        sys.stderr.write(f"PKT#{self.packet_count} [{len(data)}B] {hex_str}\n")

        # Log key byte positions for first few packets or every 10th
        if self.packet_count <= 5 or self.packet_count % 10 == 0:
            for i, b in enumerate(data):
                marker = ""
                if i == BYTE_SPO2:    marker = " <-- SpO2"
                elif i == BYTE_HR:    marker = " <-- HR"
                elif i == BYTE_BATTERY: marker = " <-- Battery"
                elif i == BYTE_MOTION:  marker = " <-- Motion"
                elif i == BYTE_PI:      marker = " <-- PI"
                elif i == BYTE_WEARING: marker = " <-- Wearing"
                sys.stderr.write(f"  [{i:2d}] = {b:3d} (0x{b:02x}){marker}\n")
        sys.stderr.flush()

        if len(data) < 9:
            sys.stderr.write(f"SHORT PACKET ({len(data)} bytes, need >= 9)\n")
            sys.stderr.flush()
            self.send_event({
                "event": "data",
                "spo2": 0,
                "heart_rate": 0,
                "motion": 0,
                "finger_off": True,
                "timestamp": int(time.time() * 1000),
                "raw_hex": hex_str,
                "packet_num": self.packet_count
            })
            return

        # Extract values from correct byte positions
        spo2 = data[BYTE_SPO2]
        heart_rate = data[BYTE_HR]
        battery = data[BYTE_BATTERY] if len(data) > BYTE_BATTERY else -1
        motion = data[BYTE_MOTION] if len(data) > BYTE_MOTION else 0
        pi = data[BYTE_PI] if len(data) > BYTE_PI else 0
        wearing = data[BYTE_WEARING] if len(data) > BYTE_WEARING else 1

        # Detect "not worn" or calibrating
        # wearing == 0 means device is not on finger
        # spo2 == 0 and hr == 0 means calibrating/no signal
        finger_off = (wearing == 0) or (spo2 == 0 and heart_rate == 0)

        sys.stderr.write(
            f"  -> SpO2={spo2}% HR={heart_rate}bpm "
            f"Motion={motion} Battery={battery}% PI={pi} "
            f"Wearing={wearing} FingerOff={finger_off}\n"
        )
        sys.stderr.flush()

        self.send_event({
            "event": "data",
            "spo2": spo2,
            "heart_rate": heart_rate,
            "motion": motion,
            "finger_off": finger_off,
            "timestamp": int(time.time() * 1000),
            "battery": battery,
            "pi": pi,
            "wearing": wearing,
            "raw_hex": hex_str,
            "packet_num": self.packet_count
        })

    async def read_stored_session(self, session_index: int):
        """
        Read a stored recording session from the device.
        Note: The exact protocol for reading stored data requires
        sending specific commands via the write characteristic.
        This is a simplified implementation.
        """
        if not self.client or not self.client.is_connected:
            self.send_event({
                "event": "error",
                "message": "Nicht verbunden",
                "code": "NOT_CONNECTED"
            })
            return

        try:
            # Request stored data command
            # The exact command bytes depend on the Viatom protocol
            # This needs to be validated with actual device
            cmd = bytearray([0xA5, 0x00, session_index, 0x00, 0x00, 0x00, 0x00, 0x5A])
            await self.client.write_gatt_char(WRITE_CHAR_UUID, cmd, response=False)

            # For now, send an empty session to indicate the feature needs protocol work
            self.send_event({
                "event": "stored_session",
                "session_index": session_index,
                "start_timestamp": 0,
                "duration_seconds": 0,
                "readings": []
            })

        except Exception as e:
            self.send_event({
                "event": "error",
                "message": f"Session lesen fehlgeschlagen: {e}",
                "code": "READ_FAILED"
            })

    async def process_command(self, cmd_json: str):
        """Parse and execute a command from Java."""
        try:
            cmd = json.loads(cmd_json.strip())
        except json.JSONDecodeError as e:
            self.send_event({
                "event": "error",
                "message": f"Ungueltiges JSON: {e}",
                "code": "INVALID_CMD"
            })
            return

        action = cmd.get("cmd", "")

        if action == "scan":
            timeout = cmd.get("timeout", 10)
            await self.scan(timeout)
        elif action == "connect":
            address = cmd.get("address", "")
            if not address:
                self.send_event({
                    "event": "error",
                    "message": "Keine Adresse angegeben",
                    "code": "MISSING_ADDRESS"
                })
            else:
                await self.connect(address)
        elif action == "disconnect":
            await self.disconnect()
        elif action == "read_stored":
            session_index = cmd.get("session_index", 0)
            await self.read_stored_session(session_index)
        elif action == "quit":
            await self.disconnect()
            self.running = False
        else:
            self.send_event({
                "event": "error",
                "message": f"Unbekannter Befehl: {action}",
                "code": "UNKNOWN_CMD"
            })

    async def run(self):
        """Main event loop: read commands from stdin, execute them."""
        self.send_event({"event": "ready"})

        loop = asyncio.get_event_loop()
        cmd_queue = asyncio.Queue()

        def stdin_reader():
            """Read stdin in a separate thread."""
            try:
                for line in sys.stdin:
                    line = line.strip()
                    if line:
                        asyncio.run_coroutine_threadsafe(cmd_queue.put(line), loop)
            except Exception:
                pass
            asyncio.run_coroutine_threadsafe(cmd_queue.put(None), loop)

        reader_thread = threading.Thread(target=stdin_reader, daemon=True)
        reader_thread.start()

        while self.running:
            try:
                cmd_line = await asyncio.wait_for(cmd_queue.get(), timeout=1.0)
                if cmd_line is None:
                    break
                await self.process_command(cmd_line)
            except asyncio.TimeoutError:
                continue
            except Exception as e:
                self.send_event({
                    "event": "error",
                    "message": f"Interner Fehler: {e}",
                    "code": "INTERNAL_ERROR"
                })

        # Cleanup
        if self.client and self.client.is_connected:
            try:
                await self.client.disconnect()
            except Exception:
                pass


if __name__ == "__main__":
    bridge = O2RingBridge()
    asyncio.run(bridge.run())
