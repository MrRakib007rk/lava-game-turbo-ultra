package com.rk.lavadashboard.telemetry.data;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "game_sessions")
public class GameSessionEntity {
    @PrimaryKey(autoGenerate = true)
    public long sessionId;

    public String packageName;
    public String gameName;
    public long startTimeMillis;
    public long endTimeMillis;
    public int durationSeconds;

    public float avgFps;
    public int minFps;
    public int maxFps;
    public int fps1PercentLow;
    public float avgFrameTimeMs;

    public float peakCpuTemp;
    public float peakGpuTemp;
    public float peakBatteryTemp;

    public int batteryStartPct;
    public int batteryEndPct;
    public int batteryDrainPercent;
    public float avgPowerWatts;
    public int throttlingEventsCount;

    public GameSessionEntity() {}
}
