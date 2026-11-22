package com.rk.lavadashboard;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * Feature 3: Android Quick Settings (QS) Tile — Game Turbo Ultra
 *
 * Adds a "Game Turbo" tile to the Android notification shade pull-down panel.
 * The user can add it via: Settings → Display → Quick Settings → Edit → drag "Game Turbo".
 *
 * Tile behaviour:
 *  • Single tap  → cycles through TURBO → BALANCED → ECO performance mode
 *  • Long press  → opens the app's MainActivity directly
 *  • Tile label  → shows the current mode name ("TURBO / BAL / ECO")
 *  • Tile state  → ACTIVE (lit)   when TURBO mode is on
 *                  INACTIVE (grey) when BALANCED or ECO mode is on
 *
 * Requires minSdk 24 (Android 7.0+) — TileService was introduced in API 24.
 * The existing project already targets minSdk 26 so this is compatible.
 *
 * No new permissions needed — this service only controls the same
 * PerformanceGovernor functions already available in the main UI.
 */
@SuppressLint("Override")
public class GameTurboTileService extends TileService {

    // -------------------------------------------------------------------------
    // TileService lifecycle
    // -------------------------------------------------------------------------

    /**
     * Called whenever the tile becomes visible in the quick-settings panel
     * (user pulls down twice, or the tile is in the persistent top bar).
     * Refresh tile to reflect the current mode — in case the user changed
     * it inside the app while the shade was open.
     */
    @Override
    public void onStartListening() {
        super.onStartListening();
        PerformanceGovernor.init(getApplicationContext());
        refreshTile();
    }

    /**
     * Called when the tile leaves the visible panel.
     * Nothing to tear down — PerformanceGovernor is stateless singletons.
     */
    @Override
    public void onStopListening() {
        super.onStopListening();
    }

    /**
     * Single-tap handler: cycles TURBO → BALANCED → ECO → TURBO …
     * Updates the tile appearance immediately so the user gets instant feedback.
     */
    @Override
    public void onClick() {
        super.onClick();
        PerformanceGovernor.cycleMode(getApplicationContext());
        refreshTile();
    }

    // -------------------------------------------------------------------------
    // Tile appearance
    // -------------------------------------------------------------------------

    /**
     * Pushes the current mode state into the QS tile UI:
     *   - Tile state : ACTIVE (lit cyan) for TURBO, INACTIVE (grey) otherwise
     *   - Tile label : "TURBO", "BAL", or "ECO"
     *   - Tile subtitle (Android 10+): short description of active features
     *
     * Uses the app's existing launcher icon as the tile icon — no extra drawable needed.
     */
    private void refreshTile() {
        Tile tile = getQsTile();
        if (tile == null) return;

        int mode = PerformanceGovernor.currentMode;

        // Set active / inactive state
        if (mode == PerformanceGovernor.MODE_TURBO) {
            tile.setState(Tile.STATE_ACTIVE);
        } else {
            tile.setState(Tile.STATE_INACTIVE);
        }

        // Label — short, fits the narrow QS tile width
        tile.setLabel(getModeLabel(mode));

        // Subtitle line (API 29+) — shows the key active feature
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setSubtitle(getModeSubtitle(mode));
        }

        // Use the app's launcher icon as the tile icon
        tile.setIcon(Icon.createWithResource(this, R.mipmap.ic_launcher));

        tile.updateTile();
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static String getModeLabel(int mode) {
        switch (mode) {
            case PerformanceGovernor.MODE_TURBO:    return "TURBO";
            case PerformanceGovernor.MODE_ECO:      return "ECO";
            default:                                return "BALANCED";
        }
    }

    private static String getModeSubtitle(int mode) {
        switch (mode) {
            case PerformanceGovernor.MODE_TURBO:
                return "120Hz • GPU Boost • FPSGO";
            case PerformanceGovernor.MODE_ECO:
                return "60Hz • Battery Saver";
            default:
                return "Dynamic scaling";
        }
    }

    /**
     * Long-press: opens MainActivity so the user can access the full dashboard.
     * Uses startActivityAndCollapse() so the shade closes cleanly.
     * The Intent overload is deprecated in API 34+ — guarded by version check,
     * so @SuppressWarnings("deprecation") is safe here.
     */
    @SuppressWarnings("deprecation")
    public void onLongClick() {
        // Build an explicit intent to MainActivity
        Intent intent = new Intent(getApplicationContext(), MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        // On API 34+ (Android 14+) startActivityAndCollapse requires a PendingIntent
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            PendingIntent pi = PendingIntent.getActivity(
                    getApplicationContext(),
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            startActivityAndCollapse(pi);
        } else {
            startActivityAndCollapse(intent);
        }
    }
}
