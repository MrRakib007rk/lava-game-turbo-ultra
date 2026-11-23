package com.rk.lavadashboard.telemetry.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface SessionDao {
    @Query("SELECT * FROM game_sessions ORDER BY startTimeMillis DESC")
    List<GameSessionEntity> getAllSessionsNewestFirst();

    @Query("SELECT * FROM game_sessions WHERE sessionId = :id LIMIT 1")
    GameSessionEntity getSessionById(long id);

    @Query("SELECT * FROM telemetry_samples WHERE sessionId = :sessionId ORDER BY elapsedSeconds ASC")
    List<TelemetrySampleEntity> getSamplesForSession(long sessionId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertSession(GameSessionEntity session);

    @Update
    void updateSession(GameSessionEntity session);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertSample(TelemetrySampleEntity sample);

    @Query("DELETE FROM game_sessions WHERE sessionId = :sessionId")
    void deleteSession(long sessionId);

    @Query("DELETE FROM game_sessions")
    void deleteAllSessions();
}
