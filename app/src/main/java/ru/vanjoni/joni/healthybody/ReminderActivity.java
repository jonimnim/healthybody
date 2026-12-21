package ru.vanjoni.joni.healthybody;

import android.app.TimePickerDialog;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.widget.*;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.*;

public final class ReminderActivity extends Screen {
    private final CheckBox[] days = new CheckBox[7];
    private SharedPreferences prefs;
    private int minutes;
    private Button time, access, cancelTest;
    private TextView warning;
    private TextView status, details, testStatus;
    private static final int SAVE = 23, CHECK = 24, TIMED = 25;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        title("Напоминания");
        prefs = getSharedPreferences("workouts", 0);
        LinearLayout form = column();
        body.addView(scroll(form), -1, -1);
        int mask = prefs.getInt("reminders", 0);
        status = text(form, "", 20, NAVY, true);
        details = text(form, "", 16, MUTED, false);
        action(form, "Проверить уведомление", false, v -> submit(CHECK));
        text(form, "Расписание", 22, NAVY, true);
        minutes = prefs.getInt("minutes", 1080);
        time = action(form, label(), false, v -> new TimePickerDialog(this, (picker, h, m) -> {
            minutes = h * 60 + m;
            time.setText(label());
        }, minutes / 60, minutes % 60, true).show());
        if (mask == 0) mask = prefs.getInt("week", Week.CLASSIC);
        for (int i = 0; i < days.length; i++) days[i] = check(form, Week.NAMES[i], (mask & (1 << i)) != 0);
        warning = text(form, "Без разрешения «Будильники и напоминания» уведомления могут приходить с задержкой.", 16, MUTED, false);
        access = action(form, "Разрешить точные напоминания", false, v -> requestExact());
        text(form, "Из уведомления можно отложить занятие на 30 минут.", 16, MUTED, false);
        if (state != null) {
            minutes = state.getInt("minutes");
            time.setText(label());
            for (int i = 0; i < days.length; i++) days[i].setChecked((state.getInt("days") & (1 << i)) != 0);
        }
        action(form, "Сохранить расписание", true, v -> submit(SAVE));
        action(form, "Отключить напоминания", false, v -> applySchedule(0));
        text(form, "Разовая проверка", 20, NAVY, true);
        testStatus = text(form, "", 16, MUTED, false);
        action(form, "Выбрать время проверки", false, v -> submit(TIMED));
        cancelTest = action(form, "Отменить проверку", false, v -> {
            Reminder.arm(this, Reminder.TEST, 0);
            refresh();
        });
    }

    private final SharedPreferences.OnSharedPreferenceChangeListener changes = (p, key) -> refresh();

    @Override protected void onResume() {
        super.onResume();
        prefs.registerOnSharedPreferenceChangeListener(changes);
        refresh();
    }

    @Override protected void onPause() {
        prefs.unregisterOnSharedPreferenceChangeListener(changes);
        super.onPause();
    }

    private String date(long at, boolean seconds) {
        return new SimpleDateFormat(seconds ? "dd.MM HH:mm:ss" : "EEE, d MMMM, HH:mm",
                new Locale("ru")).format(new Date(at));
    }

    private void refresh() {
        boolean allowed = Reminder.canExact(this);
        warning.setVisibility(allowed ? View.GONE : View.VISIBLE);
        access.setVisibility(allowed ? View.GONE : View.VISIBLE);
        long due = prefs.getLong(Reminder.DUE, 0);
        long snooze = prefs.getLong(Reminder.AGAIN, 0);
        if (snooze != 0) snooze = System.currentTimeMillis() + prefs.getLong("snoozeElapsed", 0)
                - android.os.SystemClock.elapsedRealtime();
        boolean later = snooze != 0 && (due == 0 || snooze < due);
        long next = later ? snooze : due;
        String key = later ? Reminder.AGAIN : Reminder.DUE;
        boolean precise = allowed && prefs.getBoolean(key + ".exact", false);
        status.setText(next == 0 ? "Напоминания выключены" :
                (later ? "Отложено до " : "Следующее напоминание\n") + date(next, false)
                        + (precise ? " · точно" : " · примерно"));
        String info = Reminder.enabled(this) ? "" : "Уведомления отключены в Android.\n";
        long actual = prefs.getLong("lastActual", 0);
        if (actual != 0) {
            String action = prefs.getString("lastAction", "");
            info += (Reminder.TEST.equals(action) ? "Проверка" : Reminder.AGAIN.equals(action) ? "Перенос" : "Напоминание")
                    + " на " + date(prefs.getLong("lastPlanned", 0), true)
                    + "\nСработало " + date(actual, true)
                    + (prefs.getBoolean("lastPosted", false) ? "" : "\nУведомление заблокировано");
        }
        details.setText(info.trim());
        details.setVisibility(info.isEmpty() ? View.GONE : View.VISIBLE);
        long test = prefs.getLong(Reminder.TEST, 0);
        testStatus.setText(test == 0 ? "Проверка не меняет расписание."
                : date(test, false) + (allowed && prefs.getBoolean(Reminder.TEST + ".exact", false) ? " · точно" : " · примерно"));
        cancelTest.setVisibility(test == 0 ? View.GONE : View.VISIBLE);
    }

    private String label() { return String.format(Locale.ROOT, "Время   %02d:%02d", minutes / 60, minutes % 60); }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("minutes", minutes);
        out.putInt("days", PlanActivity.checked(days));
        super.onSaveInstanceState(out);
    }

    private void submit(int operation) {
        if (operation == SAVE && PlanActivity.checked(days) == 0) {
            Toast.makeText(this, "Выберите дни занятий", Toast.LENGTH_SHORT).show();
            return;
        }
        Reminder.manager(this);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, operation);
            return;
        }
        if (!Reminder.enabled(this)) {
            blocked();
        } else if (operation == CHECK) {
            if (!Reminder.show(this, true)) blocked();
        } else if (operation == TIMED) {
            Calendar suggested = Calendar.getInstance();
            suggested.add(Calendar.MINUTE, 2);
            new TimePickerDialog(this, (picker, h, m) -> {
                long when = Week.next(Calendar.getInstance(), 127, h * 60 + m);
                Reminder.arm(this, Reminder.TEST, when);
                if (!Reminder.canExact(this)) explainDelay();
                refresh();
            }, suggested.get(Calendar.HOUR_OF_DAY), suggested.get(Calendar.MINUTE), true).show();
        } else {
            applySchedule(PlanActivity.checked(days));
        }
    }

    private void blocked() {
        new android.support.v7.app.AlertDialog.Builder(this).setTitle("Уведомления отключены")
                .setMessage("Разрешите уведомления в настройках приложения и повторите действие.")
                .setNegativeButton("Отмена", null).setPositiveButton("Настройки", (d, which) ->
                        startActivity(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:" + getPackageName())))).show();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != SAVE && code != CHECK && code != TIMED) return;
        if (results.length == 1 && results[0] == 0) submit(code);
        else blocked();
    }

    private void applySchedule(int mask) {
        prefs.edit().putInt("reminders", mask).putInt("minutes", minutes).remove("exact").apply();
        Reminder.schedule(this, true);
        if (mask == 0) Reminder.arm(this, Reminder.TEST, 0);
        if (mask != 0 && !Reminder.canExact(this)) {
            explainDelay();
            return;
        }
        Toast.makeText(this, mask == 0 ? "Напоминания выключены" : "Расписание сохранено", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void explainDelay() {
        new android.support.v7.app.AlertDialog.Builder(this)
                .setTitle("Напоминание сохранено")
                .setMessage("Android может задержать уведомление. Чтобы оно пришло вовремя, разрешите «Будильники и напоминания» в настройках.")
                .setNegativeButton("Позже", null)
                .setPositiveButton("Настройки", (dialog, which) -> requestExact()).show();
    }

    private void requestExact() {
        if (Build.VERSION.SDK_INT < 31) return;
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:" + getPackageName())));
        } catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(this, "Откройте «Будильники и напоминания» в настройках Android.", Toast.LENGTH_LONG).show();
        }
    }
}
