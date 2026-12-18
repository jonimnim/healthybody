package ru.vanjoni.joni.healthybody;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class Journal {
    private final SharedPreferences data;

    Journal(Context context) {
        data = context.getSharedPreferences("workouts", Context.MODE_PRIVATE);
    }

    int duration() {
        return data.getInt("duration", 60);
    }

    void duration(int seconds) {
        data.edit().putInt("duration", seconds).apply();
    }

    boolean started(int day) { return data.contains("day" + day); }

    Workout active(int day) throws JSONException {
        String saved = data.getString("day" + day, null);
        if (saved != null) return decode(saved);
        if (day >= 3) {
            String template = data.getString("plan" + day, null);
            if (template == null) throw new JSONException("Missing template");
            return decode(template);
        }
        return new Workout(day, new int[]{3, 3, 3, 3, 3, 3});
    }

    List<Long> history() {
        List<Long> ids = new ArrayList<>();
        for (String key : data.getAll().keySet()) {
            if (key.startsWith("log")) ids.add(Long.parseLong(key.substring(3)));
        }
        Collections.sort(ids, Collections.reverseOrder());
        return ids;
    }

    Workout entry(long id) throws JSONException {
        String saved = data.getString("log" + id, null);
        return saved == null ? null : decode(saved);
    }

    private String key(Workout w) {
        return w.finished == 0 ? "day" + w.day : "log" + w.finished;
    }

    void remove(Workout w) {
        data.edit().remove(key(w)).apply();
    }

    void save(Workout w) {
        data.edit().putString(key(w), encode(w)).apply();
    }

    void finish(Workout w) {
        String active = key(w);
        w.finished = System.currentTimeMillis();
        while (data.contains(key(w))) w.finished++;
        w.restUntil = 0;
        data.edit().remove(active).putString(key(w), encode(w)).apply();
    }

    static String encode(Workout w) {
        try {
            JSONArray exercises = new JSONArray();
            for (int i = 0; i < w.reps.length; i++) {
                JSONArray sets = new JSONArray();
                for (int value : w.reps[i]) sets.put(value);
                exercises.put(new JSONObject().put("id", w.ids[i]).put("sets", sets).put("skipped", w.skipped[i]));
            }
            return new JSONObject().put("day", w.day).put("page", w.page)
                    .put("rest", w.restUntil).put("finished", w.finished)
                    .put("exercises", exercises).toString();
        } catch (JSONException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    static Workout decode(String value) throws JSONException {
        JSONObject data = new JSONObject(value);
        JSONArray exercises = data.getJSONArray("exercises");
        int[] sizes = new int[exercises.length()];
        for (int i = 0; i < sizes.length; i++)
            sizes[i] = exercises.getJSONObject(i).getJSONArray("sets").length();
        Workout w = new Workout(data.getInt("day"), sizes);
        w.page = data.getInt("page");
        w.restUntil = data.getLong("rest");
        w.finished = data.getLong("finished");
        for (int i = 0; i < sizes.length; i++) {
            JSONObject item = exercises.getJSONObject(i);
            w.ids[i] = item.optInt("id", w.ids[i]);
            w.skipped[i] = item.getBoolean("skipped");
            for (int j = 0; j < sizes[i]; j++) w.reps[i][j] = item.getJSONArray("sets").getInt(j);
        }
        return w;
    }
}
