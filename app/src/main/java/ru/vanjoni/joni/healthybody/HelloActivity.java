package ru.vanjoni.joni.healthybody;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class HelloActivity extends Screen {
    private static final String FIRST_START = "APP_PREFERENCES_IS_FIRST_START";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        var prefs = getSharedPreferences("healthy_body_settings", MODE_PRIVATE);
        if (prefs.contains(FIRST_START)) {
            showDays();
            return;
        }
        addTitle();
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        TextView welcome = new TextView(this);
        welcome.setText(R.string.hello);
        welcome.setTextSize(36);
        welcome.setGravity(Gravity.CENTER);
        scroll.addView(welcome);
        Button next = new Button(this);
        next.setText(R.string.proceed);
        next.setOnClickListener(v -> {
            prefs.edit().putBoolean(FIRST_START, true).apply();
            showDays();
        });
        FrameLayout content = new FrameLayout(this);
        content.addView(scroll);
        content.addView(next, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        next.post(() -> scroll.setPadding(0, next.getHeight(), 0, next.getHeight()));
        body.addView(content, -1, -1);
    }

    private void showDays() {
        startActivity(new Intent(this, DaysActivity.class));
        finish();
    }
}
