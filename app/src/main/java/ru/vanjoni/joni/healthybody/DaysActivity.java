package ru.vanjoni.joni.healthybody;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Html;
import android.view.Menu;
import android.view.Gravity;
import android.widget.ImageView;
import org.json.JSONException;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.support.v7.app.AlertDialog;
import java.io.IOException;

public final class DaysActivity extends Screen {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        addTitle();
    }

    @Override protected void onResume() {
        super.onResume();
        if (body.getChildCount() > 1) body.removeViewAt(1);
        LinearLayout list = column();
        body.addView(scroll(list), -1, -1);
        boolean stacked = getResources().getDisplayMetrics().widthPixels <
                dp(180) + 145 * getResources().getDisplayMetrics().scaledDensity;
        text(list, "Тренировки", stacked ? 24 : 30, NAVY, true);
        try {
            Plan library = new Plan(getAssets());
            int mask = getSharedPreferences("workouts", 0).getInt("week", 0);
            for (int i = 0; i < 10; i++) {
                boolean scheduled = i < 3 ? mask == 0 : (mask & (1 << (i - 3))) != 0;
                if (!scheduled && !journal.started(i)) continue;
                int day = i;
                Workout w = journal.active(day);
                Plan plan = new Plan(library, w);
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setFocusable(true);
                surface(row, WHITE);
                row.setPadding(0, dp(18), 0, dp(18));
                ImageView image = picture(plan.exercises.get(0));
                if (stacked) row.setOrientation(LinearLayout.VERTICAL);
                int width = dp(getResources().getDisplayMetrics().widthPixels < dp(360) ? 100 : 138);
                row.addView(image, stacked ? -1 : width, dp(stacked ? 132 : 100));
                LinearLayout label = column();
                label.setPadding(stacked ? 0 : dp(14), 0, 0, 0);
                text(label, dayName(day) + (scheduled ? "" : " · ранее"), 20, NAVY, true);
                int target = 0;
                for (Plan.Exercise exercise : plan.exercises) target += exercise.sets();
                text(label, w.total() == 0 ? "Упражнений: " + plan.exercises.size() :
                        "Подходы " + w.total() + " из " + target, 15, MUTED, false);
                text(label, w.hasProgress() ?
                        "Продолжить  →" : "Начать  →", 16, BLUE, true);
                if (stacked) row.addView(label, -1, -2);
                else row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
                row.setOnClickListener(v -> startActivity(
                        new Intent(this, ExercisesActivity.class).putExtra("day", day)));
                list.addView(row, -1, -2);
                android.view.View line = new android.view.View(this);
                line.setBackgroundColor(ICE);
                list.addView(line, -1, dp(1));
            }
        } catch (IOException | JSONException e) {
            Toast.makeText(this, R.string.error, Toast.LENGTH_LONG).show();
        }
        action(list, "Мой план", true, v -> startActivity(new Intent(this, PlanActivity.class)));
        action(list, "Напоминания", false, v -> startActivity(new Intent(this, ReminderActivity.class)));
        action(list, "История и статистика", false, v ->
                startActivity(new Intent(this, HistoryActivity.class)));
    }

    @Override public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(R.string.privacy).setOnMenuItemClickListener(item -> {
            showPrivacy();
            return true;
        });
        menu.add(R.string.about).setOnMenuItemClickListener(item -> {
            new AlertDialog.Builder(this).setTitle(R.string.about).setMessage(R.string.notice)
                    .setPositiveButton(android.R.string.ok, null).show();
            return true;
        });
        return true;
    }

    private void showPrivacy() {
        try {
            String html = Plan.read(getAssets(), "privacy.html");
            String content = html.substring(html.indexOf("<body>") + 6, html.indexOf("</body>"));
            new AlertDialog.Builder(this).setMessage(android.os.Build.VERSION.SDK_INT >= 24 ? Html.fromHtml(content, Html.FROM_HTML_MODE_COMPACT) : Html.fromHtml(content))
                    .setNeutralButton(R.string.website, (dialog, which) -> openPolicy())
                    .setPositiveButton(android.R.string.ok, null).show();
        } catch (IOException e) {
            openPolicy();
        }
    }

    private void openPolicy() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.privacy_url))));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.privacy_url, Toast.LENGTH_LONG).show();
        }
    }
}
