package ru.vanjoni.joni.healthybody;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.os.SystemClock;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;
import static android.opengl.GLES20.*;

final class SquatRenderer implements GLSurfaceView.Renderer {
    private static final int SKIN = 0xfff6f3fa, SHORTS = 0xff1260ab, RIM = 0xff194775;
    private static final int IRON = 0xff394a63, STEEL = 0xff7487a0;
    private static final int[] SIDES = {-1, 1};
    private final AssetManager assets;
    private final float[] camera = new float[16], model = new float[16], parent = new float[16];
    private final float[] inverse = new float[16], normal = new float[16];
    private final Mesh face = new Mesh(4);
    private final Mesh sphere = new Mesh(0), disk = new Mesh(1), torso = new Mesh(2), heart = new Mesh(3);
    private int program, transform, normals, tint, material, eye, projection, head, body, elbow, knee;
    private float aspect;
    private long last;
    private double phase;
    volatile float yaw = 14;
    volatile boolean paused, slow;

    SquatRenderer(AssetManager assets) { this.assets = assets; }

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
            program = glCreateProgram();
            glAttachShader(program, shader(GL_VERTEX_SHADER, Plan.read(assets, "squat.vert")));
            glAttachShader(program, shader(GL_FRAGMENT_SHADER, Plan.read(assets, "squat.frag")));
            glBindAttribLocation(program, 0, "position");
            glBindAttribLocation(program, 1, "direction");
            glLinkProgram(program);
            int[] ok = new int[1];
            glGetProgramiv(program, GL_LINK_STATUS, ok, 0);
            if (ok[0] == 0) throw new IllegalStateException(glGetProgramInfoLog(program));
            glUseProgram(program);
            transform = glGetUniformLocation(program, "model");
            normals = glGetUniformLocation(program, "normalMatrix");
            tint = glGetUniformLocation(program, "color");
            material = glGetUniformLocation(program, "kind");
            eye = glGetUniformLocation(program, "eye");
            projection = glGetUniformLocation(program, "camera");
            elbow = glGetUniformLocation(program, "elbow");
            knee = glGetUniformLocation(program, "knee");
            head = glGetUniformLocation(program, "head");
            body = glGetUniformLocation(program, "body");
            for (Mesh mesh : new Mesh[]{sphere, disk, torso, heart, face}) mesh.upload();
            glEnableVertexAttribArray(0);
            glEnableVertexAttribArray(1);
            glGenTextures(1, ok, 0);
            glBindTexture(GL_TEXTURE_2D, ok[0]);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
            try (InputStream input = assets.open("1/1.jpg")) {
                Bitmap bitmap = BitmapFactory.decodeStream(input);
                GLUtils.texImage2D(GL_TEXTURE_2D, 0, bitmap, 0);
                bitmap.recycle();
            }
            glEnable(GL_DEPTH_TEST);
            glClearColor(.58f, .72f, .86f, 1);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override public void onSurfaceChanged(GL10 gl, int width, int height) {
        aspect = (float) width / Math.max(1, height);
        glViewport(0, 0, width, height);
    }

    @Override public void onDrawFrame(GL10 gl) {
        long now = SystemClock.uptimeMillis();
        if (!paused && last != 0) phase += Math.min(50, now - last) * Math.PI * 2 / (slow ? 8000 : 4000);
        last = now;
        float depth = (float) ((1 - Math.cos(phase)) * .5);
        float angle = yaw;
        float half = Math.max(228, 176 / aspect);
        Matrix.orthoM(camera, 0, -half * aspect, half * aspect, -half, half, -1200, 1200);
        Matrix.rotateM(camera, 0, 5, 1, 0, 0);
        Matrix.rotateM(camera, 0, -angle, 0, 1, 0);
        Matrix.translateM(camera, 0, 0, -204, 0);
        glUniformMatrix4fv(projection, 1, false, camera, 0);
        glUniform3f(eye, sin(angle), .087f, cos(angle));
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        Matrix.setIdentityM(parent, 0);
        // A wide, thin disc forms the floor. The shader fades it into the blue backdrop.
        part(disk, 4, 0, 0, -1, 0, 1250, 1, 1250, 0, 0);
        float hipY = 137 - 57 * depth, hipZ = -56 * depth;
        float lean = 28 * depth;
        float sy = hipY + 105 * cos(lean), sz = hipZ + 105 * sin(lean);
        float hy = hipY + 139 * cos(lean) + 63, hz = hipZ + 139 * sin(lean) + 3;
        glUniform3f(head, 0, hy, hz);
        glUniform3f(body, 0, hipY + 63 * cos(lean), hipZ + 63 * sin(lean));
        glUniform3f(elbow, 88 + 10 * depth, sy - 53, sz - 10);
        for (int side : SIDES) leg(side, hipY, hipZ, depth);
        ball(SHORTS, 0, hipY + 7, hipZ - 2, 55, 26, 38);
        Matrix.translateM(parent, 0, 0, hipY, hipZ);
        Matrix.rotateM(parent, 0, lean, 1, 0, 0);
        part(torso, 0, SKIN, 0, 0, 0, 1, 1, 1, 0, 0);
        for (int side : SIDES) {
            for (int i = 0; i < 3; i++)
                ball(SKIN, side * 10, 37 + 10 * i, 29 + i, 13, 8, 7);
        }
        part(disk, 0, SHORTS, 0, 22, 0, 52, 9, 35, 0, 0);
        part(disk, 0, RIM, 0, 30, 0, 52, 2, 35, 0, 0);
        part(heart, 2, 0xffc53939, 29, 109, 38, 18, 17, 7, 0, 0);
        Matrix.setIdentityM(parent, 0);
        for (int side : SIDES) arm(side, sy, sz, depth);
        part(face, 1, SKIN, 0, hy, hz, 63, 64, 62, 4 * depth, 0);
    }

