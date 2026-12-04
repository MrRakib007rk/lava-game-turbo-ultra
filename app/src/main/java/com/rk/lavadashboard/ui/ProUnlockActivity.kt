package com.rk.lavadashboard.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rk.lavadashboard.BuildConfig
import com.rk.lavadashboard.billing.ActivationResult
import com.rk.lavadashboard.billing.EntitlementManager
import com.rk.lavadashboard.billing.EntitlementState
import com.rk.lavadashboard.haptics.HapticEngine

class ProUnlockActivity : ComponentActivity() {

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
                ProUnlockContent(theme = theme, onBack = { finish() })
            }
        }
    }
}

@Composable
private fun ProUnlockContent(
    theme: LavaComposeTheme,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var entitlement by remember { mutableStateOf(EntitlementManager.getEntitlementState(context)) }
    var licenseInput by remember { mutableStateOf("") }
    var paymentIdInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var isClaiming by remember { mutableStateOf(false) }

    val (badgeLabel, badgeColor) = when (val st = entitlement) {
        is EntitlementState.ProLifetime -> "PRO LIFETIME" to Color(0xFF00E676)
        is EntitlementState.TrialActive -> "FREE TRIAL: ${st.daysRemaining}D LEFT" to theme.accent
        EntitlementState.TrialExpired -> "TRIAL EXPIRED" to Color(0xFFFF1744)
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = {
                        if (AppConfigStore.isHapticsEnabled(context)) {
                            HapticEngine.getInstance(context).click()
                        }
                        onBack()
                    },
                    modifier = Modifier.height(34.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.textPrimary),
                    border = BorderStroke(1.dp, theme.border),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "< BACK",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = theme.fontFamily
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "GAME TURBO ULTRA // PRO",
                    color = theme.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFamily
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.card)
                    .border(1.dp, badgeColor, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = badgeLabel,
                    color = badgeColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFamily
                )
            }
        }

        // TWO-PANE BODY
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // LEFT PANE (0.48f): Status, Unlocked Pro Features & Purchase Button
            Column(
                modifier = Modifier
                    .weight(0.48f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.surface)
                    .border(1.dp, theme.border, RoundedCornerShape(12.dp))
                    .padding(12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.card)
                        .border(1.dp, badgeColor, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val headline = when (val st = entitlement) {
                        is EntitlementState.ProLifetime -> "PRO LIFETIME ACTIVE (${st.licenseId})"
                        is EntitlementState.TrialActive -> "30-DAY PRO TRIAL: ${st.daysRemaining} DAYS REMAINING"
                        EntitlementState.TrialExpired -> "30-DAY PRO TRIAL EXPIRED"
                    }
                    Text(
                        text = headline,
                        color = badgeColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = theme.fontFamily
                    )
                    Text(
                        text = "Basic 3D Game Space browsing and game launching always stay free. Unlock Pro forever for Rs. 100 (one-time payment, zero subscriptions).",
                        color = theme.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = theme.fontFamily
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.card)
                        .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "PRO FEATURES UNLOCKED FOREVER",
                        color = theme.accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = theme.fontFamily
                    )
                    listOf(
                        "- In-Game Overlay HUD (Tactical Blade & Dual-Wing Cockpit)",
                        "- Always-On Draggable Mini-Stats Strip",
                        "- Pro Crosshair Studio & X/Y Pixel Offset Calibrator",
                        "- 1080x640 PNG Benchmark Card Export & Sharing",
                        "- Live RGB Spectrum Theme & ADPF Adaptive Tuning Advisor"
                    ).forEach { feature ->
                        Text(
                            text = feature,
                            color = theme.textPrimary,
                            fontSize = 11.sp,
                            fontFamily = theme.fontFamily
                        )
                    }
                }

                if (BuildConfig.ENABLE_EXTERNAL_PAYMENT && entitlement !is EntitlementState.ProLifetime) {
                    Button(
                        onClick = {
                            if (AppConfigStore.isHapticsEnabled(context)) {
                                HapticEngine.getInstance(context).click()
                            }
                            val payUrl = BuildConfig.RAZORPAY_PAYMENT_URL.trim()
                            if (payUrl.startsWith("https://")) {
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(payUrl)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                } catch (_: Throwable) {
                                    Toast.makeText(context, "No browser found to open payment page", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(context, "Payment link not configured yet", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = theme.accent,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = "PAY RS. 100 VIA UPI / RAZORPAY",
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = theme.fontFamily
                        )
                    }
                }
            }

            // RIGHT PANE (0.52f): Key Activation & Claim (githubFull) or Play Billing Notice (playStore)
            Column(
                modifier = Modifier
                    .weight(0.52f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.surface)
                    .border(1.dp, theme.border, RoundedCornerShape(12.dp))
                    .padding(12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!BuildConfig.ENABLE_EXTERNAL_PAYMENT) {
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
                            text = "GOOGLE PLAY EDITION",
                            color = theme.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = theme.fontFamily
                        )
                        Text(
                            text = "Standard Edition -- Play Billing integration coming soon",
                            color = theme.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = theme.fontFamily
                        )
                    }
                } else {
                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = theme.accent,
                        unfocusedBorderColor = theme.border,
                        focusedTextColor = theme.textPrimary,
                        unfocusedTextColor = theme.textPrimary,
                        cursorColor = theme.accent
                    )

                    if (statusMessage != null) {
                        val fbColor = if (statusIsError) Color(0xFFFF1744) else Color(0xFF00E676)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(fbColor.copy(alpha = 0.12f))
                                .border(1.dp, fbColor, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = statusMessage!!,
                                color = fbColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = theme.fontFamily
                            )
                        }
                    }

                    // Card 1: Enter Offline License Key
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.card)
                            .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "ENTER LICENSE KEY",
                            color = theme.accent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = theme.fontFamily
                        )
                        OutlinedTextField(
                            value = licenseInput,
                            onValueChange = { licenseInput = it },
                            placeholder = {
                                Text("LGTU1.<payload>.<signature>", color = theme.textSecondary, fontSize = 11.sp)
                            },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (AppConfigStore.isHapticsEnabled(context)) {
                                    HapticEngine.getInstance(context).click()
                                }
                                when (val res = EntitlementManager.activateLicenseKey(context, licenseInput)) {
                                    is ActivationResult.Activated -> {
                                        entitlement = EntitlementManager.getEntitlementState(context)
                                        statusIsError = false
                                        statusMessage = "Activated Pro Lifetime (${res.licenseId})"
                                    }
                                    is ActivationResult.Invalid -> {
                                        statusIsError = true
                                        statusMessage = res.reason
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(38.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.accent,
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = "ACTIVATE",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = theme.fontFamily
                            )
                        }
                    }

                    // Card 2: Auto-Claim by Razorpay Payment ID + Email
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.card)
                            .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "CLAIM BY PAYMENT ID",
                            color = theme.accent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = theme.fontFamily
                        )
                        OutlinedTextField(
                            value = paymentIdInput,
                            onValueChange = { paymentIdInput = it },
                            placeholder = { Text("Razorpay Payment ID (pay_...)", color = theme.textSecondary, fontSize = 11.sp) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { emailInput = it },
                            placeholder = { Text("Checkout Email", color = theme.textSecondary, fontSize = 11.sp) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            enabled = !isClaiming,
                            onClick = {
                                if (AppConfigStore.isHapticsEnabled(context)) {
                                    HapticEngine.getInstance(context).click()
                                }
                                isClaiming = true
                                statusMessage = null
                                EntitlementManager.claimLicense(
                                    context = context,
                                    paymentId = paymentIdInput,
                                    email = emailInput,
                                    callback = object : EntitlementManager.ClaimCallback {
                                        override fun onResult(result: ActivationResult) {
                                            isClaiming = false
                                            when (result) {
                                                is ActivationResult.Activated -> {
                                                    entitlement = EntitlementManager.getEntitlementState(context)
                                                    statusIsError = false
                                                    statusMessage = "Claimed & Activated Pro Lifetime (${result.licenseId})"
                                                }
                                                is ActivationResult.Invalid -> {
                                                    statusIsError = true
                                                    statusMessage = result.reason
                                                }
                                            }
                                        }
                                    }
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(38.dp),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, theme.accent)
                        ) {
                            Text(
                                text = if (isClaiming) "CLAIMING..." else "CLAIM & ACTIVATE",
                                color = theme.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = theme.fontFamily
                            )
                        }
                    }
                }
            }
        }
    }
}
