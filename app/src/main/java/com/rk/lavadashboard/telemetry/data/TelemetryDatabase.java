package com.rk.lavadashboard.telemetry.data;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Database(entities = {GameSessionEntity.class, TelemetrySampleEntity.class}, version = 2, exportSchema = false)
public abstract class TelemetryDatabase extends RoomDatabase {
    private static final String DB_NAME = "game_telemetry_db";
    private static volatile TelemetryDatabase instance;

    public abstract SessionDao sessionDao();

    public static final ExecutorService databaseWriteExecutor = Executors.newSingleThreadExecutor();

    public static TelemetryDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (TelemetryDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                            context.getApplicationContext(),
                            TelemetryDatabase.class,
                            DB_NAME
                    ).addMigrations(new androidx.room.migration.Migration(1, 2) {
                        @Override
                        public void migrate(androidx.sqlite.db.SupportSQLiteDatabase db) {
                            db.execSQL("ALTER TABLE telemetry_samples ADD COLUMN gamePssKb INTEGER");
                        }
                    }).build();
                }
            }
        }
        return instance;
    }
}
