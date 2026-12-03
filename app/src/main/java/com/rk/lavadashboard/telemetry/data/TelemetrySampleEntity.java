package com.rk.lavadashboard.telemetry.data;

import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "telemetry_samples",
    foreignKeys = @ForeignKey(
        entity = GameSessionEntity.class,
        parentColumns = "sessionId",
        childColumns = "sessionId",
        onDelete = ForeignKey.CASCADE
    ),
    indices = {@Index("sessionId")}
)
public class TelemetrySampleEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public long sessionId;
    public int elapsedSeconds;
    public int fps;
    public float frameTimeMs;
    public float cpuTemp;
    public float gpuTemp;
    public float batteryTemp;
    public float powerWatts;
    public int thermalStatus;
    public Long gamePssKb;

    public TelemetrySampleEntity() {}
}
