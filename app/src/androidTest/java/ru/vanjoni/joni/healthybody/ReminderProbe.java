package ru.vanjoni.joni.healthybody;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.os.Bundle;
import java.util.Calendar;

public final class ReminderProbe extends Instrumentation {
    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        Context context = getTargetContext();
        Bundle result = new Bundle();
        int minute = Integer.parseInt(args.getString("minute", "-1"));
        if (minute < 0 || minute >= 1440 || !Reminder.enabled(context) || !Reminder.canExact(context)) {
            result.putString("error", "Provide minute 0..1439 and enable notifications and exact alarms");
            finish(Activity.RESULT_CANCELED, result);
            return;
        }
        int days = Integer.parseInt(args.getString("days", "127"));
        if (days < 1 || days > 127) throw new IllegalArgumentException("Invalid weekday mask");
        long target = Week.next(Calendar.getInstance(), days, minute);
        Reminder.arm(context, Reminder.TEST, target);
        if (!context.getSharedPreferences("workouts", 0).edit().commit()) throw new AssertionError("Not persisted");
        result.putLong("target", target);
        finish(Activity.RESULT_OK, result);
    }
}
