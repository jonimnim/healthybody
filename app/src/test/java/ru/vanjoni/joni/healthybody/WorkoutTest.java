package ru.vanjoni.joni.healthybody;

import org.junit.Test;
import static org.junit.Assert.*;

public class WorkoutTest {
    private final Workout w = new Workout(0, new int[]{3, 3, 3, 3, 3, 3});

    @Test public void restUsesDeadlineAndRejectsDuplicateTap() {
        w.record(12, 1000, 60);
        w.record(12, 1001, 60);
        assertEquals(1, w.total());
        assertEquals(60, w.remaining(1001));
        assertEquals(1, w.remaining(60999));
        assertEquals(0, w.remaining(61000));
        w.record(10, 61000, 60);
        assertEquals(2, w.count(0));
    }

    @Test public void editDoesNotRestartRestAndUndoReopensSet() {
        w.change(0, 0, 9, 1000, 30);
        assertEquals(30, w.remaining(1000));
        w.change(0, 0, 11, 9000, 30);
        assertEquals(22, w.remaining(9000));
        w.change(0, 0, 0, 9001, 30);
        assertEquals(0, w.remaining(9001));
        w.record(8, 9002, 0);
        assertEquals(8, w.reps[0][0]);
    }

    @Test public void wrapsAroundSkippedExercisesAndPreservesPartialResults() {
        w.record(5, 1000, 0);
        w.skipped[0] = true;
        w.page = 5;
        assertEquals(1, w.next());
        assertEquals(1, w.total());
        w.change(0, 1, 7, 2000, 0);
        assertEquals(0, w.next());
    }

    @Test public void lastSetEndsRestAndHistoryEditsNeverStartIt() {
        for (int i = 0; i < 6; i++) {
            w.page = i;
            for (int j = 0; j < 3; j++) w.record(12, (i * 3 + j) * 60000L, 60);
        }
        assertEquals(18, w.total());
        assertEquals(-1, w.next());
        assertEquals(0, w.restUntil);
        w.finished = 1234567;
        w.change(0, 0, 0, 2000000, 60);
        w.change(0, 0, 9, 2000001, 60);
        assertEquals(0, w.restUntil);
    }
}
