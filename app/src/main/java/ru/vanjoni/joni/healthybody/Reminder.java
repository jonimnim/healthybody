package ru.vanjoni.joni.healthybody;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.os.SystemClock;
import android.support.v4.app.NotificationCompat;
import java.util.Calendar;

public final class Reminder extends BroadcastReceiver {
    static final String CHANNEL = "workouts";
    static final String DUE = "healthybody.DUE", AGAIN = "healthybody.AGAIN", TEST = "healthybody.TEST";
    private static final String LATER = "healthybody.LATER";
    private static final int NOTICE = 23, PREVIEW = 24;
    private static final int FLAGS = PendingIntent.FLAG_UPDATE_CURRENT |
            (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

    private static PendingIntent signal(Context c, String action, int code, long when) {
        Intent intent = new Intent(c, Reminder.class).setAction(action).putExtra("when", when);
        return PendingIntent.getBroadcast(c, code, intent, FLAGS);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("workouts", 0);
    }

    private static AlarmManager alarms(Context c) {
        return (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    }

    static boolean canExact(Context c) {
        return Build.VERSION.SDK_INT < 31 || alarms(c).canScheduleExactAlarms();
    }

    static void schedule(Context c, boolean reset) {
        SharedPreferences p = prefs(c);
        if (reset) {
            arm(c, AGAIN, 0);
            manager(c).cancel(NOTICE);
        }
        long next = Week.next(Calendar.getInstance(), p.getInt("reminders", 0), p.getInt("minutes", 1080));
        arm(c, DUE, next);
    }

    static void arm(Context c, String action, long when) {
        long trigger = AGAIN.equals(action) ? SystemClock.elapsedRealtime() + 30 * 60_000L : when;
        arm(c, action, when, trigger);
    }

    private static void arm(Context c, String action, long when, long trigger) {
        AlarmManager alarms = alarms(c);
        PendingIntent normal = signal(c, action, 0, when);
        PendingIntent precise = signal(c, action, 1, when);
        alarms.cancel(normal);
        alarms.cancel(precise);
        SharedPreferences.Editor edit = prefs(c).edit().putLong(action, when);
        if (when == 0) {
            edit.apply();
            return;
        }
        boolean snooze = AGAIN.equals(action);
        int type = snooze ? AlarmManager.ELAPSED_REALTIME_WAKEUP : AlarmManager.RTC_WAKEUP;
        if (snooze) edit.putLong("snoozeElapsed", trigger);
        boolean preciseSet = false;
        if (Build.VERSION.SDK_INT >= 19 && canExact(c)) {
            try {
                if (Build.VERSION.SDK_INT >= 23) alarms.setExactAndAllowWhileIdle(type, trigger, precise);
                else alarms.setExact(type, trigger, precise);
                preciseSet = true;
            } catch (SecurityException revoked) {
                // Android can revoke exact alarm access between the check and the call.
            }
        }
        // Revocation removes exact alarms and stops the app without a callback.
        if (!preciseSet || Build.VERSION.SDK_INT >= 31) {
            long fallback = preciseSet ? trigger + 60_000L : trigger;
            if (Build.VERSION.SDK_INT >= 23) alarms.setAndAllowWhileIdle(type, fallback, normal);
            else alarms.set(type, fallback, normal);
        }
        edit.putBoolean(action + ".exact", preciseSet || Build.VERSION.SDK_INT < 19).apply();
    }

    static NotificationManager manager(Context c) {
        NotificationManager m = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26)
            m.createNotificationChannel(new NotificationChannel(CHANNEL, "Тренировки", NotificationManager.IMPORTANCE_DEFAULT));
        return m;
    }

    static boolean enabled(Context c) {
        NotificationManager m = manager(c);
        if (Build.VERSION.SDK_INT >= 24 && !m.areNotificationsEnabled()) return false;
        return Build.VERSION.SDK_INT < 26 || m.getNotificationChannel(CHANNEL).getImportance() != 0;
    }

    @Override public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        SharedPreferences p = prefs(c);
        if (LATER.equals(action)) {
            if (p.getInt("reminders", 0) == 0) return;
            manager(c).cancel(NOTICE);
            arm(c, AGAIN, System.currentTimeMillis() + 30 * 60_000L);
            return;
        }
        if (!DUE.equals(action) && !AGAIN.equals(action) && !TEST.equals(action)) {
            boolean boot = Intent.ACTION_BOOT_COMPLETED.equals(action);
            if (boot || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                    || AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED.equals(action)) {
                long test = p.getLong(TEST, 0);
                if (test > 0) arm(c, TEST, boot && test <= System.currentTimeMillis() ? 0 : test);
                long snooze = p.getLong(AGAIN, 0);
                if (boot) p.edit().remove(AGAIN).apply();
                else if (snooze > 0) arm(c, AGAIN, snooze, p.getLong("snoozeElapsed", 0));
            }
            schedule(c, false);
            return;
        }
        long actual = System.currentTimeMillis();
        long planned = intent.getLongExtra("when", 0);
        if (planned == 0 || p.getLong(action, 0) != planned) return;
        boolean test = TEST.equals(action);
        if (!test && p.getInt("reminders", 0) == 0) return;
        boolean posted = show(c, test);
        p.edit().putLong("lastPlanned", planned).putLong("lastActual", actual)
                .putBoolean("lastPosted", posted).putString("lastAction", action).apply();
        if (DUE.equals(action)) schedule(c, false);
        else arm(c, action, 0);
    }

    static boolean show(Context c, boolean test) {
        if (!enabled(c) || (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED)) return false;
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, test ? ReminderActivity.class : DaysActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP), FLAGS);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(c)
                .setSmallIcon(R.drawable.ic_reminder).setContentTitle(test ? "Проверка уведомлений" : "Время тренировки")
                .setContentText(test ? "Уведомления о тренировках работают." : "Откройте расписание и выберите занятие.")
                .setAutoCancel(true).setContentIntent(open);
        if (!test) builder.addAction(R.drawable.ic_reminder, "Через 30 минут", signal(c, LATER, 0, 0));
        Notification notification = builder.build();
        if (Build.VERSION.SDK_INT >= 26)
            notification = Notification.Builder.recoverBuilder(c, notification).setChannelId(CHANNEL).build();
        manager(c).notify(test ? PREVIEW : NOTICE, notification);
        return true;
    }
}
