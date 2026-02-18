#!/usr/bin/env python3
"""
O2Ring BLE Bridge Script
Communicates with the Java application via JSON lines on stdin/stdout.
Uses BLEAK for Bluetooth Low Energy communication on Windows.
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


class O2RingBridge:
    """Main bridge class handling BLE operations and stdio communication."""

    def __init__(self):
        self.client: Optional[BleakClient] = None
        self.running: bool = True
        self.connected_address: Optional[str] = None
        self.connected_name: Optional[str] = None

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

            # Try to get device name from services
            name = "O2Ring"
            for service in self.client.services:
                if service.uuid.lower() == SERVICE_UUID.lower():
                    name = "O2Ring"
                    break
            self.connected_name = name

            # Subscribe to notifications
            await self.client.start_notify(NOTIFY_CHAR_UUID, self._handle_notification)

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
        """Parse O2Ring BLE notification data packet."""
        # Detailed raw logging: hex + decimal for each byte
        hex_str = ' '.join(f'{b:02x}' for b in data)
        dec_str = ', '.join(str(b) for b in data)
        sys.stderr.write(f"RAW [{len(data)}] HEX: {hex_str}\n")
        sys.stderr.write(f"RAW [{len(data)}] DEC: [{dec_str}]\n")
        sys.stderr.flush()

        if len(data) < 4:
            sys.stderr.write(f"SKIP: packet too short ({len(data)} bytes)\n")
            sys.stderr.flush()
            return

        # O2Ring real-time data packet parsing
        # The exact format depends on firmware version.
        # Common format based on reverse engineering:
        # Byte 0: packet type/flags
        # Byte 1: SpO2 value
        # Byte 2: Pulse rate
        # Byte 3: Motion/movement index
        spo2 = data[1] if len(data) > 1 else 0
        heart_rate = data[2] if len(data) > 2 else 0
        motion = data[3] if len(data) > 3 else 0

        # Detect finger off: typically both spo2 and HR are 0 or 255
        finger_off = (spo2 == 0 or spo2 > 100 or heart_rate == 0)

        sys.stderr.write(f"PARSED: spo2={spo2} hr={heart_rate} motion={motion} finger_off={finger_off}\n")
        sys.stderr.flush()

        # Clamp to valid ranges
        if spo2 > 100:
            spo2 = 0
        if heart_rate > 250:
            heart_rate = 0

        self.send_event({
            "event": "data",
            "spo2": spo2,
            "heart_rate": heart_rate,
            "motion": motion,
            "finger_off": finger_off,
            "timestamp": int(time.time() * 1000)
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
            await self.client.write_gatt_char(WRITE_CHAR_UUID, cmd)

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
