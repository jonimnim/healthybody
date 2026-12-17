precision mediump float;
varying mediump vec3 world, n, local;
uniform vec3 color, eye, head, body, elbow, knee;
uniform int kind;
uniform sampler2D face;

float shadow(vec2 distance, vec2 extent) {
    vec2 d = distance / extent;
    return exp(-dot(d,d));
}

void main() {
    if (kind == 4) {
        vec2 p = world.xz;
        float contact = shadow(vec2(abs(p.x)-48., p.y-10.),vec2(29.,41.));
        float shade = shadow(p-vec2(49.,-20.),vec2(117.,55.));
        vec3 floorColor = vec3(.64,.77,.91) - .14 * shade - .43 * contact;
        gl_FragColor = vec4(mix(floorColor, vec3(.58,.72,.86),smoothstep(80.,660.,length(p))),1.);
        return;
    }
    vec3 normal = normalize(n);
    if (kind == 0) {
        vec3 point = vec3(abs(world.x),world.yz);
        vec3 joint = point.y > body.y - 20. ? elbow : knee;
        vec3 offset = point - joint;
        offset.x *= sign(world.x);
        float blend = 1. - smoothstep(20.,40.,length(offset));
        normal = normalize(mix(normal, normalize(offset * vec3(1.,.35,1.)), blend * .86));
    }
    vec3 light = normalize(vec3(-.94,.76,.35));
    float diffuse = dot(normal, light);
    float wrap = smoothstep(-.8,.85,diffuse);
    float rim = pow(1.0-max(0.,dot(eye, normal)), 3.);
    vec3 result = color * mix(vec3(.56,.59,.69), vec3(1.02,1.01,1.0), wrap);
    float gloss = pow(max(0., dot(normal,normalize(light + eye))),kind == 3 ? 26. : 17.);
    result += vec3(.075,.09,.13) * rim + gloss * (kind == 3 ? .32 : .042);
    result *= .78 + .22 * smoothstep(0.,25.,world.y);
    if (kind != 1) {
        result *= .68 + .32 * smoothstep(61.,102.,distance(world,head));
        if (world.y < body.y + 55.)
            result *= .85 + .15 * smoothstep(42.,82.,distance(world, body));
    } else {
        // Project the face from the first illustration onto the front of the head.
        vec3 p = local;
        float u = .9703*p.x - .2419*p.z;
        float v = .996*p.y - .087*(.242*p.x+.970*p.z);
        vec2 uv = vec2(234.5 + 63.*u, 121.5 - 64.*v) / vec2(960.,538.);
        vec3 detail = texture2D(face, uv).rgb;
        float mask = smoothstep(.33,.56,p.z) * (1.-smoothstep(.85,.96,length(vec2(u,v))));
        result = mix(result,detail,mask);
    }
    gl_FragColor = vec4(result,1.);
}
