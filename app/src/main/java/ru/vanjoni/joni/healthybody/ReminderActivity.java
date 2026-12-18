package ru.vanjoni.joni.healthybody;

import android.app.TimePickerDialog;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.widget.*;
import java.util.Locale;

public final class ReminderActivity extends Screen {
    private final CheckBox[] days = new CheckBox[7];
    private SharedPreferences prefs;
    private int minutes;
    private Button time;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        title("Напоминания");
        prefs = getSharedPreferences("workouts", 0);
        LinearLayout form = column();
        body.addView(scroll(form), -1, -1);
        int mask = prefs.getInt("reminders", 0);
        text(form, mask == 0 ? "Напоминания выключены" : "Еженедельное расписание", 23, NAVY, true);
        text(form, "Android может доставить уведомление позже выбранного времени. Из уведомления занятие можно отложить на 30 минут.", 16, MUTED, false);
        minutes = prefs.getInt("minutes", 1080);
        time = action(form, label(), false, v -> new TimePickerDialog(this, (picker, h, m) -> {
            minutes = h * 60 + m;
            time.setText(label());
        }, minutes / 60, minutes % 60, true).show());
        if (mask == 0) mask = prefs.getInt("week", Week.CLASSIC);
        for (int i = 0; i < days.length; i++) days[i] = check(form, Week.NAMES[i], (mask & (1 << i)) != 0);
        if (state != null) {
            minutes = state.getInt("minutes");
            time.setText(label());
            for (int i = 0; i < days.length; i++) days[i].setChecked((state.getInt("days") & (1 << i)) != 0);
        }
        action(form, "Сохранить расписание", true, v -> save());
        action(form, "Отключить напоминания", false, v -> applySchedule(0));
    }

    private String label() { return String.format(Locale.ROOT, "Время   %02d:%02d", minutes / 60, minutes % 60); }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("minutes", minutes);
        out.putInt("days", PlanActivity.checked(days));
        super.onSaveInstanceState(out);
    }

    private void save() {
        if (PlanActivity.checked(days) == 0) {
            Toast.makeText(this, "Выберите дни занятий", Toast.LENGTH_SHORT).show();
            return;
        }
        Reminder.manager(this);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 23);
            return;
        }
        if (Build.VERSION.SDK_INT >= 24 && (!Reminder.manager(this).areNotificationsEnabled()
                || Build.VERSION.SDK_INT >= 26 && Reminder.manager(this).getNotificationChannel(Reminder.CHANNEL).getImportance() == 0)) {
            blocked();
            return;
        }
        applySchedule(PlanActivity.checked(days));
    }

    private void blocked() {
        new android.support.v7.app.AlertDialog.Builder(this).setTitle("Уведомления отключены")
                .setMessage("Разрешите уведомления в настройках приложения и сохраните расписание ещё раз.")
                .setNegativeButton("Отмена", null).setPositiveButton("Настройки", (d, which) ->
                        startActivity(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:" + getPackageName())))).show();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != 23) return;
        if (results.length == 1 && results[0] == 0) save();
        else blocked();
    }

    private void applySchedule(int mask) {
        prefs.edit().putInt("reminders", mask).putInt("minutes", minutes).apply();
        Reminder.schedule(this, true);
        Toast.makeText(this, mask == 0 ? "Напоминания выключены" : "Расписание сохранено", Toast.LENGTH_SHORT).show();
        finish();
    }
}
