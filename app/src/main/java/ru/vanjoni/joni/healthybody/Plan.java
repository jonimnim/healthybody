package ru.vanjoni.joni.healthybody;

import android.content.res.AssetManager;
import android.graphics.drawable.Drawable;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;

import java.util.ArrayList;
import java.util.List;

final class Plan {
    static final String[] DAYS = {"1", "3", "5"};
    record Exercise(String name, String image, int sets, int repetitions) {
        Drawable illustration(AssetManager assets) throws IOException {
            try (InputStream input = assets.open(image)) {
                return Drawable.createFromStream(input, null);
            }
        }
    }

    final List<Exercise> exercises = new ArrayList<>();

    Plan(AssetManager assets) throws IOException, JSONException {
        for (int day = 0; day < DAYS.length; day++) load(assets, day);
    }

    Plan(Plan library, Workout w) {
        for (int i = 0; i < w.ids.length; i++) {
            Exercise source = library.exercises.get(w.ids[i]);
            exercises.add(new Exercise(source.name(), source.image(), w.reps[i].length, source.repetitions()));
        }
    }

    private void load(AssetManager assets, int day) throws IOException, JSONException {
        String folder = DAYS[day] + "/";
        JSONArray items = new JSONArray(read(assets, folder + "exercises.json"));
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            Exercise exercise = new Exercise(item.getString("d_name"), folder + item.getString("image_path"),
                    item.getInt("number_approaches"), item.getInt("number_repetitions"));
            exercises.add(exercise);
        }
    }

    static String read(AssetManager assets, String path) throws IOException {
        try (InputStream input = assets.open(path)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
            return new String(bytes.toByteArray(), "UTF-8");
        }
    }
}
