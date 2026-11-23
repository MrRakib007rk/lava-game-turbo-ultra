package com.rk.lavadashboard;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

public final class DashboardApplication extends Application implements Application.ActivityLifecycleCallbacks {
    private int visibleActivities;

    @Override public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(this);
    }
    boolean dashboardVisible() { return visibleActivities > 0; }
    @Override public void onActivityStarted(Activity a) { visibleActivities++; }
    @Override public void onActivityStopped(Activity a) { visibleActivities--; }
    @Override public void onActivityCreated(Activity a, Bundle b) {}
    @Override public void onActivityResumed(Activity a) {}
    @Override public void onActivityPaused(Activity a) {}
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
    @Override public void onActivityDestroyed(Activity a) {}
}
