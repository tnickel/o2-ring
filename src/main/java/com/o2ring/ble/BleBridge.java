package com.o2ring.ble;

import com.o2ring.util.PythonLocator;

import java.io.*;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BleBridge implements AutoCloseable {

    private Process pythonProcess;
    private BufferedWriter toProcess;
    private BufferedReader fromProcess;
    private final ExecutorService executorService;
    private final List<BleEventListener> listeners;
    private volatile boolean running;
    private String pythonPath;

    public BleBridge() {
        this.executorService = Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "ble-bridge");
            t.setDaemon(true);
            return t;
        });
        this.listeners = new CopyOnWriteArrayList<>();
    }

    public void start() throws IOException {
        pythonPath = PythonLocator.findPython()
            .orElseThrow(() -> new IOException(
                "Python 3 nicht gefunden. Bitte Python 3.7+ installieren."));

        if (!PythonLocator.isBleakInstalled(pythonPath)) {
            throw new IOException(
                "BLEAK nicht installiert. Bitte ausfuehren: pip install bleak");
        }

        String scriptPath = extractPythonScript();

        String[] cmd;
        if (pythonPath.contains(" ")) {
            String[] parts = pythonPath.split(" ");
            cmd = new String[parts.length + 1];
            System.arraycopy(parts, 0, cmd, 0, parts.length);
            cmd[parts.length] = scriptPath;
        } else {
            cmd = new String[]{pythonPath, scriptPath};
        }

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(false);
        pythonProcess = pb.start();

        toProcess = new BufferedWriter(new OutputStreamWriter(pythonProcess.getOutputStream()));
        fromProcess = new BufferedReader(new InputStreamReader(pythonProcess.getInputStream()));

        running = true;
        executorService.submit(this::readerLoop);
        executorService.submit(this::stderrLoop);
    }

    private String extractPythonScript() throws IOException {
        URL resource = getClass().getClassLoader().getResource("python/o2ring_ble.py");
        if (resource == null) {
            throw new IOException("Python-Script o2ring_ble.py nicht gefunden in Resources.");
        }

        try {
            if ("file".equals(resource.getProtocol())) {
                return new File(resource.toURI()).getAbsolutePath();
            }
        } catch (URISyntaxException ignored) {
        }

        Path tempScript = Files.createTempFile("o2ring_ble_", ".py");
        tempScript.toFile().deleteOnExit();
        try (InputStream in = resource.openStream()) {
            Files.copy(in, tempScript, StandardCopyOption.REPLACE_EXISTING);
        }
        return tempScript.toAbsolutePath().toString();
    }

    public void sendScan(int timeoutSeconds) {
        sendCommand(new BleCommand.Scan(timeoutSeconds));
    }

    public void sendConnect(String address) {
        sendCommand(new BleCommand.Connect(address));
    }

    public void sendDisconnect() {
        sendCommand(new BleCommand.Disconnect());
    }

    public void sendReadStored(int sessionIndex) {
        sendCommand(new BleCommand.ReadStored(sessionIndex));
    }

    private void sendCommand(BleCommand cmd) {
        if (toProcess == null) return;
        String json = cmd.toJson();
        dispatchEvent(new BleEvent.CommandSent(json));
        try {
            synchronized (toProcess) {
                toProcess.write(json);
                toProcess.newLine();
                toProcess.flush();
            }
        } catch (IOException e) {
            dispatchEvent(new BleEvent.Error("Fehler beim Senden: " + e.getMessage(), "SEND_ERROR"));
        }
    }

    private void readerLoop() {
        try {
            String line;
            while (running && (line = fromProcess.readLine()) != null) {
                if (line.isBlank()) continue;
                dispatchEvent(new BleEvent.RawReceived(line));
                BleEvent event = BleEvent.fromJson(line);
                dispatchEvent(event);
            }
        } catch (IOException e) {
            if (running) {
                dispatchEvent(new BleEvent.Error("Lesevorgang unterbrochen: " + e.getMessage(), "READ_ERROR"));
            }
        } finally {
            if (running) {
                running = false;
                dispatchEvent(new BleEvent.Disconnected("process_ended"));
            }
        }
    }

    private void stderrLoop() {
        try {
            BufferedReader stderr = new BufferedReader(new InputStreamReader(pythonProcess.getErrorStream()));
            String line;
            while (running && (line = stderr.readLine()) != null) {
                dispatchEvent(new BleEvent.PythonLog(line));
            }
        } catch (IOException ignored) {
        }
    }

    public void addListener(BleEventListener listener) {
        listeners.add(listener);
    }

    public void removeListener(BleEventListener listener) {
        listeners.remove(listener);
    }

    private void dispatchEvent(BleEvent event) {
        for (BleEventListener listener : listeners) {
            try {
                listener.onBleEvent(event);
            } catch (Exception e) {
                System.err.println("Error in BLE event listener: " + e.getMessage());
            }
        }
    }

    public boolean isRunning() {
        return running && pythonProcess != null && pythonProcess.isAlive();
    }

    @Override
    public void close() {
        running = false;
        if (toProcess != null) {
            try {
                sendCommand(new BleCommand.Quit());
            } catch (Exception ignored) {
            }
        }
        if (pythonProcess != null) {
            pythonProcess.destroyForcibly();
        }
        executorService.shutdownNow();
    }
}
