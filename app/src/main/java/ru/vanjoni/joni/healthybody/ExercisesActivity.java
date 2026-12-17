package ru.vanjoni.joni.healthybody;

import android.graphics.Color;
import android.os.Bundle;
import android.text.method.ScrollingMovementMethod;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.support.v4.view.PagerAdapter;
import android.support.v4.view.ViewPager;
import org.json.JSONException;
import java.io.IOException;
import java.util.Random;

public final class ExercisesActivity extends Screen {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getLayoutInflater().inflate(R.layout.exercises, body, true);
        ViewPager pager = (ViewPager) findViewById(R.id.pager);
        try {
            Plan plan = new Plan(getAssets(), getIntent().getIntExtra("day", 0));
            pager.setAdapter(new Exercises(plan));
        } catch (IOException | JSONException e) {
            Toast.makeText(this, R.string.error, Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private final class Exercises extends PagerAdapter {
        private final Plan plan;
        private final int[] colors;

        Exercises(Plan plan) {
            this.plan = plan;
            colors = new int[getCount()];
            Random random = new Random();
            for (int i = 0; i < colors.length; i++) {
                colors[i] = Color.argb(40, random.nextInt(256), random.nextInt(256), random.nextInt(256));
            }
        }

        @Override public int getCount() { return plan.exercises.size(); }

        @Override public CharSequence getPageTitle(int position) {
            return getString(R.string.page, position + 1);
        }

        @Override public boolean isViewFromObject(View view, Object object) { return view == object; }

        @Override public Object instantiateItem(ViewGroup parent, int position) {
            View page = getLayoutInflater().inflate(R.layout.exercise, parent, false);
            Plan.Exercise exercise = plan.exercises.get(position);
            ImageView image = page.findViewById(R.id.picture);
            TextView description = page.findViewById(R.id.description);
            description.setText(getString(R.string.exercise, exercise.name(), exercise.sets(), exercise.repetitions()));
            description.setBackgroundColor(colors[position]);
            description.setMovementMethod(ScrollingMovementMethod.getInstance());
            try {
                image.setImageDrawable(exercise.illustration(getAssets()));
            } catch (IOException e) {
                image.setContentDescription(getString(R.string.error));
                if (android.os.Build.VERSION.SDK_INT >= 16) image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            }
            parent.addView(page);
            return page;
        }

        @Override public void destroyItem(ViewGroup parent, int position, Object object) {
            parent.removeView((View) object);
        }
    }
}