    private void leg(int side, float hipY, float hipZ, float depth) {
        float ankle = side * 48, hip = side * 30;
        // Intersect two fixed-length leg segments in the sagittal plane.
        float dy = hipY - 23;
        float distance = (float) Math.hypot(dy, hipZ);
        float reach = (float) Math.sqrt(58 * 58 - distance * distance / 4);
        float ky = (hipY + 23) / 2 - hipZ * reach / distance;
        float kz = hipZ / 2 + dy * reach / distance;
        float kx = side * (43 + 15 * depth);
        glUniform3f(knee, Math.abs(kx), ky, kz);
        ball(SKIN, ankle, 11, 10, 27, 13, 36);
        bone(SKIN, ankle, 18, 0, kx, ky, kz, 25, 16);
        ball(SKIN, kx, ky, kz, 23, 23, 23);
        bone(SKIN, kx, ky, kz, hip, hipY, hipZ, 29, 15);
        float cutX = hip * .45f + kx * .55f, cutY = hipY * .45f + ky * .55f, cutZ = hipZ * .45f + kz * .55f;
        bone(SHORTS, hip, hipY + 6, hipZ, cutX, cutY, cutZ, 31, 5);
    }

    private void arm(int side, float y, float z, float depth) {
        float x = side * 63, elbow = side * (88 + 10 * depth), hand = side * (104 + 15 * depth);
        float wy = y - 116 + 6 * depth;
        ball(SKIN, x, y, z, 27, 28, 29);
        bone(SKIN, x, y, z, elbow, y - 56, z - 10, 25, 16);
        ball(SKIN, elbow, y - 53, z - 10, 21, 22, 21);
        bone(SKIN, elbow, y - 51, z - 10, hand, wy, z + 6, 23, 15);
        ball(SKIN, hand, wy, z + 6, 20, 21, 20);
        for (int i = 0; i < 4; i++) ball(SKIN, hand - side * 10, wy - 8, z - 6 + i * 8, 11, 10, 5);
        part(disk, 3, STEEL, hand, wy, z + 6, 8, 36, 8, 90, 0);
        for (int end : SIDES) {
            float center = z + 6 + end * 32;
            part(disk, 3, IRON, hand, wy, center, 26, 10, 26, 90, 0);
            part(disk, 3, 0xff253347, hand, wy, center + end * 10, 19, 2, 19, 90, 0);
            part(disk, 3, 0xff46556b, hand, wy, center + end * 12, 12, 3, 12, 90, 0);
        }
    }

    private static float sin(float degrees) { return (float) Math.sin(Math.toRadians(degrees)); }
    private static float cos(float degrees) { return (float) Math.cos(Math.toRadians(degrees)); }

    private void ball(int color, float x, float y, float z, float w, float h, float d) {
        part(sphere, 0, color, x, y, z, w, h, d, 0, 0);
    }

    private void bone(int color, float x, float y, float z, float a, float b, float c, float radius, float extra) {
        float dx = a-x, dy = b-y, dz = c-z;
        float distance = (float) Math.sqrt(dx*dx + dy*dy + dz*dz);
        Matrix.setIdentityM(parent, 0);
        Matrix.translateM(parent, 0, (a+x)/2, (b+y)/2, (c+z)/2);
        Matrix.rotateM(parent, 0, (float) Math.toDegrees(Math.acos(dy/distance)), dz, 0, -dx);
        ball(color, 0, 0, 0, radius, distance/2 + extra, radius);
        Matrix.setIdentityM(parent, 0);
    }

