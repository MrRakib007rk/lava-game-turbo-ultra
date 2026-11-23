package com.rk.lavadashboard.telemetry.daemon;

import android.net.LocalServerSocket;
import android.net.LocalSocket;
import android.os.Process;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Standalone UID 2000 (ADB Shell) / UID 0 (Root) background telemetry server.
 * Spawned via PC USB `adb shell sh .../start_lava_daemon.sh`, Wireless ADB, or `su`.
 * Listens on abstract Unix domain socket "rk_lava_telemetry_v2".
 */
public class TelemetryDaemonServer {
    public static final String SOCKET_NAME = "rk_lava_telemetry_v2";
    private static final String END_MARKER = "__LAVA_EOF__";

    public static void main(String[] args) {
        int appUid;
        try {
            java.lang.Process lookup = new ProcessBuilder("cmd", "package", "list", "packages", "--user", "0", "-U", "com.rk.lavadashboard").start();
            appUid = -1;
            try (BufferedReader lines = new BufferedReader(new InputStreamReader(lookup.getInputStream()))) {
                String line;
                while ((line = lines.readLine()) != null) {
                    if (line.matches("package:com[.]rk[.]lavadashboard uid:[0-9]+"))
                        appUid = Integer.parseInt(line.substring(line.lastIndexOf(':') + 1));
                }
            }
            if (lookup.waitFor() != 0 || appUid < 10000) return;
        } catch (Exception e) { return; }
        try (LocalServerSocket serverSocket = new LocalServerSocket(SOCKET_NAME)) {
            while (true) {
                try {
                    LocalSocket client = serverSocket.accept();
                    if (client.getPeerCredentials().getUid() != appUid) {
                        client.close();
                        continue;
                    }
                    new Thread(() -> handleClient(client), "LavaDaemonWorker").start();
                } catch (Throwable ignored) {}
            }
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
    }

    private static void handleClient(LocalSocket client) {
        try (LocalSocket socket = client;
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = socket.getOutputStream()) {

            String cmd = in.readLine();
            if (cmd != null) {
                cmd = cmd.trim();
                String result;
                if ("PING".equals(cmd)) {
                    result = "PONG:" + Process.myUid();
                } else {
                    result = executeShell(cmd);
                }
                byte[] payload = (result + "\n" + END_MARKER + "\n").getBytes(StandardCharsets.UTF_8);
                out.write(payload);
                out.flush();
            }
        } catch (Throwable ignored) {}
    }

    private static String executeShell(String cmd) {
        StringBuilder sb = new StringBuilder();
        try {
            java.lang.Process p = new ProcessBuilder("sh", "-c", cmd)
                    .redirectErrorStream(true)
                    .start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(line);
                }
            }
            p.waitFor();
        } catch (Throwable ignored) {}
        return sb.toString();
    }
}
