package com.rk.lavadashboard;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.rk.lavadashboard.ui.ThemeManager;

public class FloatingBrowserView extends LinearLayout {
    private final WindowManager windowManager;
    private WindowManager.LayoutParams params;
    private final Runnable onCloseCallback;

    private WebView webView;
    private EditText urlInput;
    private float downX, downY;
    private int initialX, initialY;
    private boolean isDragging;

    public FloatingBrowserView(Context context, WindowManager wm, WindowManager.LayoutParams lp, Runnable onClose) {
        super(context);
        this.windowManager = wm;
        this.params = lp;
        this.onCloseCallback = onClose;
        initView();
    }

    private void initView() {
        Context ctx = getContext();
        int surface = ThemeManager.getSurfaceColor(ctx);
        int cardBg = ThemeManager.getCardBackgroundColor(ctx);
        int border = ThemeManager.getCardBorderColor(ctx);
        int accent = ThemeManager.getAccentColor(ctx);
        int textPrimary = ThemeManager.getTextPrimary(ctx);
        int textSecondary = ThemeManager.getTextSecondary(ctx);

        setOrientation(VERTICAL);
        setPadding(dp(10), dp(8), dp(10), dp(8));

        // Translucent cyber-framed dark background
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(surface);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1.5f), accent);
        setBackground(bg);

        // Header Row (Title, Drag bar, Close)
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(6));

        TextView title = new TextView(ctx);
        title.setText("GAMING WEB HELPER");
        title.setTextColor(accent);
        title.setTextSize(11f);
        title.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.0f);
        header.addView(title, titleLp);

        TextView btnClose = new TextView(ctx);
        btnClose.setText("✕");
        btnClose.setTextColor(accent);
        btnClose.setTextSize(14f);
        btnClose.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        btnClose.setPadding(dp(6), dp(2), dp(4), dp(2));
        btnClose.setOnClickListener(v -> {
            if (onCloseCallback != null) onCloseCallback.run();
        });
        header.addView(btnClose);

        addView(header);

        // Quick Bookmark Shortcuts Row
        LinearLayout quickRow = new LinearLayout(ctx);
        quickRow.setOrientation(HORIZONTAL);
        quickRow.setPadding(0, 0, 0, dp(6));

        quickRow.addView(createQuickBtn("MLBB", "https://m.mobilelegends.com/en"));
        quickRow.addView(createQuickBtn("Wiki", "https://www.google.com"));
        quickRow.addView(createQuickBtn("YT", "https://m.youtube.com"));

        urlInput = new EditText(ctx);
        urlInput.setTextColor(textPrimary);
        urlInput.setHintTextColor(textSecondary);
        urlInput.setHint("URL…");
        urlInput.setTextSize(11f);
        urlInput.setTypeface(ThemeManager.getTypeface(ctx, Typeface.NORMAL));
        urlInput.setSingleLine(true);
        GradientDrawable urlBg = new GradientDrawable();
        urlBg.setColor(cardBg);
        urlBg.setCornerRadius(dp(6));
        urlBg.setStroke(dp(1), border);
        urlInput.setBackground(urlBg);
        urlInput.setPadding(dp(6), dp(4), dp(6), dp(4));

        LinearLayout.LayoutParams urlLp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.0f);
        urlLp.setMargins(dp(6), 0, dp(4), 0);
        quickRow.addView(urlInput, urlLp);

        TextView btnGo = createQuickBtn("GO", null);
        btnGo.setOnClickListener(v -> {
            String u = urlInput.getText() != null ? urlInput.getText().toString().trim() : "";
            if (!u.isEmpty()) {
                if (!u.startsWith("http://") && !u.startsWith("https://")) {
                    u = "https://" + u;
                }
                if (webView != null) webView.loadUrl(u);
            }
        });
        quickRow.addView(btnGo);

        addView(quickRow);

        // Embedded Hardware-Accelerated WebView
        webView = new WebView(getContext());
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        ws.setSupportZoom(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                if (urlInput != null && url != null) urlInput.setText(url);
            }
        });
        webView.setWebChromeClient(new WebChromeClient());

        DisplayMetrics dm = getResources().getDisplayMetrics();
        int webHeight = Math.min(dp(260), (int)(dm.heightPixels * 0.45f));
        LinearLayout.LayoutParams webLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, webHeight);
        addView(webView, webLp);

        // Default home page
        webView.loadUrl("https://www.google.com");

        // Dragging listener on Header
        final int touchSlop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        header.setOnTouchListener((v, event) -> {
            if (params == null) return false;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getRawX();
                    downY = event.getRawY();
                    initialX = params.x;
                    initialY = params.y;
                    isDragging = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    int dx = (int) (event.getRawX() - downX);
                    int dy = (int) (event.getRawY() - downY);
                    if (!isDragging && Math.hypot(dx, dy) > touchSlop) {
                        isDragging = true;
                    }
                    if (isDragging) {
                        DisplayMetrics m = getResources().getDisplayMetrics();
                        params.x = Math.max(0, Math.min(m.widthPixels - getWidth(), initialX + dx));
                        params.y = Math.max(0, Math.min(m.heightPixels - getHeight(), initialY + dy));
                        try {
                            windowManager.updateViewLayout(this, params);
                        } catch (Exception ignored) {}
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    return isDragging;
            }
            return false;
        });
    }

    private TextView createQuickBtn(String label, String urlToLoad) {
        Context ctx = getContext();
        int cardBg = ThemeManager.getCardBackgroundColor(ctx);
        int border = ThemeManager.getCardBorderColor(ctx);
        int accent = ThemeManager.getAccentColor(ctx);

        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(accent);
        tv.setTextSize(10f);
        tv.setTypeface(ThemeManager.getTypeface(ctx, Typeface.BOLD));
        tv.setPadding(dp(6), dp(3), dp(6), dp(3));

        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(cardBg);
        btnBg.setCornerRadius(dp(6));
        btnBg.setStroke(dp(1), border);
        tv.setBackground(btnBg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, dp(4), 0);
        tv.setLayoutParams(lp);

        if (urlToLoad != null) {
            tv.setOnClickListener(v -> {
                if (webView != null) webView.loadUrl(urlToLoad);
            });
        }
        return tv;
    }

    public void cleanup() {
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
