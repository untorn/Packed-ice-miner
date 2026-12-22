#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>
// The background of the home page: columns of black ice over light, looked down on at an angle.
// Sampler0 holds the waves, top row first: height in red and green, glow in blue; the row under them holds the three colors.
// ColorModulator holds the target size and the clock, ModelOffset where the mouse is, from -1 to 1.
uniform sampler2D Sampler0;
layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;
#define TIME ColorModulator.z
#define LOOK ModelOffset.xy
#define SIZE ColorModulator.xy
#define WIDE (SIZE.x / SIZE.y)
const ivec2 CELLS = ivec2(160, 90);
vec3 DEEP, COOL, WARM;
vec3 cell(ivec2 at) {
    vec3 c = texelFetch(Sampler0, clamp(at, ivec2(0), CELLS - 1), 0).rgb;
    return vec3(((c.r * 256.0 + c.g) * 255.0 / 65535.0 - 0.5) * 8.0, c.b * 1.5, 0.0);
}
vec3 waves(vec2 uv) {
    vec2 p = vec2(uv.x, 1.0 - uv.y) * vec2(CELLS) - 0.5, start = floor(p), t = p - start;
    ivec2 at = ivec2(start);
    return mix(mix(cell(at), cell(at + ivec2(1, 0)), t.x), mix(cell(at + ivec2(0, 1)), cell(at + 1), t.x), t.y);
}
const float LOW = -2.2, HIGH = 2.4;
const vec2 HEX = vec2(1.0, 1.7320508);
float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}
float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + 1.0), f.x), f.y);
}
// The middle of the column that stands at p.
vec2 column(vec2 p) {
    vec2 a = round(p / HEX) * HEX, b = (round(p / HEX - 0.5) + 0.5) * HEX;
    return dot(p - a, p - a) < dot(p - b, p - b) ? a : b;
}
float hexagon(vec2 p) {
    p = abs(p);
    return max(p.x, dot(p, HEX * 0.5));
}
mat3 camera;
vec3 eye;
const float ZOOM = 1.75;
vec2 onScreen(vec3 p) {
    vec3 q = transpose(camera) * (p - eye);
    return vec2(q.x * ZOOM / q.z / WIDE, q.y * ZOOM / q.z) * 0.5 + 0.5;
}
// x: how high the column is; y: how much it glows.
vec2 lift(vec2 at) {
    vec2 p = at * 0.105;
    float swell = noise(p + vec2(TIME * 0.055, TIME * 0.031)) + 0.5 * noise(p * 2.1 - vec2(TIME * 0.047, -TIME * 0.062) + 7.3);
    vec3 wave = waves(onScreen(vec3(at, 0.0)));
    return vec2(2.3 * tanh(((swell - 0.75) * 4.2 + wave.x * 1.4 + (hash(at) - 0.5) * 0.45) / 2.3), clamp(wave.y, 0.0, 1.5));
}
vec3 sky(vec3 d) {
    float up = d.z * 0.5 + 0.5;
    vec3 c = mix(DEEP * 0.4, COOL * 0.55, smoothstep(0.35, 1.0, up));
    c += WARM * pow(max(dot(d, normalize(vec3(-0.55, 0.75, 0.42))), 0.0), 6.0) * 1.1;
    c += mix(COOL, vec3(1.0), 0.25) * pow(max(dot(d, normalize(vec3(0.5, 0.45, 0.75))), 0.0), 40.0) * 1.1;
    return c;
}
vec3 trace(vec2 screen, vec3 mouse) {
    vec3 ray = normalize(camera * vec3(screen, ZOOM));
    float t = (HIGH - eye.z) / ray.z;
    vec3 p = eye + ray * t;
    vec2 at = column(p.xy + ray.xy * 0.001);
    vec3 normal = vec3(0, 0, 1);
    vec2 info = vec2(0.0);
    float side = 0.0;
    for (int i = 0; i < 40; i++) {
        info = lift(at);
        if (p.z <= info.x - 1e-4) { side = 1.0; break; }
        // Where the ray leaves this column.
        vec2 q = p.xy - at;
        float leave = 1e5;
        vec2 away = vec2(0.0);
        for (int k = 0; k < 3; k++) {
            vec2 n = k == 0 ? vec2(1, 0) : k == 1 ? HEX * 0.5 : vec2(-0.5, HEX.y * 0.5);
            float d = dot(ray.xy, n), s = d < 0.0 ? -1.0 : 1.0, l = (0.5 - s * dot(q, n)) / max(abs(d), 1e-5);
            if (l < leave) { leave = l; away = n * s; }
        }
        float top = (info.x - p.z) / ray.z;
        if (top <= leave) { p += ray * top; break; }
        p += ray * leave;
        normal = vec3(-away, 0.0);
        at += away;
    }
    vec2 q = p.xy - at;
    float grain = hash(at + 11.7), edge = 0.5 - hexagon(q);
    float tone = smoothstep(-1.6, 1.7, info.x);
    vec3 glow = mix(COOL, WARM, smoothstep(0.2, 0.8, noise(at * 0.06 + TIME * 0.02 + 3.0)));
    float near = exp(-dot(p.xy - mouse.xy, p.xy - mouse.xy) * 0.10);
    vec3 color;
    // Light lies between the columns: the deeper, the brighter.
    float pit = smoothstep(0.9, -2.4, p.z);
    if (side > 0.5) {
        float depth = info.x - p.z, facing = dot(normal.xy, normalize(vec2(-0.5, -0.8)));
        color = DEEP * (0.25 + 0.5 * facing) + glow * (pit * pit * 3.4 + 0.10 * smoothstep(0.0, 1.2, depth) + (near * 0.9 + info.y * 1.3) * smoothstep(0.0, 1.6, depth));
        color += glow * exp(-depth * 30.0) * (0.10 + 0.55 * tone);
    } else {
        vec2 lean = (vec2(grain, hash(at + 4.1)) - 0.5) * 0.16;
        float bevel = smoothstep(0.10, 0.015, edge);
        normal = normalize(vec3(lean + normalize(q + 1e-4) * bevel * 0.9, 1.0));
        vec3 bounce = reflect(ray, normal);
        float rim = pow(1.0 - max(dot(-ray, normal), 0.0), 3.0);
        color = DEEP * (0.30 + 0.7 * tone) * (0.5 + grain) + glow * 0.05 * tone * tone;
        color += sky(bounce) * (0.10 + 1.5 * rim + 0.8 * bevel) * (0.25 + 1.0 * tone);
        color += glow * pit * pit * (0.16 + 1.3 * smoothstep(0.16, 0.0, edge));
        color += glow * info.y * (0.45 + 0.9 * smoothstep(0.30, 0.0, edge));
        vec3 l = mouse + vec3(0, 0, 2.2) - p;
        float d2 = dot(l, l);
        l = normalize(l);
        color += mix(glow, vec3(1.0), 0.25) * (max(dot(normal, l), 0.0) * 0.30 + pow(max(dot(bounce, l), 0.0), 18.0) * 1.1) * exp(-d2 * 0.075);
    }
    float far = smoothstep(17.0, 40.0, length(p - eye));
    return mix(color, DEEP * 0.30 + glow * 0.05, far);
}
vec3 render(vec2 pixel) {
    vec3 ahead = normalize(vec3(LOOK.x * 0.05, 0.70 + LOOK.y * 0.03, -0.72)), right = normalize(cross(ahead, vec3(0, 0, 1)));
    camera = mat3(right, cross(right, ahead), ahead);
    eye = vec3(LOOK.x * 0.5 + TIME * 0.06, TIME * 0.10, 12.5);
    vec2 middle = SIZE * 0.5;
    vec3 m = normalize(camera * vec3(LOOK * vec2(WIDE, 1.0), ZOOM));
    vec3 mouse = eye + m * (0.2 - eye.z) / m.z;
    vec3 sum = vec3(0.0);
    for (int i = 0; i < 2; i++) {
        vec2 shift = i == 0 ? vec2(0.25, -0.25) : vec2(-0.25, 0.25);
        vec3 c = trace((pixel + shift - middle) / middle.y, mouse);
        sum += c / (1.0 + 0.35 * dot(c, vec3(0.3, 0.6, 0.1)));
    }
    vec3 color = sum * 0.5;
    vec2 v = pixel / SIZE - 0.5;
    color *= 1.0 - dot(v, v) * 1.1;
    return pow(max(color, 0.0), vec3(0.78)) + (hash(pixel) - 0.5) / 255.0;
}
void main() {
    DEEP = texelFetch(Sampler0, ivec2(0, CELLS.y), 0).rgb;
    COOL = texelFetch(Sampler0, ivec2(1, CELLS.y), 0).rgb;
    WARM = texelFetch(Sampler0, ivec2(2, CELLS.y), 0).rgb;
    fragColor = vec4(render(gl_FragCoord.xy), 1.0);
}
