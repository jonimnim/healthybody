package ru.vanjoni.joni.healthybody;

import android.content.Intent;
import android.os.Bundle;
import android.support.v4.view.PagerAdapter;
import android.support.v4.view.ViewPager;
import android.support.v7.app.AlertDialog;
import android.view.Gravity;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONException;
import java.io.IOException;
import java.util.Locale;

public final class ExercisesActivity extends Screen {
    private Plan plan;
    private Coach coach;
    private Workout workout;
    private ViewPager pager;
    private final Runnable tick = this::refreshTimer;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        int day = getIntent().getIntExtra("day", 0);
        try {
            workout = journal.active(day);
            plan = new Plan(new Plan(getAssets()), workout);
        } catch (IOException | JSONException e) {
            Toast.makeText(this, R.string.error, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        coach = new Coach(this);
        title(dayName(day));
        pager = new ViewPager(this);
        body.addView(pager, -1, -1);
        pager.setAdapter(new Exercises());
        pager.setCurrentItem(workout.page, false);
        pager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
            @Override public void onPageSelected(int position) {
                workout.page = position;
                journal.save(workout);
                announce();
            }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        if (pager != null) {
            if (workout.restUntil == 0 || workout.remaining(System.currentTimeMillis()) > 0) announce();
            refreshTimer();
        }
    }

    @Override protected void onPause() {
        body.removeCallbacks(tick);
        if (coach != null) coach.close();
        super.onPause();
    }

    @Override public boolean onCreateOptionsMenu(Menu menu) {
        var prefs = getSharedPreferences("workouts", 0);
        menu.add("Голосовые подсказки").setCheckable(true).setChecked(prefs.getBoolean("voice", false))
                .setOnMenuItemClickListener(item -> {
                    boolean enabled = !item.isChecked();
                    prefs.edit().putBoolean("voice", enabled).apply();
                    item.setChecked(enabled);
                    if (enabled) announce();
                    else coach.close();
                    return true;
                });
        menu.add("Длительность отдыха").setOnMenuItemClickListener(item -> {
            duration();
            return true;
        });
        menu.add("Сбросить тренировку").setOnMenuItemClickListener(item -> {
            new AlertDialog.Builder(this).setTitle("Сбросить прогресс за этот день?")
                    .setMessage("Записи в истории сохранятся.")
                    .setNegativeButton("Отмена", null)
                    .setPositiveButton("Сбросить", (d, which) -> {
                        journal.remove(workout);
                        finish();
                    }).show();
            return true;
        });
        return true;
    }

    private void announce() {
        int i = workout.page;
        int left = workout.remaining(System.currentTimeMillis());
        if (left > 0) coach.say("Отдых. Осталось секунд: " + left);
        else if (workout.next() < 0) coach.say("Все упражнения пройдены. Сохраните тренировку.");
        else if (workout.done(i)) coach.say("Дальше. " + plan.exercises.get(workout.next()).name());
        else coach.say(plan.exercises.get(i).name() + ". Подход " + (workout.count(i) + 1)
                + ". Повторов: " + plan.exercises.get(i).repetitions());
    }

    private void duration() {
        int[] seconds = {0, 30, 45, 60, 90, 120, 180};
        String[] names = {"Без таймера", "30 секунд", "45 секунд", "1 минута",
                "1 минута 30 секунд", "2 минуты", "3 минуты"};
        int selected = 0;
        for (int i = 0; i < seconds.length; i++) if (journal.duration() == seconds[i]) selected = i;
        new AlertDialog.Builder(this).setTitle("Отдых между подходами")
                .setSingleChoiceItems(names, selected, (dialog, index) -> {
                    journal.duration(seconds[index]);
                    long now = System.currentTimeMillis();
                    if (workout.remaining(now) > 0) workout.restUntil = now + seconds[index] * 1000L;
                    dialog.dismiss();
                    update();
                }).show();
    }

    private void refreshTimer() {
        body.removeCallbacks(tick);
        int left = workout.remaining(System.currentTimeMillis());
        if (left == 0) {
            if (workout.restUntil != 0) {
                workout.restUntil = 0;
                update();
            }
            return;
        }
        String label = clock(left);
        for (int i = 0; i < pager.getChildCount(); i++) {
            TextView time = pager.getChildAt(i).findViewWithTag("timer");
            if (time != null) time.setText(label);
        }
        body.postDelayed(tick, Math.max(50, workout.restUntil - System.currentTimeMillis() - (left - 1) * 1000L));
    }

    private String clock(int left) {
        return String.format(Locale.ROOT, "Отдых  %d:%02d", left / 60, left % 60);
    }

    private void update() {
        journal.save(workout);
        announce();
        for (int i = 0; i < pager.getChildCount(); i++) {
            ScrollView scroll = (ScrollView) pager.getChildAt(i);
            render((LinearLayout) scroll.getChildAt(0), (Integer) scroll.getTag());
        }
        refreshTimer();
    }

    private void advance() {
        int next = workout.next();
        if (next >= 0) pager.setCurrentItem(next);
    }

    private void complete() {
        new AlertDialog.Builder(this).setTitle("Завершить тренировку?")
                .setMessage("В историю попадут только отмеченные подходы. Всего подходов: " + workout.total() + ".")
                .setNegativeButton("Вернуться", null)
                .setPositiveButton("Сохранить", (d, which) -> {
                    journal.finish(workout);
                    startActivity(new Intent(this, HistoryActivity.class).putExtra("entry", workout.finished));
                    finish();
                }).show();
    }

    private void demonstrate(int id, String name) {
        LinearLayout content = column();
        ExerciseView demo = new ExerciseView(this, id, name);
        content.addView(demo, -1, Math.min(dp(330), getResources().getDisplayMetrics().heightPixels / 2));
        LinearLayout angles = new LinearLayout(this);
        content.addView(angles, -1, -2);
        action(angles, "Исходный вид", false, v -> demo.performClick());
        action(angles, "Сбоку", false, v -> demo.angle(90));
        action(content, "Пауза", true, v ->
                ((TextView) v).setText(demo.togglePause() ? "Продолжить" : "Пауза"));
        check(content, "Вдвое медленнее", false).setOnCheckedChangeListener((v, checked) -> demo.slow(checked));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(name)
                .setView(scroll(content)).setPositiveButton("К тренировке", null).show();
        if (android.os.Build.VERSION.SDK_INT < 26)
            dialog.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        dialog.setOnDismissListener(d -> demo.onPause());
    }

    private void render(LinearLayout box, int i) {
        Plan.Exercise exercise = plan.exercises.get(i);
        box.removeViews(1, box.getChildCount() - 1);
        LinearLayout nav = new LinearLayout(this);
        box.addView(nav, -1, -2);
        action(nav, "←", false, v -> pager.setCurrentItem(i - 1))
                .setContentDescription("Предыдущее упражнение");
        nav.getChildAt(0).setVisibility(i == 0 ? View.INVISIBLE : View.VISIBLE);
        TextView position = text(nav, (i + 1) + " из " + workout.reps.length, 16, MUTED, true);
        position.setGravity(Gravity.CENTER);
        position.setLayoutParams(new LinearLayout.LayoutParams(0, -1, 1));
        action(nav, "→", false, v -> pager.setCurrentItem(i + 1))
                .setContentDescription("Следующее упражнение");
        nav.getChildAt(2).setVisibility(i == workout.reps.length - 1 ? View.INVISIBLE : View.VISIBLE);
        for (int arrow : new int[]{0, 2}) {
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) nav.getChildAt(arrow).getLayoutParams();
            params.width = dp(54);
            params.weight = 0;
        }
        text(box, exercise.name(), 23, NAVY, true);
        String status = workout.skipped[i] ? "Пропущено" : "Подходы " + workout.count(i) + " из " + exercise.sets();
        text(box, status + "  ·  Цель " + exercise.repetitions() + " повторов", 16, MUTED, false);
        sets(box, workout, i, this::update);
        int left = workout.remaining(System.currentTimeMillis());
        if (left > 0) {
            TextView time = text(box, clock(left), 28, NAVY, true);
            time.setTag("timer");
            time.setGravity(Gravity.CENTER);
            LinearLayout row = new LinearLayout(this);
            if (getResources().getConfiguration().fontScale > 1.25f) row.setOrientation(LinearLayout.VERTICAL);
            box.addView(row, -1, -2);
            action(row, "+30 секунд", false, v -> {
                workout.restUntil += 30000;
                update();
            });
            action(row, "Пропустить отдых", true, v -> {
                workout.restUntil = 0;
                update();
            });
        } else if (!workout.done(i)) {
            action(box, "Отметить подход", true, v -> {
                if (workout.page != i) return;
                workout.record(exercise.repetitions(), System.currentTimeMillis(), journal.duration());
                update();
            });
        } else if (workout.next() >= 0) {
            action(box, "Дальше", true, v -> advance());
        }
        if (((android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE))
                .getDeviceConfigurationInfo().reqGlEsVersion >= 0x20000) action(box, "Показать движение", false, v -> demonstrate(workout.ids[i], exercise.name()));
        if (workout.total() > 0)
            action(box, "Завершить тренировку", workout.next() < 0, v -> complete());
        if (workout.count(i) < exercise.sets()) {
            action(box, workout.skipped[i] ? "Вернуть упражнение" : "Пропустить упражнение", false, v -> {
                workout.skipped[i] = !workout.skipped[i];
                if (workout.next() < 0) workout.restUntil = 0;
                update();
                if (workout.skipped[i]) advance();
            });
        }
    }

    private final class Exercises extends PagerAdapter {
        @Override public int getCount() { return plan.exercises.size(); }
        @Override public boolean isViewFromObject(View view, Object object) { return view == object; }

        @Override public Object instantiateItem(ViewGroup parent, int position) {
            LinearLayout box = column();
            int height = Math.min(dp(280), getResources().getDisplayMetrics().heightPixels / 3);
            box.addView(picture(plan.exercises.get(position)), -1, height);
            render(box, position);
            ScrollView scroll = scroll(box);
            scroll.setTag(position);
            parent.addView(scroll);
            return scroll;
        }

        @Override public void destroyItem(ViewGroup parent, int position, Object object) {
            parent.removeView((View) object);
        }
    }
}
