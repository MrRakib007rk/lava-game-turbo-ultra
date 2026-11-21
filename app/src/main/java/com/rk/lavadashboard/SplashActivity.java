package com.rk.lavadashboard;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

public class SplashActivity extends Activity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private View logo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Fullscreen immersive styling
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setStatusBarColor(0xFF080C1E);
        getWindow().setNavigationBarColor(0xFF080C1E);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(0xFF080C1E);
        root.setPadding(dp(24), dp(32), dp(24), dp(32));

        ImageView iconFrame = new ImageView(this);
        iconFrame.setImageResource(R.mipmap.ic_launcher);
        root.addView(iconFrame, new LinearLayout.LayoutParams(dp(72), dp(72)));
        TextView brand = new TextView(this);
        brand.setText("Game Turbo Ultra");
        brand.setTextSize(25);
        brand.setTextColor(Color.WHITE);
        brand.setPadding(0, dp(18), 0, 0);
        root.addView(brand);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(root);
        setContentView(scroll);
        logo = iconFrame;
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean animate = ValueAnimator.areAnimatorsEnabled();
        if (animate) {
            logo.setAlpha(0.5f);
            logo.animate().alpha(1f).setDuration(220).start();
        }
        handler.postDelayed(() -> {
            startActivity(new Intent(this, MainActivity.class));
            finish();
        }, animate ? 240 : 0);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacksAndMessages(null);
        logo.animate().cancel();
        super.onPause();
    }
    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
