attribute vec3 position, direction;
uniform mat4 camera, model, normalMatrix;
varying mediump vec3 world, n, local;
void main() {
    vec4 point = model * vec4(position, 1.0);
    world = point.xyz;
    local = position;
    n = normalize((normalMatrix * vec4(direction, 0.0)).xyz);
    gl_Position = camera * point;
}
