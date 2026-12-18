package ru.vanjoni.joni.healthybody;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.support.v7.app.AlertDialog;
import android.widget.*;
import org.json.JSONException;
import java.io.IOException;
import java.util.List;

public final class PlanActivity extends Screen {
    private SharedPreferences prefs;
    private Bundle saved;
    private Plan library;
    private Spinner goal, level, length;
    private final CheckBox[] days = new CheckBox[7], gear = new CheckBox[3];
    private final Workout[] draft = new Workout[7];
    private LinearLayout preview;
    private ScrollView scroll;
    private int mask, equipment;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        saved = state;
        title("Мой план");
        prefs = getSharedPreferences("workouts", 0);
        try {
            library = new Plan(getAssets());
        } catch (IOException | JSONException e) {
            Toast.makeText(this, R.string.error, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        LinearLayout form = column();
        scroll = scroll(form);
        body.addView(scroll, -1, -1);
        mask = prefs.getInt("week", 0);
        equipment = prefs.getInt("gear", 0);
        text(form, "Неделя тренировок", 25, NAVY, true);
        text(form, "Выберите дни и инвентарь. Время занятия зависит от темпа и отдыха.", 16, MUTED, false);
        goal = choice(form, "Цель", "goal", "Всё тело", "Акцент на верх тела", "Акцент на ноги и корпус");
        level = choice(form, "Опыт", "level", "Начинаю · 2 подхода", "Есть опыт · 3 подхода");
        length = choice(form, "Время на занятие", "length", "Около 15 минут", "Около 25 минут", "Около 40 минут");
        text(form, "Дни занятий", 20, NAVY, true);
        for (int i = 0; i < days.length; i++)
            days[i] = check(form, Week.NAMES[i], ((mask == 0 ? Week.CLASSIC : mask) & (1 << i)) != 0);
        text(form, "Кроме гантелей есть", 20, NAVY, true);
        String[] names = {"Скамья", "Перекладина", "Подставка"};
        for (int i = 0; i < gear.length; i++) gear[i] = check(form, names[i], (equipment & (1 << i)) != 0);
        action(form, "Составить план", true, v -> generate());
        action(form, "Вернуть исходное расписание", false, v -> {
            prefs.edit().remove("week").apply();
            finish();
        });
        preview = column();
        preview.setPadding(0, dp(18), 0, 0);
        form.addView(preview, -1, -2);
        if (state != null) {
            mask = state.getInt("mask");
            equipment = state.getInt("equipment");
            for (int i = 0; i < days.length; i++) days[i].setChecked((state.getInt("days") & (1 << i)) != 0);
            for (int i = 0; i < gear.length; i++) gear[i].setChecked((state.getInt("gear") & (1 << i)) != 0);
        }
        if (mask != 0) {
            try {
                for (int i = 0; i < 7; i++)
                    if ((mask & (1 << i)) != 0) draft[i] = Journal.decode(state == null ?
                            prefs.getString("plan" + (3 + i), "") : state.getString("draft" + i));
                showDraft();
            } catch (JSONException e) {
                text(preview, "Составьте план заново.", 16, MUTED, false);
            }
        }
        for (CheckBox day : days) day.setOnCheckedChangeListener((v, checked) -> preview.removeAllViews());
        for (CheckBox item : gear) item.setOnCheckedChangeListener((v, checked) -> preview.removeAllViews());
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (preview == null) return;
        out.putInt("mask", preview.getChildCount() == 0 ? 0 : mask);
        out.putInt("equipment", equipment);
        out.putInt("days", checked(days));
        out.putInt("gear", checked(gear));
        out.putInt("goal", goal.getSelectedItemPosition());
        out.putInt("level", level.getSelectedItemPosition());
        out.putInt("length", length.getSelectedItemPosition());
        for (int i = 0; i < draft.length; i++)
            if (draft[i] != null) out.putString("draft" + i, Journal.encode(draft[i]));
    }

    private Spinner choice(LinearLayout form, String label, String key, String... options) {
        text(form, label, 17, NAVY, true);
        Spinner field = new Spinner(this);
        field.setContentDescription(label);
        field.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, options));
        int selected = saved == null ? prefs.getInt(key, 0) : saved.getInt(key);
        field.setSelection(selected);
        field.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            int previous = selected;
            public void onNothingSelected(AdapterView<?> parent) {}
            public void onItemSelected(AdapterView<?> parent, android.view.View v, int pos, long id) {
                if (pos != previous) preview.removeAllViews();
                previous = pos;
            }
        });
        form.addView(field, -1, -2);
        field.setMinimumHeight(dp(48));
        return field;
    }

    static int checked(CheckBox[] items) {
        int bits = 0;
        for (int i = 0; i < items.length; i++) if (items[i].isChecked()) bits |= 1 << i;
        return bits;
    }

    private void generate() {
        mask = checked(days);
        if (mask == 0) {
            Toast.makeText(this, "Выберите хотя бы один день", Toast.LENGTH_SHORT).show();
            return;
        }
        equipment = checked(gear);
        int session = 0;
        int sets = level.getSelectedItemPosition() + 2;
        int size = new int[]{3, 4, 6}[length.getSelectedItemPosition()];
        for (int i = 0; i < 7; i++) {
            draft[i] = null;
            if ((mask & (1 << i)) == 0) continue;
            int[] counts = new int[size];
            java.util.Arrays.fill(counts, sets);
            Workout w = new Workout(i + 3, counts);
            w.ids = Week.select(goal.getSelectedItemPosition(), equipment, session++, size);
            draft[i] = w;
        }
        showDraft();
        scroll.post(() -> scroll.scrollTo(0, preview.getTop()));
    }

    private void showDraft() {
        preview.removeAllViews();
        text(preview, "План на неделю", 23, NAVY, true);
        text(preview, "Нажмите на упражнение для замены. Начатые занятия сохранят прежний состав. Напоминания настраиваются отдельно.", 16, MUTED, false);
        for (Workout w : draft) {
            if (w == null) continue;
            text(preview, dayName(w.day), 20, NAVY, true);
            for (int i = 0; i < w.ids.length; i++) {
                int index = i;
                Plan.Exercise e = library.exercises.get(w.ids[i]);
                action(preview, e.name() + " · " + w.reps[i].length + " × " + e.repetitions(), false,
                        v -> replace(w, index));
            }
        }
        action(preview, "Применить план", true, v -> {
            SharedPreferences.Editor edit = prefs.edit().putInt("week", mask).putInt("gear", equipment)
                    .putInt("goal", goal.getSelectedItemPosition()).putInt("level", level.getSelectedItemPosition())
                    .putInt("length", length.getSelectedItemPosition());
            for (Workout w : draft) if (w != null) edit.putString("plan" + w.day, Journal.encode(w));
            edit.apply();
            finish();
        });
    }

    private void replace(Workout w, int index) {
        List<Integer> options = Week.available(equipment);
        for (int id : w.ids) options.remove(Integer.valueOf(id));
        String[] names = new String[options.size()];
        for (int i = 0; i < names.length; i++) names[i] = library.exercises.get(options.get(i)).name();
        new AlertDialog.Builder(this).setTitle("Заменить упражнение")
                .setItems(names, (d, which) -> {
                    w.ids[index] = options.get(which);
                    showDraft();
                }).show();
    }
}
