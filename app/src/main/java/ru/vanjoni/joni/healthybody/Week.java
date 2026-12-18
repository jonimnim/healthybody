package ru.vanjoni.joni.healthybody;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

final class Week {
    static final String[] NAMES = {"Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье"};
    static final int CLASSIC = 21;
    static final int BENCH = 1, BAR = 2, STEP = 4;
    // IDs follow the original asset order, six exercises per file.
    private static final int[] EQUIPMENT = {0, BENCH, BENCH, 0, BENCH, 0,
            BENCH, 0, BENCH, STEP, 0, 0, 0, 0, BAR, 0, BENCH, 0};
    private static final int[][] ORDER = {
            {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17},
            {1, 2, 3, 4, 8, 10, 13, 14, 15, 16, 0, 5, 6, 7, 9, 11, 12, 17},
            {0, 6, 7, 9, 12, 5, 11, 17, 1, 2, 3, 4, 8, 10, 13, 14, 15, 16}
    };

    static List<Integer> available(int gear) {
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < EQUIPMENT.length; i++)
            if ((EQUIPMENT[i] & gear) == EQUIPMENT[i]) ids.add(i);
        return ids;
    }

    static int[] select(int goal, int gear, int session, int size) {
        int[] result = new int[size];
        int[] order = ORDER[goal];
        int start = goal == 0 ? session * 6 : session * 2 % (goal == 1 ? 10 : 8);
        int n = 0;
        for (int j = 0; j < order.length && n < size; j++) {
            int id = order[(start + j) % order.length];
            if ((EQUIPMENT[id] & gear) == EQUIPMENT[id]) result[n++] = id;
        }
        return result;
    }

    static long next(Calendar from, int mask, int minutes) {
        if (mask == 0) return 0;
        for (int i = 0; i <= 7; i++) {
            Calendar date = (Calendar) from.clone();
            date.add(Calendar.DAY_OF_MONTH, i);
            date.set(Calendar.HOUR_OF_DAY, minutes / 60);
            date.set(Calendar.MINUTE, minutes % 60);
            date.set(Calendar.SECOND, 0);
            date.set(Calendar.MILLISECOND, 0);
            int index = (date.get(Calendar.DAY_OF_WEEK) + 5) % 7;
            if ((mask & (1 << index)) != 0 && date.after(from)) return date.getTimeInMillis();
        }
        return 0;
    }
}
