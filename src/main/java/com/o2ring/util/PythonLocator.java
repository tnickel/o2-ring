package com.o2ring.util;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Optional;

public final class PythonLocator {

    private static final String[] CANDIDATES = {"python", "python3", "py -3"};

    private PythonLocator() {}

    public static Optional<String> findPython() {
        for (String candidate : CANDIDATES) {
            if (testPythonVersion(candidate)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    public static boolean isBleakInstalled(String pythonPath) {
        try {
            String[] cmd;
            if (pythonPath.contains(" ")) {
                cmd = pythonPath.split(" ");
                String[] full = new String[cmd.length + 2];
                System.arraycopy(cmd, 0, full, 0, cmd.length);
                full[cmd.length] = "-c";
                full[cmd.length + 1] = "import bleak; print(bleak.__version__)";
                cmd = full;
            } else {
                cmd = new String[]{pythonPath, "-c", "import bleak; print(bleak.__version__)"};
            }
            Process p = new ProcessBuilder(cmd)
                .redirectErrorStream(true)
                .start();
            int exit = p.waitFor();
            return exit == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean testPythonVersion(String candidate) {
        try {
            String[] cmd;
            if (candidate.contains(" ")) {
                String[] parts = candidate.split(" ");
                cmd = new String[parts.length + 1];
                System.arraycopy(parts, 0, cmd, 0, parts.length);
                cmd[parts.length] = "--version";
            } else {
                cmd = new String[]{candidate, "--version"};
            }
            Process p = new ProcessBuilder(cmd)
                .redirectErrorStream(true)
                .start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line = reader.readLine();
            int exit = p.waitFor();
            if (exit == 0 && line != null && line.startsWith("Python 3")) {
                return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }
}
