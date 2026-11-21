package com.rk.lavadashboard.telemetry;

interface ITelemetryDaemon {
    String readSysNode(String path);
    String runShellCommand(String cmd);
    float[] getSurfaceFlingerStats(String layerName);
}
