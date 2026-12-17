package ru.vanjoni.joni.healthybody;

import android.content.Intent;
import android.os.Bundle;
import android.support.v7.app.AlertDialog;
import android.widget.LinearLayout;
import android.widget.Toast;
import org.json.JSONException;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class HistoryActivity extends Screen {
    private long id;
    private final SimpleDateFormat date = new SimpleDateFormat("d MMMM yyyy, HH:mm", new Locale("ru"));

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        id = getIntent().getLongExtra("entry", 0);
        title(id == 0 ? "История тренировок" : "Итоги тренировки");
    }

    @Override protected void onResume() {
        super.onResume();
        if (body.getChildCount() > 1) body.removeViewAt(1);
        LinearLayout list = column();
        body.addView(scroll(list), -1, -1);
        try {
            if (id == 0) {
                for (long key : journal.history()) {
                    Workout w = journal.entry(key);
                    if (w == null) continue;
                    action(list, date.format(new Date(key)) + "\n" + dayName(w.day)
                            + " · Подходов " + w.total(), false, v -> startActivity(
                                    new Intent(this, HistoryActivity.class).putExtra("entry", key)));
                }
                if (list.getChildCount() == 0) {
                    text(list, "Здесь появятся завершённые тренировки", 24, NAVY, true);
                    text(list, "Отметьте подходы и нажмите «Завершить тренировку», чтобы сохранить результат.", 17, MUTED, false);
                    action(list, "К тренировкам", true, v -> finish());
                }
            } else {
                Workout w = journal.entry(id);
                if (w == null) { finish(); return; }
                Plan plan = new Plan(getAssets(), w.day);
                details(list, plan, w);
            }
        } catch (IOException | JSONException e) {
            Toast.makeText(this, "Не удалось открыть историю", Toast.LENGTH_LONG).show();
        }
    }

    private void details(LinearLayout list, Plan plan, Workout w) {
        list.removeAllViews();
        text(list, dayName(w.day), 26, NAVY, true);
        text(list, date.format(new Date(id)) + " · Подходов " + w.total(), 16, MUTED, false);
        text(list, "Нажмите на подход, чтобы исправить число повторов.", 15, MUTED, false);
        for (int i = 0; i < w.reps.length; i++) {
            text(list, plan.exercises.get(i).name(), 18, NAVY, true).setPadding(0, dp(18), 0, 0);
            if (w.skipped[i]) text(list, "Пропущено", 15, MUTED, false);
            sets(list, w, i, () -> {
                journal.save(w);
                details(list, plan, w);
            });
        }
        action(list, "Удалить запись", false, v -> new AlertDialog.Builder(this)
                .setTitle("Удалить тренировку из истории?")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (d, which) -> {
                    journal.remove(w);
                    finish();
                }).show());
    }
}
