package com.rk.lavadashboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public class FloatingNotesView extends LinearLayout {
    private static final String PREFS = "lava_gamer_notes";
    private static final String KEY_NOTE_CONTENT = "note_content";

    private final WindowManager windowManager;
    private WindowManager.LayoutParams params;
    private final SharedPreferences prefs;
    private final Runnable onCloseCallback;

    private EditText editNotes;
    private float downX, downY;
    private int initialX, initialY;
    private boolean isDragging;

    public FloatingNotesView(Context context, WindowManager wm, WindowManager.LayoutParams lp, Runnable onClose) {
        super(context);
        this.windowManager = wm;
        this.params = lp;
        this.onCloseCallback = onClose;
        this.prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        initView();
    }

    private void initView() {
        setOrientation(VERTICAL);
        setPadding(dp(12), dp(10), dp(12), dp(10));

        // Dark Cyan Cyber Background
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF00D1520);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1.5f), 0xFF00E5FF);
        setBackground(bg);

        // Header Row (Title + Drag bar + Action Buttons)
        LinearLayout header = new LinearLayout(getContext());
        header.setOrientation(HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(8));

        TextView title = new TextView(getContext());
        title.setText("GAMER NOTES");
        title.setTextColor(0xFF00E5FF);
        title.setTextSize(11.5f);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.0f);
        header.addView(title, titleLp);

        TextView btnClear = new TextView(getContext());
        btnClear.setText("[ CLEAR ]");
        btnClear.setTextColor(0xFFFFB74D);
        btnClear.setTextSize(10f);
        btnClear.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        btnClear.setPadding(dp(6), dp(2), dp(10), dp(2));
        btnClear.setOnClickListener(v -> {
            if (editNotes != null) editNotes.setText("");
        });
        header.addView(btnClear);

        TextView btnClose = new TextView(getContext());
        btnClose.setText("[  ]");
        btnClose.setTextColor(0xFFFF5252);
        btnClose.setTextSize(12f);
        btnClose.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        btnClose.setPadding(dp(6), dp(2), dp(4), dp(2));
        btnClose.setOnClickListener(v -> {
            if (onCloseCallback != null) onCloseCallback.run();
        });
        header.addView(btnClose);

        addView(header);

        // Notes EditText
        editNotes = new EditText(getContext());
        editNotes.setTextColor(Color.WHITE);
        editNotes.setHintTextColor(0xFF78909C);
        editNotes.setHint("Write game strategy, ult timers, or codes...");
        editNotes.setTextSize(12f);
        editNotes.setTypeface(Typeface.MONOSPACE, Typeface.NORMAL);
        editNotes.setGravity(Gravity.TOP | Gravity.START);
        editNotes.setMinLines(5);
        editNotes.setMaxLines(9);

        GradientDrawable editBg = new GradientDrawable();
        editBg.setColor(0x80080C12);
        editBg.setCornerRadius(dp(8));
        editBg.setStroke(dp(1), 0x4000E5FF);
        editNotes.setBackground(editBg);
        editNotes.setPadding(dp(8), dp(8), dp(8), dp(8));

        // Restore saved note
        String saved = prefs.getString(KEY_NOTE_CONTENT, "");
        editNotes.setText(saved);
        if (saved != null && !saved.isEmpty()) {
            editNotes.setSelection(saved.length());
        }

        // Auto-save on change
        editNotes.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void afterTextChanged(Editable s) {
                prefs.edit().putString(KEY_NOTE_CONTENT, s != null ? s.toString() : "").apply();
            }
        });

        addView(editNotes);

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
                        DisplayMetrics dm = getResources().getDisplayMetrics();
                        params.x = Math.max(0, Math.min(dm.widthPixels - getWidth(), initialX + dx));
                        params.y = Math.max(0, Math.min(dm.heightPixels - getHeight(), initialY + dy));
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

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
