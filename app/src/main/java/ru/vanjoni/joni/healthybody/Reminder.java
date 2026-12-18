package ru.vanjoni.joni.healthybody;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.support.v4.app.NotificationCompat;
import java.util.Calendar;

public final class Reminder extends BroadcastReceiver {
    static final String CHANNEL = "workouts";
    private static final String DUE = "healthybody.DUE", LATER = "healthybody.LATER", AGAIN = "healthybody.AGAIN";
    private static final int NOTICE = 23;
    private static final int FLAGS = PendingIntent.FLAG_UPDATE_CURRENT |
            (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

    private static PendingIntent signal(Context c, String action) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, Reminder.class).setAction(action), FLAGS);
    }

    static void schedule(Context c, boolean reset) {
        SharedPreferences p = c.getSharedPreferences("workouts", 0);
        AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent due = signal(c, DUE);
        alarms.cancel(due);
        if (reset) {
            alarms.cancel(signal(c, AGAIN));
            manager(c).cancel(NOTICE);
        }
        long next = Week.next(Calendar.getInstance(), p.getInt("reminders", 0), p.getInt("minutes", 1080));
        if (next != 0) alarms.set(AlarmManager.RTC_WAKEUP, next, due);
    }

    static NotificationManager manager(Context c) {
        NotificationManager m = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26)
            m.createNotificationChannel(new NotificationChannel(CHANNEL, "Тренировки", NotificationManager.IMPORTANCE_DEFAULT));
        return m;
    }

    @Override public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        if (!AGAIN.equals(action) && !LATER.equals(action)) schedule(c, false);
        if (c.getSharedPreferences("workouts", 0).getInt("reminders", 0) == 0) return;
        if (LATER.equals(action)) {
            manager(c).cancel(NOTICE);
            AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            alarms.set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 1800000L, signal(c, AGAIN));
        } else if (DUE.equals(action) || AGAIN.equals(action)) {
            show(c);
        }
    }

    static void show(Context c) {
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, DaysActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP), FLAGS);
        Notification notification = new NotificationCompat.Builder(c)
                .setSmallIcon(R.drawable.ic_reminder).setContentTitle("Время тренировки")
                .setContentText("Откройте расписание и выберите занятие.")
                .setAutoCancel(true).setContentIntent(open)
                .addAction(R.drawable.ic_reminder, "Через 30 минут", signal(c, LATER)).build();
        if (Build.VERSION.SDK_INT >= 26)
            notification = Notification.Builder.recoverBuilder(c, notification).setChannelId(CHANNEL).build();
        manager(c).notify(NOTICE, notification);
    }
}
