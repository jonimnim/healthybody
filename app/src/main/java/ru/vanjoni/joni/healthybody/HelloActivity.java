package ru.vanjoni.joni.healthybody;

import android.content.Intent;
import android.os.Bundle;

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
        var content = column();
        body.addView(scroll(content), -1, -1);
        var logo = new android.widget.ImageView(this);
        logo.setImageResource(R.drawable.icon);
        content.addView(logo, -1, dp(200));
        text(content, "Тренировки с гантелями", 30, NAVY, true);
        text(content, "Выберите день и следуйте рисункам. После каждого подхода отметьте повторы и отдохните по таймеру.", 18, MUTED, false);
        text(content, "Прогресс и история остаются на этом устройстве.", 16, MUTED, false);
        action(content, "Выбрать тренировку", true, v -> {
            prefs.edit().putBoolean(FIRST_START, true).apply();
            showDays();
        });
    }

    private void showDays() {
        startActivity(new Intent(this, DaysActivity.class));
        finish();
    }
}
