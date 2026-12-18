precision mediump float;
varying mediump vec3 world, n, color, rest, head;
uniform vec3 eye;
uniform bool ground;

float shadow(vec2 distance, vec2 extent) {
    vec2 d = distance / extent;
    return exp(-dot(d,d));
}

void main() {
    if (ground) {
        vec2 p = world.xz;
        float contact = shadow(p-n.xz,vec2(.033,.046))*(1.-smoothstep(.0,.06,n.y))
                      + shadow(p-color.xz,vec2(.033,.046))*(1.-smoothstep(.0,.06,color.y));
        float shade = shadow(p-rest.xz-vec2(.04,-.024),vec2(.155,.085));
        shade += shadow(p-head.xz,vec2(.09,.12))*(1.-smoothstep(.065,.19,head.y));
        vec3 floorColor = vec3(.64,.77,.91) - .16 * shade - .44 * contact;
        gl_FragColor = vec4(mix(floorColor, vec3(.54,.68,.82),smoothstep(.055,.75,length(p))),1.);
        return;
    }
    vec3 normal = normalize(n);
    vec3 light = normalize(vec3(-.91,.78,.51));
    float diffuse = dot(normal, light);
    float wrap = smoothstep(-.86,.86,diffuse);
    float rim = pow(1.-clamp(dot(normal,normalize(eye)),0.,1.),3.);
    vec3 base = pow(color,vec3(.4545));
    vec3 result = base*mix(vec3(.55,.58,.69),vec3(1.01,1.,.99),wrap);
    float gloss = pow(max(0.,dot(normal,normalize(light+eye))),30.);
    result += vec3(.08,.1,.15)*rim + gloss*.06;
    if (rest.y < .345) {
        result *= .65+.35*smoothstep(.066,.118,distance(world,head));
        float arm = smoothstep(.042,.073,abs(rest.x))*(1.-smoothstep(.073,.086,abs(rest.x)));
        result *= 1.-.11*arm*shadow(vec2(rest.y-.275,rest.z),vec2(.042,.045));
    }
    result *= .78 + .22*smoothstep(0.,.03,world.y);
    gl_FragColor = vec4(result,1.);
}
