package ru.vanjoni.joni.healthybody;

import android.content.res.AssetManager;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.SystemClock;
import org.json.JSONException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;
import static android.opengl.GLES20.*;

final class ExerciseRenderer implements GLSurfaceView.Renderer {
    private final AssetManager assets;
    private final float[] camera = new float[16];
    private final FloatBuffer floor = ByteBuffer.allocateDirect(48).order(ByteOrder.nativeOrder()).asFloatBuffer();
    private CoachRig rig;
    private int bones, eye, projection, ground;
    private float aspect, seconds;
    private long last;
    private final int exercise;
    volatile float yaw, defaultAngle;
    volatile boolean paused, slow;

    ExerciseRenderer(AssetManager assets, int id) {
        this.assets = assets;
        exercise = id;
        floor.put(new float[]{-2,0,-2, 2,0,-2, -2,0,2, 2,0,2}).rewind();
    }

    private static int shader(int type, String source) {
        int shader = glCreateShader(type);
        glShaderSource(shader, source);
        glCompileShader(shader);
        int[] ok = new int[1];
        glGetShaderiv(shader, GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException(glGetShaderInfoLog(shader));
        return shader;
    }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        try {
            int program = glCreateProgram();
            glAttachShader(program, shader(GL_VERTEX_SHADER, Plan.read(assets, "coach.vert")));
            glAttachShader(program, shader(GL_FRAGMENT_SHADER, Plan.read(assets, "coach.frag")));
            String[] attributes = {"position","direction","albedo","joints","weights"};
            for (int i=0; i<attributes.length; i++) glBindAttribLocation(program,i,attributes[i]);
            glLinkProgram(program);
            int[] ok = new int[1];
            glGetProgramiv(program, GL_LINK_STATUS, ok, 0);
            if (ok[0] == 0) throw new IllegalStateException(glGetProgramInfoLog(program));
            glUseProgram(program);
            bones = glGetUniformLocation(program, "bones[0]");
            eye = glGetUniformLocation(program, "eye");
            projection = glGetUniformLocation(program, "camera");
            ground = glGetUniformLocation(program, "ground");
            if (rig == null) {
                rig = new CoachRig(assets, exercise);
                yaw = defaultAngle = rig.yaw;
            }
            rig.upload();
            glEnable(GL_DEPTH_TEST);
            glClearColor(.54f, .68f, .82f, 1);
        } catch (IOException | JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override public void onSurfaceChanged(GL10 gl, int width, int height) {
        aspect = (float) width / Math.max(1, height);
        glViewport(0, 0, width, height);
    }

    @Override public void onDrawFrame(GL10 gl) {
        long now = SystemClock.uptimeMillis();
        if (!paused && last != 0) seconds = (seconds + Math.min(80,now-last)/(slow ? 2000f : 1000f)) % rig.duration;
        last = now;
        float angle = yaw;
        float half = rig.half / Math.min(1f, aspect);
        Matrix.orthoM(camera, 0, -half*aspect, half*aspect, -half, half, -2, 2);
        Matrix.rotateM(camera, 0, rig.pitch, 1, 0, 0);
        Matrix.rotateM(camera, 0, -angle, 0, 1, 0);
        Matrix.translateM(camera, 0, 0, -rig.y, -rig.z);
        glUniformMatrix4fv(projection, 1, false, camera, 0);
        glUniform3f(eye, (float)Math.sin(Math.toRadians(angle)), (float)Math.tan(Math.toRadians(rig.pitch)), (float)Math.cos(Math.toRadians(angle)));
        rig.pose(seconds);
        glUniformMatrix4fv(bones,rig.palette.length/16,false,rig.palette,0);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        glUniform1i(ground,1);
        glBindBuffer(GL_ARRAY_BUFFER,0);
        glEnableVertexAttribArray(0);
        for (int i=1;i<5;i++) glDisableVertexAttribArray(i);
        glVertexAttribPointer(0,3,GL_FLOAT,false,0,floor);
        glDrawArrays(GL_TRIANGLE_STRIP,0,4);
        glUniform1i(ground,0);
        rig.draw();
    }
}
