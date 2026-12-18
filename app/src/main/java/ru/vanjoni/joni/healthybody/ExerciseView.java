package ru.vanjoni.joni.healthybody;

import android.content.Context;
import android.opengl.GLSurfaceView;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

final class ExerciseView extends GLSurfaceView {
    private final ExerciseRenderer scene;
    private float startX, startY, startAngle;
    private final int slop;
    private boolean rotating;

    ExerciseView(Context context, int id, String name) {
        super(context);
        setEGLContextClientVersion(2);
        setEGLConfigChooser(8, 8, 8, 0, 16, 0);
        scene = new ExerciseRenderer(context.getAssets(), id);
        setRenderer(scene);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        setContentDescription(name + ". Проведите по горизонтали для поворота.");
    }

    boolean togglePause() {
        scene.paused = !scene.paused;
        setRenderMode(scene.paused ? RENDERMODE_WHEN_DIRTY : RENDERMODE_CONTINUOUSLY);
        requestRender();
        return scene.paused;
    }

    void slow(boolean checked) { scene.slow = checked; }

    void angle(float degrees) {
        scene.yaw = degrees;
        requestRender();
    }

    @Override public boolean performClick() {
        super.performClick();
        angle(scene.defaultAngle);
        return true;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startX = event.getX();
                startY = event.getY();
                startAngle = scene.yaw;
                rotating = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = event.getX() - startX;
                if (!rotating && Math.abs(dx) > slop && Math.abs(dx) > Math.abs(event.getY() - startY)) {
                    rotating = true;
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (rotating) angle(Math.max(-100, Math.min(100, startAngle - dx * 180 / getWidth())));
                return true;
            case MotionEvent.ACTION_UP:
                if (!rotating && Math.abs(event.getY() - startY) < slop) performClick();
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }
}
