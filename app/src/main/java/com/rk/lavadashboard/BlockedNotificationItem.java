package com.rk.lavadashboard;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class BlockedNotificationItem {
    public String packageName;
    public String appName;
    public String title;
    public String text;
    public long timestamp;

    public BlockedNotificationItem() {
        this.timestamp = System.currentTimeMillis();
    }

    public BlockedNotificationItem(String packageName, String appName, String title, String text, long timestamp) {
        this.packageName = packageName != null ? packageName : "";
        this.appName = appName != null ? appName : "Unknown App";
        this.title = title != null ? title : "";
        this.text = text != null ? text : "";
        this.timestamp = timestamp > 0 ? timestamp : System.currentTimeMillis();
    }

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        try {
            json.put("pkg", packageName);
            json.put("app", appName);
            json.put("title", title);
            json.put("text", text);
            json.put("time", timestamp);
        } catch (JSONException ignored) {}
        return json;
    }

    public static BlockedNotificationItem fromJson(JSONObject json) {
        if (json == null) return null;
        BlockedNotificationItem item = new BlockedNotificationItem();
        item.packageName = json.optString("pkg", "");
        item.appName = json.optString("app", "App");
        item.title = json.optString("title", "");
        item.text = json.optString("text", "");
        item.timestamp = json.optLong("time", System.currentTimeMillis());
        return item;
    }

    public String getFormattedTime() {
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss  (MMM dd)", Locale.getDefault());
        return sdf.format(new Date(timestamp));
    }
}
