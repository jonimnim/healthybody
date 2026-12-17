package ru.vanjoni.joni.healthybody;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.Toolbar;
import android.support.v4.view.ViewCompat;

abstract class Screen extends AppCompatActivity {
    LinearLayout body;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackgroundColor(0xfffafafa);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xff303f9f);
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
        bar.setBackgroundColor(0xff3f51b5);
        ViewCompat.setElevation(bar, 4 * getResources().getDisplayMetrics().density);
        body.addView(bar, -1, -2);
        setSupportActionBar(bar);
    }
}
