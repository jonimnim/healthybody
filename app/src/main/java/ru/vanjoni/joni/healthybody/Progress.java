package ru.vanjoni.joni.healthybody;

import java.util.Calendar;

final class Progress {
    final long[] starts = new long[4];
    final int[] sets = new int[4], sessions = new int[4], repetitions = new int[4];

    Progress(Calendar now) {
        Calendar monday = (Calendar) now.clone();
        monday.set(Calendar.HOUR_OF_DAY, 0);
        monday.set(Calendar.MINUTE, 0);
        monday.set(Calendar.SECOND, 0);
        monday.set(Calendar.MILLISECOND, 0);
        monday.add(Calendar.DATE, -((monday.get(Calendar.DAY_OF_WEEK) + 5) % 7));
        for (int i = 3; i >= 0; i--) {
            starts[i] = monday.getTimeInMillis();
            monday.add(Calendar.DATE, -7);
        }
    }

    void add(Workout w) {
        for (int i = 3; i >= 0; i--) {
            if (w.finished < starts[i]) continue;
            sessions[i]++;
            sets[i] += w.total();
            for (int[] exercise : w.reps) for (int n : exercise) repetitions[i] += n;
            return;
        }
    }
}