    private void part(Mesh mesh, int kind, int color, float x, float y, float z,
                      float w, float h, float d, float pitch, float roll) {
        Matrix.translateM(model, 0, parent, 0, x, y, z);
        if (pitch != 0) Matrix.rotateM(model, 0, pitch, 1, 0, 0);
        if (roll != 0) Matrix.rotateM(model, 0, roll, 0, 0, 1);
        Matrix.scaleM(model, 0, w, h, d);
        Matrix.invertM(inverse, 0, model, 0);
        Matrix.transposeM(normal, 0, inverse, 0);
        glUniformMatrix4fv(transform, 1, false, model, 0);
        glUniformMatrix4fv(normals, 1, false, normal, 0);
        glUniform3f(tint, ((color >> 16) & 255)/255f, ((color >> 8) & 255)/255f, (color & 255)/255f);
        glUniform1i(material, kind);
        mesh.draw();
    }

    private static final class Mesh {
        private static final int COLS = 40;
        private static final float[][] TORSO = {
                {19, 42, 29}, {28, 50, 34}, {42, 51, 34}, {64, 54, 35},
                {82, 61, 40}, {98, 70, 44}, {112, 73, 43}, {122, 67, 39},
                {130, 53, 32}, {137, 30, 23}, {142, 12, 12}, {143, 0, 0}};
        private static final float[][] DISC = {
                {-1, 0, 0}, {-1, .84f, .84f}, {-.95f, .94f, .94f}, {-.77f, 1, 1},
                {.77f, 1, 1}, {.95f, .94f, .94f}, {1, .84f, .84f}, {1, 0, 0}};
        private final FloatBuffer vertices;
        private final int type;
        private int buffer;

        Mesh(int type) {
            this.type = type;
            int cols = type == 4 ? 112 : COLS;
            int rows = type == 4 ? 80 : type == 1 ? DISC.length - 1 : type == 2 ? TORSO.length - 1 : 22;
            vertices = ByteBuffer.allocateDirect(rows * (cols + 1) * 2 * 24)
                    .order(ByteOrder.nativeOrder()).asFloatBuffer();
            for (int row = 0; row < rows; row++) {
                for (int i = 0; i <= cols; i++) {
                    double a = 2 * Math.PI * i / cols;
                    vertex(a, row, rows);
                    vertex(a, row + 1, rows);
                }
            }
            vertices.flip();
        }

        private void vertex(double a, int j, int rows) {
            float x = (float) Math.sin(a), z = (float) Math.cos(a);
            if (type == 0 || type == 3 || type == 4) {
                double b = Math.PI * (j / (double) rows - .5);
                float y = (float) Math.sin(b), r = (float) Math.cos(b);
                if (type == 4) {
                    float px = x*r, pz = z*r;
                    float nose = bump(px + .06f, y - .035f, .17f, .12f);
                    float cheeks = bump(Math.abs(px) - .42f, y + .04f, .24f, .18f);
                    float relief = pz > 0 ? .19f * nose + .055f * cheeks : 0;
                    vertices.put(px).put(y).put(pz + relief).put(px).put(y).put(pz);
                } else if (type == 0) vertices.put(x*r).put(y).put(z*r).put(x*r).put(y).put(z*r);
                else {
                    float top = (13*z - 5*(float)Math.cos(2*a) - 2*(float)Math.cos(3*a) - (float)Math.cos(4*a))/16;
                    vertices.put(x*x*x*r).put(top*r).put(y).put(x*r).put(z*r).put(y);
                }
            } else {
                float[][] profile = type == 1 ? DISC : TORSO;
                float[] p = profile[j], before = profile[Math.max(0, j-1)], after = profile[Math.min(rows, j+1)];
                float dy = after[0] - before[0];
                float slope = (after[1]-before[1])*x*x + (after[2]-before[2])*z*z;
                vertices.put(x*p[1]).put(p[0]).put(z*p[2]).put(x*dy).put(-slope)
                        .put(z * dy * (p[2] == 0 ? 1 : p[1]/p[2]));
            }
        }

        private static float bump(float x, float y, float width, float height) {
            return (float) Math.exp(-x*x/(width*width) - y*y/(height*height));
        }

        void upload() {
            int[] id = new int[1];
            glGenBuffers(1, id, 0);
            buffer = id[0];
            glBindBuffer(GL_ARRAY_BUFFER, buffer);
            glBufferData(GL_ARRAY_BUFFER, vertices.limit()*4, vertices, GL_STATIC_DRAW);
        }

        void draw() {
            glBindBuffer(GL_ARRAY_BUFFER, buffer);
            glVertexAttribPointer(0, 3, GL_FLOAT, false, 24, 0);
            glVertexAttribPointer(1, 3, GL_FLOAT, false, 24, 12);
            glDrawArrays(GL_TRIANGLE_STRIP, 0, vertices.limit()/6);
        }
    }
}
