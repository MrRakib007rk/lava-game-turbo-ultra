package com.rk.lavadashboard.ui

import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rk.lavadashboard.BuildConfig
import com.rk.lavadashboard.haptics.HapticEngine
import com.rk.lavadashboard.telemetry.privilege.PrivilegeManager
import rikka.shizuku.Shizuku

class SetupWizardActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeManager.applySystemBars(this)

        setContent {
            val themeMode = ThemeManager.getActiveTheme(this)
            val fontMode = ThemeManager.getFontMode(this)
            val rgbSpeed = ThemeManager.getRgbCycleDurationMs(this)
            val theme = lavaComposeTheme(themeMode, fontMode, rgbSpeed)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.background)
                    .safeDrawingPadding()
            ) {
                SetupWizardContent(
                    theme = theme,
                    onComplete = {
                        AppConfigStore.setBoolean(this@SetupWizardActivity, AppConfigStore.KEY_SETUP_COMPLETED, true)
                        finish()
                    }
                )
            }
        }
    }
}

private data class SetupReadinessState(
    val overlayGranted: Boolean = false,
    val usageGranted: Boolean = false,
    val dndGranted: Boolean = false,
    val writeSettingsGranted: Boolean = false,
    val shizukuElevated: Boolean = false
) {
    val grantedCount: Int
        get() = listOf(overlayGranted, usageGranted, dndGranted, writeSettingsGranted).count { it }
}

