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
        title(id == 0 ? "История и статистика" : "Итоги тренировки");
    }

    @Override protected void onResume() {
        super.onResume();
        if (body.getChildCount() > 1) body.removeViewAt(1);
        LinearLayout list = column();
        body.addView(scroll(list), -1, -1);
        try {
            if (id == 0) {
                Progress progress = new Progress(java.util.Calendar.getInstance());
                LinearLayout chart = new LinearLayout(this);
                chart.setOrientation(LinearLayout.VERTICAL);
                list.addView(chart, -1, -2);
                for (long key : journal.history()) {
                    Workout w = journal.entry(key);
                    if (w == null) continue;
                    progress.add(w);
                    action(list, date.format(new Date(key)) + "\n" + dayName(w.day)
                            + " · Подходов " + w.total(), false, v -> startActivity(
                                    new Intent(this, HistoryActivity.class).putExtra("entry", key)));
                }
                if (list.getChildCount() == 1) {
                    text(list, "Здесь появятся завершённые тренировки", 24, NAVY, true);
                    text(list, "Отметьте подходы и нажмите «Завершить тренировку», чтобы сохранить результат.", 17, MUTED, false);
                    action(list, "К тренировкам", true, v -> finish());
                } else {
                    showChart(chart, progress, 0);
                }
            } else {
                Workout w = journal.entry(id);
                if (w == null) { finish(); return; }
                Plan plan = new Plan(new Plan(getAssets()), w);
                details(list, plan, w);
            }
        } catch (IOException | JSONException e) {
            Toast.makeText(this, "Не удалось открыть историю", Toast.LENGTH_LONG).show();
        }
    }

    private void showChart(LinearLayout box, Progress progress, int metric) {
        box.removeAllViews();
        text(box, "Последние 4 недели", 23, NAVY, true);
        String[] names = {"Подходы", "Повторы", "Занятия"};
        int[][] series = {progress.sets, progress.repetitions, progress.sessions};
        int[] values = series[metric];
        int max = 1;
        for (int value : values) max = Math.max(max, value);
        LinearLayout choices = new LinearLayout(this);
        if (getResources().getConfiguration().fontScale > 1.2f) choices.setOrientation(LinearLayout.VERTICAL);
        box.addView(choices, -1, -2);
        for (int i = 0; i < names.length; i++) {
            int index = i;
            action(choices, names[i], index == metric, v -> showChart(box, progress, index)).setSelected(i == metric);
        }
        SimpleDateFormat shortDate = new SimpleDateFormat("d MMM", new Locale("ru"));
        for (int i = 0; i < values.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            box.addView(row, -1, -2);
            String label = shortDate.format(new Date(progress.starts[i]));
            text(row, label, 14, MUTED, false).setLayoutParams(new LinearLayout.LayoutParams(dp(68), -2));
            LinearLayout track = new LinearLayout(this);
            track.setBackgroundColor(ICE);
            track.setWeightSum(max);
            row.addView(track, new LinearLayout.LayoutParams(0, dp(12), 1));
            android.view.View bar = new android.view.View(this);
            bar.setBackgroundColor(BLUE);
            track.addView(bar, new LinearLayout.LayoutParams(0, -1, values[i]));
            text(row, "  " + values[i], 16, NAVY, true).setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        }
        text(box, "Указаны даты начала недель. Последняя неделя ещё идёт.", 14, MUTED, false);
        text(box, "Дневник", 22, NAVY, true);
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
