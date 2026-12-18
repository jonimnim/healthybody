package ru.vanjoni.joni.healthybody;

final class Workout {
    final int day;
    final int[][] reps;
    final boolean[] skipped;
    int[] ids;
    int page;
    long restUntil;
    long finished;

    Workout(int day, int[] sets) {
        this.day = day;
        ids = new int[sets.length];
        for (int i = 0; i < ids.length; i++) ids[i] = day * 6 + i;
        reps = new int[sets.length][];
        skipped = new boolean[sets.length];
        for (int i = 0; i < sets.length; i++) reps[i] = new int[sets[i]];
    }

    int count(int exercise) {
        int n = 0;
        for (int value : reps[exercise]) if (value > 0) n++;
        return n;
    }

    int total() {
        int n = 0;
        for (int i = 0; i < reps.length; i++) n += count(i);
        return n;
    }

    boolean hasProgress() {
        for (boolean skip : skipped) if (skip) return true;
        return page > 0 || total() > 0;
    }

    boolean done(int i) {
        return skipped[i] || count(i) == reps[i].length;
    }

    int next() {
        for (int step = 1; step <= reps.length; step++) {
            int i = (page + step) % reps.length;
            if (!done(i)) return i;
        }
        return -1;
    }

    void record(int value, long now, int seconds) {
        if (value <= 0 || done(page) || restUntil > now) return;
        for (int i = 0; i < reps[page].length; i++) {
            if (reps[page][i] == 0) {
                change(page, i, value, now, seconds);
                return;
            }
        }
    }

    void change(int exercise, int set, int value, long now, int seconds) {
        boolean added = reps[exercise][set] == 0 && value > 0;
        reps[exercise][set] = value;
        skipped[exercise] = false;
        if (finished != 0 || value == 0 || next() < 0) restUntil = 0;
        else if (added) restUntil = seconds == 0 ? 0 : now + seconds * 1000L;
    }

    int remaining(long now) {
        return (int) Math.max(0, (restUntil - now + 999) / 1000);
    }
}
