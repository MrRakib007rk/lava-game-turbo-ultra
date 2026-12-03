# Preserve stack trace diagnostics, annotations, generics, and Kotlin metadata
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# Shizuku & Binder AIDL interfaces
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-keep class * implements android.os.IInterface { *; }
-dontwarn rikka.shizuku.**
-dontwarn moe.shizuku.**

# Room entities, DAOs, and TelemetryDatabase
-keep class com.rk.lavadashboard.telemetry.data.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }

# Spring animations
-keep class androidx.dynamicanimation.** { *; }

# Custom View subclasses in com.rk.lavadashboard
-keep class com.rk.lavadashboard.** extends android.view.View {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# Kotlin/Java interop & feature modules
-keep class com.rk.lavadashboard.gameprofile.** { *; }
-keep class com.rk.lavadashboard.benchmark.** { *; }
-keep class com.rk.lavadashboard.intelligence.** { *; }
-keep class com.rk.lavadashboard.privilege.** { *; }
-keep class com.rk.lavadashboard.telemetry.privilege.** { *; }
-keep class com.rk.lavadashboard.update.** { *; }
-keep class com.rk.lavadashboard.ui.CrosshairPrefs { *; }
-keep class com.rk.lavadashboard.ui.CrosshairConfig { *; }
-keep class com.rk.lavadashboard.ui.AppConfigStore { *; }
-keep class com.rk.lavadashboard.ui.TacticalBladeOverlayView { *; }
-keep class com.rk.lavadashboard.ui.MiniStatsStripView { *; }
-keep class com.rk.lavadashboard.ui.DualWingCockpitView { *; }
-keep class com.rk.lavadashboard.ui.DualWingCockpitView$CockpitActionListener { *; }
-keep class com.rk.lavadashboard.ui.MatchHistoryActivity { *; }
-keep class com.rk.lavadashboard.ui.SetupWizardActivity { *; }
