attribute vec3 position, direction, albedo;
attribute vec4 joints, weights;
uniform mat4 camera, bones[30];
uniform bool ground;
varying mediump vec3 world, n, color, rest, head;
void main() {
    head = (bones[2]*vec4(0.,.409,0.,1.)).xyz;
    rest = position;
    color = albedo;
    world = position;
    n = direction;
    if (ground) {
        n = (bones[5]*vec4(-.049,0.,.012,1.)).xyz;
        color = (bones[13]*vec4(.049,0.,.012,1.)).xyz;
        rest = (bones[0]*vec4(0.,.166,0.,1.)).xyz;
    } else {
        mat4 skin = bones[int(joints.x)]*weights.x + bones[int(joints.y)]*weights.y
                  + bones[int(joints.z)]*weights.z + bones[int(joints.w)]*weights.w;
        world = (skin * vec4(position,1.)).xyz;
        n = mat3(skin)*direction;
    }
    gl_Position = camera*vec4(world,1.);
}
