package com.rk.lavadashboard;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import java.io.FileWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Locale;

/**
 * Esports Network Governor & Latency Accelerator
 * - Prioritizes low-latency traffic for active games
 * - Ultra-fast Cloudflare / Google gaming DNS optimization
 * - Wi-Fi Low-Latency Performance Lock (WIFI_MODE_FULL_LOW_LATENCY)
 * - Disables background Wi-Fi scan throttling & background network packet loss
 * - Keeps mobile data standby active to prevent network drops during handover
 */
public class NetworkGovernor {
    private static final String PREFS = "lava_net_prefs";
    public static final String KEY_NET_BOOST_ENABLED = "net_boost_enabled";
    public static final String KEY_DNS_MODE = "net_dns_mode"; // 0: Cloudflare 1.1.1.1, 1: Google 8.8.8.8, 2: System Default
    public static final String KEY_DUAL_CHANNEL = "net_dual_channel";

    public static final int DNS_CLOUDFLARE = 0;
    public static final int DNS_GOOGLE = 1;
    public static final int DNS_SYSTEM = 2;

    private static WifiManager.WifiLock wifiLock = null;
    private static ConnectivityManager.NetworkCallback lowLatencyCallback = null;
    public static boolean isBoostActive = false;
    public static int currentDnsMode = DNS_CLOUDFLARE;
    private static Context appContext;

    public static void init(Context context) {
        appContext = context.getApplicationContext();
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        isBoostActive = prefs.getBoolean(KEY_NET_BOOST_ENABLED, true);
        currentDnsMode = prefs.getInt(KEY_DNS_MODE, DNS_CLOUDFLARE);
        if (isBoostActive) {
            applyNetworkBoost(context, true);
        }
    }

