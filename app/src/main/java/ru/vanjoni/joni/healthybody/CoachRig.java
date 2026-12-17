package ru.vanjoni.joni.healthybody;

import android.content.res.AssetManager;
import android.opengl.Matrix;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import static android.opengl.GLES20.*;

/** Reads the packed, single-mesh GLB layout produced by scripts/mascot/build.py. */
final class CoachRig {
    private final ByteBuffer data;
    private final JSONArray views, accessors;
    private final int[] attributes = new int[5];
    private final int indices, count, frames, translation, joints;
    private final int[] rotations, parents;
    private final float[] bind, inverse, world, local = new float[16], quaternion = new float[4];
    final float[] palette;
    final float duration;
    private final int[] buffers = new int[2];

    CoachRig(AssetManager assets) throws IOException, JSONException {
        try (InputStream input = assets.open("coach.glb")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] chunk = new byte[16384];
            int length;
            while ((length = input.read(chunk)) != -1) out.write(chunk, 0, length);
            data = ByteBuffer.allocateDirect(out.size()).order(ByteOrder.LITTLE_ENDIAN);
            data.put(out.toByteArray()).rewind();
        }
        if (data.getInt(0) != 0x46546c67 || data.getInt(4) != 2 || data.getInt(8) != data.limit())
            throw new IOException("Invalid coach.glb");
        byte[] header = new byte[data.getInt(12)];
        data.position(20);
        data.get(header);
        JSONObject doc = new JSONObject(new String(header, "UTF-8"));
        views = doc.getJSONArray("bufferViews");
        accessors = doc.getJSONArray("accessors");
        JSONObject mesh = doc.getJSONArray("meshes").getJSONObject(0).getJSONArray("primitives").getJSONObject(0);
        String[] names = {"POSITION","NORMAL","COLOR_0","JOINTS_0","WEIGHTS_0"};
        for (int i=0; i<names.length; i++) attributes[i] = offset(mesh.getJSONObject("attributes").getInt(names[i]));
        int index = mesh.getInt("indices");
        count = accessors.getJSONObject(index).getInt("count");
        indices = offset(index);
        JSONObject skin = doc.getJSONArray("skins").getJSONObject(0);
        joints = skin.getJSONArray("joints").length();
        if (joints > 24) throw new IOException("Bone palette overflow");
        rotations = new int[joints];
        parents = new int[joints];
        parents[0] = -1;
        bind = new float[joints*3];
        palette = new float[joints*16];
        world = new float[palette.length];
        inverse = new float[palette.length];
        int ibm = offset(skin.getInt("inverseBindMatrices"));
        for (int i=0; i<inverse.length; i++) inverse[i] = data.getFloat(ibm + 4*i);
        JSONArray nodes = doc.getJSONArray("nodes");
        for (int i=0; i<joints; i++) {
            JSONObject node = nodes.getJSONObject(i);
            JSONArray children = node.optJSONArray("children");
            if (children != null)
                for (int j=0; j<children.length(); j++) parents[children.getInt(j)] = i;
            for (int k=0; k<3; k++) bind[3*i+k] = (float) node.getJSONArray("translation").getDouble(k);
        }
        JSONArray samplers = doc.getJSONArray("animations").getJSONObject(0).getJSONArray("samplers");
        JSONObject root = samplers.getJSONObject(0);
        translation = offset(root.getInt("output"));
        JSONObject timeline = accessors.getJSONObject(root.getInt("input"));
        frames = timeline.getInt("count");
        duration = (float) timeline.getJSONArray("max").getDouble(0);
        for (int i=0; i<joints; i++) rotations[i] = offset(samplers.getJSONObject(i+1).getInt("output"));
    }

    private int offset(int accessor) throws JSONException {
        int view = accessors.getJSONObject(accessor).getInt("bufferView");
        return 28 + data.getInt(12) + views.getJSONObject(view).getInt("byteOffset");
    }

    void upload() {
        glGenBuffers(2, buffers, 0);
        glBindBuffer(GL_ARRAY_BUFFER, buffers[0]);
        data.position(0);
        glBufferData(GL_ARRAY_BUFFER, indices, data, GL_STATIC_DRAW);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, buffers[1]);
        data.position(indices);
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, 2*count, data, GL_STATIC_DRAW);
        data.rewind();
    }

    void draw() {
        glBindBuffer(GL_ARRAY_BUFFER, buffers[0]);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, buffers[1]);
        for (int i=0; i<attributes.length; i++) {
            glEnableVertexAttribArray(i);
            glVertexAttribPointer(i, i<3 ? 3 : 4, i==3 ? GL_UNSIGNED_BYTE : GL_FLOAT, false, 0, attributes[i]);
        }
        glDrawElements(GL_TRIANGLES, count, GL_UNSIGNED_SHORT, 0);
    }

    private float sample(int address, int stride, float fraction) {
        float a = data.getFloat(address);
        return a + (data.getFloat(address + stride) - a) * fraction;
    }

    void pose(float seconds) {
        float frame = seconds * (frames-1) / duration;
        int k = Math.min((int) frame, frames-2);
        float fraction = frame-k;
        for (int i=0; i<joints; i++) {
            int m = i*16;
            float norm = 0;
            for (int j=0; j<4; j++) {
                float q = sample(rotations[i]+k*16+j*4,16,fraction);
                quaternion[j] = q;
                norm += q*q;
            }
            float x=quaternion[0], y=quaternion[1], z=quaternion[2], w=quaternion[3], s=2/norm;
            local[0]=1-s*(y*y+z*z); local[1]=s*(x*y+z*w); local[2]=s*(x*z-y*w);
            local[4]=s*(x*y-z*w); local[5]=1-s*(x*x+z*z); local[6]=s*(y*z+x*w);
            local[8]=s*(x*z+y*w); local[9]=s*(y*z-x*w); local[10]=1-s*(x*x+y*y);
            local[15]=1;
            for (int j=0; j<3; j++) local[12+j] = i==0 ?
                    sample(translation+12*k+4*j,12,fraction) : bind[i*3+j];
            if (parents[i]<0) System.arraycopy(local,0,world,m,16);
            else Matrix.multiplyMM(world,m,world,parents[i]*16,local,0);
            Matrix.multiplyMM(palette,m,world,m,inverse,m);
        }
    }
}
