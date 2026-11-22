package com.rk.lavadashboard;

import android.graphics.drawable.Drawable;

/**
 * Model representing an installed or user-added game for RedMagic Game Space UI.
 */
public class RedMagicGameModel {
    public final String packageName;
    public final String title;
    public final Drawable icon;
    public boolean isAutoLaunch;
    public int estimatedFps = 120;
    public String genre = "ESPORTS";

    public RedMagicGameModel(String packageName, String title, Drawable icon) {
        this.packageName = packageName;
        this.title = title != null ? title : "Unknown Game";
        this.icon = icon;
        this.isAutoLaunch = true;
        this.genre = resolveGenre(packageName);
    }

    private static String resolveGenre(String pkg) {
        if (pkg == null) return "ESPORTS";
        String lower = pkg.toLowerCase();
        if (lower.contains("cod") || lower.contains("callofduty") || lower.contains("shooter")) return "FPS ACTION";
        if (lower.contains("freefire") || lower.contains("dts")) return "BATTLE ROYALE";
        if (lower.contains("dfm") || lower.contains("deltaforce") || lower.contains("proxima")) return "TACTICAL SHOOTER";
        if (lower.contains("pubg") || lower.contains("newstate") || lower.contains("imobile")) return "TACTICAL BR";
        if (lower.contains("mobile.legends") || lower.contains("moba")) return "5V5 MOBA";
        if (lower.contains("genshin") || lower.contains("honkai")) return "OPEN WORLD RPG";
        if (lower.contains("limelight") || lower.contains("moonlight")) return "CLOUD STREAM";
        if (lower.contains("winlator")) return "PC EMULATION";
        return "ACTION / ESPORTS";
    }
}