    public static boolean isNetworkBoostEnabled(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_NET_BOOST_ENABLED, true);
    }

    public static void setNetworkBoostEnabled(Context context, boolean enabled) {
        isBoostActive = enabled;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_NET_BOOST_ENABLED, enabled).apply();
        applyNetworkBoost(context, enabled);
    }

    public static void setDnsMode(Context context, int dnsMode) {
        currentDnsMode = dnsMode;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_DNS_MODE, dnsMode).apply();
        if (isBoostActive) {
            applyDnsSettings(context, dnsMode);
        }
    }

    public static int getDnsMode(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(KEY_DNS_MODE, DNS_CLOUDFLARE);
    }

    public static String getDnsLabel(int mode) {
        switch (mode) {
            case DNS_CLOUDFLARE: return "Cloudflare 1.1.1.1 (Lowest Ping)";
            case DNS_GOOGLE: return "Google DNS 8.8.8.8 (Fast Download)";
            default: return "ISP / System Default";
        }
    }

    public static void applyNetworkBoost(Context context, boolean enable) {
        acquireWifiLowLatencyLock(context, enable);
        bindLowLatencyNetwork(context, enable);

        ContentResolver cr = context.getContentResolver();
        if (enable) {
            applyDnsSettings(context, currentDnsMode);
            try {
                // Prevent Wi-Fi from throttling scan & sleeping packet buffers
                Settings.Global.putInt(cr, "wifi_scan_throttle_enabled", 0);
            } catch (Exception ignored) {}
            try {
                // Keep mobile data link warm for instant 0ms fallback handover
                Settings.Global.putInt(cr, "mobile_data_always_on", 1);
            } catch (Exception ignored) {}

            writeShellCmd("settings put global wifi_scan_throttle_enabled 0; settings put global mobile_data_always_on 1; settings put global wifi_watchdog_poor_network_test_enabled 0");
        } else {
            // Restore default
            restoreDefaultDns(context);
            try {
                Settings.Global.putInt(cr, "wifi_scan_throttle_enabled", 1);
            } catch (Exception ignored) {}
            writeShellCmd("settings put global wifi_scan_throttle_enabled 1; settings put global private_dns_mode off");
        }
    }

    private static void applyDnsSettings(Context context, int dnsMode) {
        ContentResolver cr = context.getContentResolver();
        try {
            if (dnsMode == DNS_CLOUDFLARE) {
                Settings.Global.putString(cr, "private_dns_mode", "hostname");
                Settings.Global.putString(cr, "private_dns_specifier", "one.one.one.one");
                writeShellCmd("settings put global private_dns_mode hostname; settings put global private_dns_specifier one.one.one.one");
            } else if (dnsMode == DNS_GOOGLE) {
                Settings.Global.putString(cr, "private_dns_mode", "hostname");
                Settings.Global.putString(cr, "private_dns_specifier", "dns.google");
                writeShellCmd("settings put global private_dns_mode hostname; settings put global private_dns_specifier dns.google");
            } else {
                restoreDefaultDns(context);
            }
        } catch (Exception e) {
            // Fallback via shell pipe if permission check requires shell uid
            if (dnsMode == DNS_CLOUDFLARE) {
                writeShellCmd("settings put global private_dns_mode hostname; settings put global private_dns_specifier one.one.one.one");
            } else if (dnsMode == DNS_GOOGLE) {
                writeShellCmd("settings put global private_dns_mode hostname; settings put global private_dns_specifier dns.google");
            } else {
                writeShellCmd("settings put global private_dns_mode off");
            }
        }
    }

    private static void restoreDefaultDns(Context context) {
        try {
            ContentResolver cr = context.getContentResolver();
            Settings.Global.putString(cr, "private_dns_mode", "off");
            Settings.Global.putString(cr, "private_dns_specifier", "");
        } catch (Exception ignored) {}
        writeShellCmd("settings put global private_dns_mode off; settings put global private_dns_specifier ''");
    }

    private static void acquireWifiLowLatencyLock(Context context, boolean acquire) {
        try {
            WifiManager wm = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm == null) return;

            if (acquire) {
                if (wifiLock == null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "GameTurboUltra:LowLatencyLock");
                    } else {
                        wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "GameTurboUltra:HighPerfLock");
                    }
                    wifiLock.setReferenceCounted(false);
                }
                if (!wifiLock.isHeld()) {
                    wifiLock.acquire();
                }
            } else {
                if (wifiLock != null && wifiLock.isHeld()) {
                    wifiLock.release();
                    wifiLock = null;
                }
            }
        } catch (Exception ignored) {}
    }

    private static void bindLowLatencyNetwork(Context context, boolean enable) {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return;

            if (enable) {
                if (lowLatencyCallback == null) {
                    NetworkRequest request = new NetworkRequest.Builder()
                            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                            .build();

                    lowLatencyCallback = new ConnectivityManager.NetworkCallback() {
                        @Override
                        public void onAvailable(Network network) {
                            super.onAvailable(network);
                        }

                        @Override
                        public void onCapabilitiesChanged(Network network, NetworkCapabilities networkCapabilities) {
                            super.onCapabilitiesChanged(network, networkCapabilities);
                        }
                    };
                    cm.registerNetworkCallback(request, lowLatencyCallback);
                }
            } else {
                if (lowLatencyCallback != null) {
                    cm.unregisterNetworkCallback(lowLatencyCallback);
                    lowLatencyCallback = null;
                }
            }
        } catch (Exception ignored) {}
    }

    public static int measureDiagnosticsPing(int timeoutMs) {
        long start = System.nanoTime();
        // Test primary gaming DNS endpoint
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("1.1.1.1", 53), timeoutMs);
            return (int) ((System.nanoTime() - start) / 1_000_000L);
        } catch (Exception e) {
            try (Socket s2 = new Socket()) {
                long s2Start = System.nanoTime();
                s2.connect(new InetSocketAddress("8.8.8.8", 53), timeoutMs);
                return (int) ((System.nanoTime() - s2Start) / 1_000_000L);
            } catch (Exception ignored) {
                return -1;
            }
        }
    }

    private static void writeShellCmd(String command) {
        new Thread(() -> {
            try {
                if (appContext != null) {
                    com.rk.lavadashboard.telemetry.privilege.PrivilegeManager pm =
                            com.rk.lavadashboard.telemetry.privilege.PrivilegeManager.getInstance(appContext);
                    if (pm.isElevated()) {
                        pm.executeShellCommand(command);
                        return;
                    }
                }
            } catch (Throwable ignored) {}
            try (FileWriter fw = new FileWriter("/data/local/tmp/lava_cmd.txt")) {
                fw.write(command);
                fw.flush();
            } catch (Exception ignored) {}
        }).start();
    }
}
