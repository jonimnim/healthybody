package ru.vanjoni.joni.healthybody;

import org.junit.Test;
import java.util.Calendar;
import java.util.HashSet;
import java.util.TimeZone;
import static org.junit.Assert.*;

public class WeekTest {
    @Test public void allProfilesProduceDistinctAvailableExercises() {
        for (int gear = 0; gear < 8; gear++)
            for (int goal = 0; goal < 3; goal++)
                for (int day = 0; day < 7; day++) {
                    HashSet<Integer> ids = new HashSet<>();
                    for (int id : Week.select(goal, gear, day, 6)) {
                        assertTrue(Week.available(gear).contains(id));
                        assertTrue(ids.add(id));
                    }
                }
        assertFalse(Week.available(0).contains(14));
        assertFalse(Week.available(0).contains(1));
        assertFalse(Week.available(0).contains(16));
        assertFalse(Week.available(0).contains(9));
    }

    private Calendar monday() {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("Europe/Berlin"));
        c.clear();
        c.set(2026, Calendar.MARCH, 23, 18, 0);
        return c;
    }

    @Test public void sameMinuteRollsForwardKeepingLocalTimeAcrossDst() {
        Calendar c = monday();
        assertEquals(0, Week.next(c, 0, 0));
        assertEquals(c.getTimeInMillis() + 60000, Week.next(c, 1, 1081));
        Calendar expected = (Calendar) c.clone();
        expected.add(Calendar.DATE, 7);
        assertEquals(expected.getTimeInMillis(), Week.next(c, 1, 1080));
        expected.add(Calendar.DATE, -5);
        assertEquals(expected.getTimeInMillis(), Week.next(c, Week.CLASSIC, 1080));
    }

    @Test public void fridayReminderUsesLocal0630AfterTimeZoneChange() {
        Calendar now = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        now.clear();
        now.set(2026, Calendar.DECEMBER, 18, 0, 0);
        long midnightUtc = now.getTimeInMillis();
        now.setTimeZone(TimeZone.getTimeZone("Europe/Moscow"));
        assertEquals(midnightUtc + 210 * 60_000L, Week.next(now, Week.CLASSIC, 390));
        now.setTimeZone(TimeZone.getTimeZone("Asia/Yekaterinburg"));
        assertEquals(midnightUtc + 90 * 60_000L, Week.next(now, Week.CLASSIC, 390));
    }

    @Test public void lateFridayDeliveryAt0919SchedulesMondayMorning() {
        Calendar now = Calendar.getInstance(TimeZone.getTimeZone("Europe/Moscow"));
        now.clear();
        now.set(2026, Calendar.DECEMBER, 18, 9, 19);
        Calendar monday = (Calendar) now.clone();
        monday.set(2026, Calendar.DECEMBER, 21, 6, 30);
        assertEquals(monday.getTimeInMillis(), Week.next(now, Week.CLASSIC, 390));
    }

    @Test public void progressGroupsByLocalMondayAndIgnoresOldRecords() {
        Progress p = new Progress(monday());
        Workout w = new Workout(0, new int[]{3});
        w.record(11, 0, 0);
        w.finished = p.starts[0] - 1;
        p.add(w);
        w.finished = p.starts[3] - 1;
        p.add(w);
        w.finished++;
        w.record(9, 0, 0);
        p.add(w);
        assertArrayEquals(new int[]{0, 0, 1, 1}, p.sessions);
        assertArrayEquals(new int[]{0, 0, 1, 2}, p.sets);
        assertArrayEquals(new int[]{0, 0, 11, 20}, p.repetitions);
    }
}
