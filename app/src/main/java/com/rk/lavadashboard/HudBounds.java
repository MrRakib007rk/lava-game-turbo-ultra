package com.rk.lavadashboard;

final class HudBounds {
    static int clamp(int offset, int screenSize, int panelSize) {
        return Math.max(0, Math.min(offset, screenSize - panelSize));
    }
}
