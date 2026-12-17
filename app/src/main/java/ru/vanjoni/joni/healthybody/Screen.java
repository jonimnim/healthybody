package ru.vanjoni.joni.healthybody;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.Toolbar;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.ScrollView;
import android.widget.ImageView;
import android.widget.EditText;
import android.support.v7.app.AlertDialog;
import java.io.IOException;

abstract class Screen extends AppCompatActivity {
    LinearLayout body;
    Journal journal;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        journal = new Journal(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackgroundColor(WHITE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(NAVY);
        if (android.os.Build.VERSION.SDK_INT >= 35) applyInsets(root);
        root.addView(body, -1, -1);
        setContentView(root);
    }

    @android.support.annotation.RequiresApi(35)
    private static void applyInsets(LinearLayout root) {
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            var bars = insets.getInsets(android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    void addTitle() {
        Toolbar bar = new Toolbar(new android.view.ContextThemeWrapper(this,
                android.support.v7.appcompat.R.style.ThemeOverlay_AppCompat_Dark_ActionBar));
        bar.setPopupTheme(android.support.v7.appcompat.R.style.ThemeOverlay_AppCompat_Light);
        bar.setTitle(R.string.app_name);
        bar.setBackgroundColor(NAVY);
        body.addView(bar, -1, -2);
        setSupportActionBar(bar);
    }

    static final int NAVY = 0xff102d50, BLUE = 0xff1754a5, WHITE = 0xffffffff;
    static final int MUTED = 0xff465e76, ICE = 0xffe6f0fc;
    final String dayName(int day) { return day >= 3 ? Week.NAMES[day - 3] : getResources().getStringArray(R.array.days)[day]; }
    final int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    android.widget.CheckBox check(LinearLayout box, String label, boolean checked) {
        var option = new android.support.v7.widget.AppCompatCheckBox(this);
        option.setText(label);
        option.setTextSize(17);
        option.setTextColor(NAVY);
        option.setMinHeight(dp(48));
        option.setChecked(checked);
        box.addView(option, -1, -2);
        return option;
    }

    void title(String name) {
        addTitle();
        getSupportActionBar().setTitle(name);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
    }

    @Override public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    LinearLayout column() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), dp(20));
        return box;
    }

    ScrollView scroll(LinearLayout box) {
        ScrollView scroll = new ScrollView(this);
        int width = getResources().getDisplayMetrics().widthPixels > dp(620) ? dp(620) : -1;
        scroll.addView(box, new android.widget.FrameLayout.LayoutParams(width, -2, Gravity.CENTER_HORIZONTAL));
        return scroll;
    }

    TextView text(LinearLayout box, String label, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        view.setPadding(0, dp(5), 0, dp(5));
        box.addView(view, -1, -2);
        return view;
    }

    void surface(View view, int color) {
        StateListDrawable background = new StateListDrawable();
        for (int state : new int[]{android.R.attr.state_pressed, android.R.attr.state_focused, 0}) {
            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(dp(10));
            shape.setColor(state == 0 ? color : (color == BLUE || color == NAVY) ? NAVY : 0xffc7dfff);
            if (state != 0) shape.setStroke(dp(2), (color == BLUE || color == NAVY) ? WHITE : BLUE);
            background.addState(state == 0 ? new int[0] : new int[]{state}, shape);
        }
        view.setBackgroundDrawable(background);
    }

    Button action(LinearLayout box, String label, boolean primary, View.OnClickListener listener) {
        var b = new android.support.v7.widget.AppCompatButton(this);
        b.setSupportAllCaps(false);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            b.setStateListAnimator(null);
            b.setElevation(0);
        }
        b.setText(label);
        b.setTextSize(primary ? 18 : 16);
        b.setTextColor(primary ? WHITE : BLUE);
        b.setOnClickListener(listener);
        surface(b, primary ? BLUE : ICE);
        b.setPadding(dp(6), dp(9), dp(6), dp(9));
        b.setMinimumHeight(dp(primary ? 56 : 48));
        b.setMinWidth(0);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        if (box.getOrientation() == LinearLayout.HORIZONTAL) {
            params.width = 0;
            params.weight = 1;
            if (box.getChildCount() != 0) params.leftMargin = dp(6);
        }
        box.addView(b, params);
        return b;
    }

    ImageView picture(Plan.Exercise exercise) {
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        try {
            image.setImageDrawable(exercise.illustration(getAssets()));
        } catch (IOException e) {
            image.setContentDescription(getString(R.string.error));
        }
        return image;
    }

    void sets(LinearLayout box, Workout w, int index, Runnable update) {
        LinearLayout row = new LinearLayout(this);
        box.addView(row, -1, -2);
        for (int j = 0; j < w.reps[index].length; j++) {
            int set = j;
            int value = w.reps[index][j];
            String label = value > 0 ? "✓ " + value : "№ " + (j + 1);
            Button button = action(row, label, false, v -> {
                EditText input = new EditText(this);
                input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
                input.setHint("От 1 до 999");
                if (value > 0) input.setText(String.valueOf(value));
                input.selectAll();
                AlertDialog.Builder builder = new AlertDialog.Builder(this)
                        .setTitle("Подход " + (set + 1) + " · повторы").setView(input)
                        .setPositiveButton("Сохранить", null)
                        .setNegativeButton("Отмена", null);
                if (value > 0) builder.setNeutralButton("Снять отметку", (d, which) -> {
                    w.change(index, set, 0, System.currentTimeMillis(), 0);
                    update.run();
                });
                AlertDialog dialog = builder.show();
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(save -> {
                    String number = input.getText().toString();
                    if (!number.matches("[1-9][0-9]{0,2}")) {
                        input.setError("Введите от 1 до 999");
                        return;
                    }
                    w.change(index, set, Integer.parseInt(number), System.currentTimeMillis(), journal.duration());
                    dialog.dismiss();
                    update.run();
                });
            });
            if (value > 0) {
                surface(button, NAVY);
                button.setTextColor(WHITE);
            }
            button.setContentDescription("Подход " + (set + 1) + (value > 0 ?
                    ", повторов " + value : ", не выполнен") + ". Изменить");
        }
    }
}
