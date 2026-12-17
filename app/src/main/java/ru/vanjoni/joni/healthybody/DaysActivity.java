package ru.vanjoni.joni.healthybody;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Html;
import android.view.Menu;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.support.v7.app.AlertDialog;
import java.io.IOException;

public final class DaysActivity extends Screen {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        addTitle();
        String[] days = getResources().getStringArray(R.array.days);
        for (int i = 0; i < days.length; i++) {
            int day = i;
            Button button = new Button(this);
            button.setText(days[i]);
            button.setOnClickListener(v -> startActivity(
                    new Intent(this, ExercisesActivity.class).putExtra("day", day)));
            body.addView(button, new LinearLayout.LayoutParams(-1, 0, 1));
        }
    }

    @Override public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(R.string.privacy).setOnMenuItemClickListener(item -> {
            showPrivacy();
            return true;
        });
        menu.add(R.string.about).setOnMenuItemClickListener(item -> {
            new AlertDialog.Builder(this).setTitle(R.string.about).setMessage(R.string.notice)
                    .setPositiveButton(android.R.string.ok, null).show();
            return true;
        });
        return true;
    }

    private void showPrivacy() {
        try {
            String html = Plan.read(getAssets(), "privacy.html");
            String content = html.substring(html.indexOf("<body>") + 6, html.indexOf("</body>"));
            new AlertDialog.Builder(this).setMessage(android.os.Build.VERSION.SDK_INT >= 24 ? Html.fromHtml(content, Html.FROM_HTML_MODE_COMPACT) : Html.fromHtml(content))
                    .setNeutralButton(R.string.website, (dialog, which) -> openPolicy())
                    .setPositiveButton(android.R.string.ok, null).show();
        } catch (IOException e) {
            openPolicy();
        }
    }

    private void openPolicy() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.privacy_url))));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.privacy_url, Toast.LENGTH_LONG).show();
        }
    }
}