@Composable
private fun SetupWizardContent(
    theme: LavaComposeTheme,
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    var readiness by remember { mutableStateOf(sampleReadiness(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                readiness = sampleReadiness(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val shizukuListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == 101) {
                readiness = sampleReadiness(context)
                val msg = if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    "Shizuku UID 2000 authorized"
                } else {
                    "Shizuku permission denied"
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
        if (BuildConfig.ENABLE_SHIZUKU_TOOLS) {
            try {
                Shizuku.addRequestPermissionResultListener(shizukuListener)
            } catch (_: Throwable) {}
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (BuildConfig.ENABLE_SHIZUKU_TOOLS) {
                try {
                    Shizuku.removeRequestPermissionResultListener(shizukuListener)
                } catch (_: Throwable) {}
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        // TOP HEADER
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "GAME TURBO ULTRA // SETUP",
                color = theme.textPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = theme.fontFamily
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pillColor = if (readiness.grantedCount == 4) Color(0xFF00E676) else theme.accent
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.card)
                        .border(1.dp, pillColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "${readiness.grantedCount} / 4 PERMISSIONS",
                        color = pillColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = theme.fontFamily
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (AppConfigStore.isHapticsEnabled(context)) {
                            HapticEngine.getInstance(context).click()
                        }
                        onComplete()
                    },
                    modifier = Modifier.height(34.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.textSecondary),
                    border = BorderStroke(1.dp, theme.border),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "SKIP",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = theme.fontFamily
                    )
                }
            }
        }

        // TWO-PANE BODY (55% LEFT CHECKLIST / 45% RIGHT GUIDE)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // LEFT PANE (0.55f)
            Column(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.surface)
                    .border(1.dp, theme.border, RoundedCornerShape(12.dp))
                    .padding(12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "CORE ANDROID PERMISSIONS",
                    color = theme.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFamily
                )

                PermissionChecklistRow(
                    title = "Display Over Other Apps",
                    description = "Required for Tactical Blade, Mini-Stats Strip and Crosshair",
                    granted = readiness.overlayGranted,
                    theme = theme,
                    onGrant = {
                        openSettingsIntent(
                            context,
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    }
                )

                PermissionChecklistRow(
                    title = "Usage Access",
                    description = "Enables Per-App Battery Drain and Game Foreground Detection",
                    granted = readiness.usageGranted,
                    theme = theme,
                    onGrant = {
                        val pkgIntent = Intent(
                            Settings.ACTION_USAGE_ACCESS_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        )
                        val fallbackIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                        openSettingsIntent(context, pkgIntent, fallbackIntent)
                    }
                )

                PermissionChecklistRow(
                    title = "Do Not Disturb Access",
                    description = "Enables Gaming DND Shield and Call Silence",
                    granted = readiness.dndGranted,
                    theme = theme,
                    onGrant = {
                        openSettingsIntent(
                            context,
                            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                        )
                    }
                )

                PermissionChecklistRow(
                    title = "Modify System Settings",
                    description = "Enables Anti-Dim Lock and In-Game Brightness Slider",
                    granted = readiness.writeSettingsGranted,
                    theme = theme,
                    onGrant = {
                        openSettingsIntent(
                            context,
                            Intent(
                                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    }
                )
            }

            // RIGHT PANE (0.45f)
            Column(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.surface)
                    .border(1.dp, theme.border, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (BuildConfig.ENABLE_SHIZUKU_TOOLS) {
                        val badgeColor = if (readiness.shizukuElevated) Color(0xFF00E676) else Color(0xFFFFB300)
                        val badgeText = if (readiness.shizukuElevated) "ACTIVE UID 2000" else "STANDARD MODE"

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SHIZUKU ELEVATION (OPTIONAL)",
                                color = theme.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = theme.fontFamily,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(theme.card)
                                    .border(1.dp, badgeColor, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = badgeText,
                                    color = badgeColor,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = theme.fontFamily
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.card)
                                .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "1. Enable Wireless Debugging in Android Developer Options.",
                                color = theme.textPrimary,
                                fontSize = 11.5.sp,
                                fontFamily = theme.fontFamily
                            )
                            Text(
                                text = "2. Open Shizuku, pair with Wireless Debugging, and tap Start.",
                                color = theme.textPrimary,
                                fontSize = 11.5.sp,
                                fontFamily = theme.fontFamily
                            )
                            Text(
                                text = "3. Return here and tap Authorize Shizuku for live FPS and Render Scale.",
                                color = theme.textPrimary,
                                fontSize = 11.5.sp,
                                fontFamily = theme.fontFamily
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (AppConfigStore.isHapticsEnabled(context)) {
                                        HapticEngine.getInstance(context).click()
                                    }
                                    val launch = context.packageManager
                                        .getLaunchIntentForPackage("moe.shizuku.privileged.api")
                                    if (launch != null) {
                                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        openSettingsIntent(context, launch)
                                    } else {
                                        val webIntent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://shizuku.rikka.app/")
                                        )
                                        openSettingsIntent(context, webIntent)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                shape = RoundedCornerShape(9.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.textPrimary),
                                border = BorderStroke(1.dp, theme.border),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    text = "OPEN SHIZUKU",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = theme.fontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Button(
                                onClick = {
                                    if (AppConfigStore.isHapticsEnabled(context)) {
                                        HapticEngine.getInstance(context).click()
                                    }
                                    try {
                                        if (Shizuku.pingBinder()) {
                                            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                                                readiness = sampleReadiness(context)
                                                Toast.makeText(context, "Shizuku UID 2000 active", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Shizuku.requestPermission(101)
                                            }
                                        } else {
                                            Toast.makeText(context, "Start Shizuku service first", Toast.LENGTH_SHORT).show()
                                        }
                                    } catch (_: Throwable) {
                                        Toast.makeText(context, "Start Shizuku service first", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                shape = RoundedCornerShape(9.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = theme.card,
                                    contentColor = theme.accent
                                ),
                                border = BorderStroke(1.dp, theme.accent),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    text = "AUTHORIZE",
                                    color = theme.accent,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = theme.fontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "PLAY STORE EDITION",
                            color = theme.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = theme.fontFamily
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.card)
                                .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "STANDARD ANDROID EDITION — Game Space, Pro Crosshair, DND Shield, Audio EQ, and Battery Diagnostics are ready.",
                                color = theme.textPrimary,
                                fontSize = 12.sp,
                                fontFamily = theme.fontFamily
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = {
                        if (AppConfigStore.isHapticsEnabled(context)) {
                            HapticEngine.getInstance(context).click()
                        }
                        onComplete()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.accent,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = "ENTER GAME SPACE",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = theme.fontFamily
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionChecklistRow(
    title: String,
    description: String,
    granted: Boolean,
    theme: LavaComposeTheme,
    onGrant: () -> Unit
) {
    val context = LocalContext.current
    val grantedColor = Color(0xFF00E676)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(theme.card)
            .border(1.dp, if (granted) grantedColor.copy(alpha = 0.45f) else theme.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = theme.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = theme.fontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                color = theme.textSecondary,
                fontSize = 10.5.sp,
                fontFamily = theme.fontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        if (granted) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(grantedColor.copy(alpha = 0.14f))
                    .border(1.dp, grantedColor, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "GRANTED",
                    color = grantedColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFamily
                )
            }
        } else {
            Button(
                onClick = {
                    if (AppConfigStore.isHapticsEnabled(context)) {
                        HapticEngine.getInstance(context).click()
                    }
                    onGrant()
                },
                modifier = Modifier.height(32.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.accent,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
            ) {
                Text(
                    text = "GRANT",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFamily
                )
            }
        }
    }
}

private fun sampleReadiness(context: Context): SetupReadinessState {
    val overlay = Settings.canDrawOverlays(context)
    val usage = hasUsageAccess(context)
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    val dnd = nm?.isNotificationPolicyAccessGranted == true
    val writeSettings = Settings.System.canWrite(context)
    val shizukuOk = if (BuildConfig.ENABLE_SHIZUKU_TOOLS) {
        try {
            val pm = PrivilegeManager.getInstance(context)
            pm.detectHighestTier()
            pm.isElevated
        } catch (_: Throwable) {
            false
        }
    } else false

    return SetupReadinessState(
        overlayGranted = overlay,
        usageGranted = usage,
        dndGranted = dnd,
        writeSettingsGranted = writeSettings,
        shizukuElevated = shizukuOk
    )
}

@Suppress("DEPRECATION")
private fun hasUsageAccess(context: Context): Boolean {
    return try {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    } catch (_: Throwable) {
        false
    }
}

private fun openSettingsIntent(context: Context, primary: Intent, fallback: Intent? = null) {
    try {
        primary.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(primary)
    } catch (_: Throwable) {
        if (fallback != null) {
            try {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(fallback)
                return
            } catch (_: Throwable) {}
        }
        Toast.makeText(context, "Unable to open system settings screen", Toast.LENGTH_SHORT).show()
    }
}
