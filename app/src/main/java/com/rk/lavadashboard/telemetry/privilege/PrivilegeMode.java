package com.rk.lavadashboard.telemetry.privilege;

/**
 * Available privilege execution tiers in descending capability order.
 */
public enum PrivilegeMode {
    /**
     * Root access via su binary (highest system privilege).
     */
    ROOT,

    /**
     * Built-in Wireless Debugging ADB daemon running as shell uid (2000).
     * Connects via local abstract socket or ADB port without requiring external apps.
     */
    BUILT_IN_ADB,

    /**
     * Shizuku privileged binder API (shell uid 2000).
     */
    SHIZUKU,

    /**
     * Standard Android application APIs (user uid).
     */
    BASIC_API
}
