#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>
// The frozen lake behind the home screen. Sampler0 holds the baked terrain: per column the ground height,
// then where the leaves above it end and start, in quarter blocks. ColorModulator holds the target size and the clock,
// ModelOffset where the camera leans, from -1 to 1.
uniform sampler2D Sampler0;
layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;
#define TIME ColorModulator.z
#define LOOK ModelOffset.xy
#define SIZE ColorModulator.xy
const vec3 MOON = normalize(vec3(0.245, 0.425, 0.92));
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
const vec2 HOUSE = vec2(16.0, 32.0);
vec3 column(vec2 c) {
    return texelFetch(Sampler0, ivec2(clamp(c + vec2(128, 8), 0.0, 255.0)), 0).rgb * 255.0 / vec3(4.0);
}
float ground(vec2 c) {
    return column(c).x;
}
vec3 aurora(vec3 d) {
    vec3 sum = vec3(0);
    if (d.y < 0.02) return sum;
    for (int i = 0; i < 9; i++) {
        float f = float(i);
        vec2 p = d.xz / (d.y + 0.13) * (1.0 + 0.038 * f);
        float x = p.x + 1.4 * noise(vec2(p.x * 0.55 + TIME * 0.015, p.y * 0.4)) + 0.35 * noise(vec2(p.y * 1.9, TIME * 0.03));
        float near = exp(-pow((p.y - 1.75 - 0.42 * sin(x * 1.7 + TIME * 0.02)) * 6.0, 2.0)) + 0.6 * exp(-pow((p.y - 2.75 - 0.6 * sin(x * 1.1 + 2.0 - TIME * 0.017)) * 4.0, 2.0));
        float ray = 0.25 + 1.9 * noise(vec2(x * 11.0, TIME * 0.10)) * noise(vec2(x * 2.3, 7.0 + TIME * 0.05));
        sum += near * ray * mix(vec3(0.08, 0.95, 0.62), vec3(0.42, 0.25, 0.95), f / 8.0) * (1.0 - f * 0.07);
    }
    return sum * 0.21 * smoothstep(0.04, 0.22, d.y);
}
vec3 sky(vec3 d) {
    float h = max(d.y, 0.0);
    vec3 c = mix(vec3(0.115, 0.205, 0.37), vec3(0.012, 0.024, 0.072), pow(min(h * 1.7, 1.0), 0.62));
    c += vec3(0.30, 0.20, 0.30) * 0.42 * exp(-h * 9.0) * smoothstep(-0.7, 0.8, d.x);
    float m = max(dot(d, MOON), 0.0);
    c += vec3(0.34, 0.48, 0.72) * (0.32 * pow(m, 12.0) + 0.5 * pow(m, 220.0));
    c += vec3(0.95, 0.97, 1.0) * smoothstep(0.99962, 0.99972, m);
    vec2 s = d.xz / (d.y + 0.35) * 120.0;
    float star = hash(floor(s));
    vec2 o = fract(s) - 0.5;
    c += step(0.9955, star) * smoothstep(0.28, 0.0, length(o)) * (0.55 + 0.45 * sin(TIME * 1.3 + star * 900.0)) * smoothstep(0.03, 0.35, d.y);
    return c + aurora(d);
}
// Lanterns on the shore; the second is the light from the cabin's windows.
const vec2 LAMPS[4] = vec2[](vec2(-8.0, 26.0), vec2(16.0, 27.2), vec2(12.0, 28.0), vec2(-5.0, 47.0));
vec3 lamp(int i) {
    return vec3(LAMPS[i].x + 0.5, i == 1 ? 4.6 : ground(LAMPS[i]) + 0.45, LAMPS[i].y + 0.5);
}
vec3 lamplight(vec3 p, vec3 n) {
    float sum = 0.0;
    for (int i = 0; i < 4; i++) {
        vec3 to = lamp(i) - p;
        float d = dot(to, to);
        sum += (0.35 + 0.65 * max(dot(n, to / sqrt(d)), 0.0)) / (1.0 + d * 0.22) * (0.93 + 0.07 * sin(TIME * 5.0 + float(i) * 2.0));
    }
    return vec3(1.0, 0.47, 0.13) * sum * 2.3;
}
// Light that spreads in the cold air around each lantern, seen along the ray.
vec3 halo(vec3 o, vec3 d, float far) {
    vec3 sum = vec3(0);
    for (int i = 0; i < 4; i++) {
        vec3 to = lamp(i) - o;
        float along = dot(to, d);
        if (along > far + 1.5) continue;
        vec3 off = to - d * along;
        float r = dot(off, off);
        sum += vec3(1.0, 0.42, 0.10) * (0.035 / (0.12 + r * 0.5) + 0.03 / (1.0 + r * 0.05));
        if (i != 1) sum += vec3(1.0, 0.74, 0.40) * 2.0 * smoothstep(0.10, 0.045, r);
    }
    return sum;
}
struct Hit { float t; vec3 n; float kind; vec2 cell; float h; };
// Walks the ray from column to column.
Hit march(vec3 o, vec3 d, int steps) {
    Hit hit = Hit(-1.0, vec3(0), 0.0, vec2(0), 0.0);
    vec2 c = floor(o.xz), s = sign(d.xz), inv = 1.0 / max(abs(d.xz), vec2(1e-5));
    vec2 next = (s * (c - o.xz) + 0.5 + 0.5 * s) * inv;
    float t = 0.0;
    vec3 side = vec3(0);
    for (int i = 0; i < steps; i++) {
        float leave = min(next.x, next.y);
        float y0 = o.y + d.y * t, y1 = o.y + d.y * leave;
        if (d.y > 0.0 && y0 > 52.0) break;
        vec3 info = column(c);
        float h = info.x;
        vec2 leaf = info.yz;
        float low = min(y0, y1);
        if (low <= h) {
            hit.kind = h > 0.0 ? 1.0 : 2.0;
            if (y0 <= h && t > 0.0) { hit.t = t; hit.n = side; }
            else { hit.t = (h - o.y) / d.y; hit.n = vec3(0, 1, 0); }
            hit.cell = c; hit.h = h;
            return hit;
        }
        if (leaf.x > 0.0 && low < leaf.x && max(y0, y1) > leaf.y) {
            hit.kind = 3.0;
            if (y0 < leaf.x && y0 > leaf.y) { hit.t = t; hit.n = side; }
            else if (y0 >= leaf.x) { hit.t = (leaf.x - o.y) / d.y; hit.n = vec3(0, 1, 0); }
            else { hit.t = (leaf.y - o.y) / d.y; hit.n = vec3(0, -1, 0); }
            hit.cell = c; hit.h = leaf.x;
            return hit;
        }
        t = leave;
        if (next.x < next.y) { next.x += inv.x; c.x += s.x; side = vec3(-s.x, 0, 0); }
        else { next.y += inv.y; c.y += s.y; side = vec3(0, 0, -s.y); }
    }
    return hit;
}
vec3 shade(vec3 o, vec3 d, Hit hit) {
    vec3 p = o + d * hit.t;
    vec3 n = hit.n;
    vec2 face = abs(n.y) > 0.5 ? p.xz : abs(n.x) > 0.5 ? p.zy : p.xy;
    float fine = smoothstep(70.0, 18.0, hit.t);
    float pixel = mix(0.5, hash(floor(face * 16.0 + 0.01) + hit.cell * 31.0), fine);
    float depth = hit.h - p.y;
    vec3 snow = vec3(0.68, 0.79, 0.95), rock = vec3(0.13, 0.17, 0.26), ice = vec3(0.24, 0.45, 0.80);
    vec2 inside = abs(hit.cell - HOUSE);
    bool house = max(inside.x, inside.y) < 3.5 && hit.kind < 2.0;
    vec3 base;
    if (house && n.y < 0.5) {
        float up = p.y - 3.0;
        vec2 board = vec2(face.x, up);
        base = mix(vec3(0.16, 0.095, 0.065), vec3(0.25, 0.155, 0.10), step(0.12, fract(board.y * 2.0)) * (0.7 + 0.3 * pixel));
        if (depth < 0.45) base = snow;
        else if (depth < 0.8) base *= 0.5;
        float across = n.z < -0.5 ? abs(p.x - HOUSE.x - 0.5) : abs(p.z - HOUSE.y - 0.5);
        bool pane = up > 1.0 && up < 2.1 && abs(across - 1.75) < 0.62;
        bool door = n.z < -0.5 && across < 0.55 && up < 2.0;
        if (pane) {
            float bar = step(0.07, abs(across - 1.75)) * step(0.06, abs(up - 1.55));
            return mix(vec3(0.12, 0.05, 0.02), vec3(2.6, 1.25, 0.42) * (0.75 + 0.35 * noise(face * 2.0 + TIME * 0.4)), bar);
        }
        if (door) base = vec3(0.09, 0.05, 0.035) * (0.8 + 0.4 * step(0.5, fract(across * 4.0)));
    } else if (hit.kind > 2.5) base = mix(vec3(0.030, 0.085, 0.090), snow, n.y > 0.5 ? 0.80 : 0.55 * step(depth, 0.18 + 0.25 * pixel));
    else base = n.y > 0.5 || depth < 0.24 + 0.14 * pixel ? snow : mix(rock, ice, smoothstep(0.42, 0.58, noise(hit.cell * 0.16 + p.y * 0.21) + 0.25 * (hash(hit.cell + floor(p.y)) - 0.5)));
    base *= 0.92 + 0.14 * pixel;
    float corner = 1.0;
    if (n.y > 0.5 && hit.kind < 2.0 && hit.t < 60.0) {
        vec2 f = fract(p.xz);
        corner -= 0.30 * smoothstep(0.55, 0.0, f.x) * step(hit.h + 0.5, ground(hit.cell - vec2(1, 0)));
        corner -= 0.30 * smoothstep(0.45, 1.0, f.x) * step(hit.h + 0.5, ground(hit.cell + vec2(1, 0)));
        corner -= 0.30 * smoothstep(0.45, 1.0, f.y) * step(hit.h + 0.5, ground(hit.cell + vec2(0, 1)));
    }
    float moon = max(dot(n, MOON), 0.0);
    vec3 light = vec3(0.115, 0.165, 0.29) * (0.65 + 0.35 * n.y) + vec3(0.42, 0.55, 0.80) * moon + vec3(0.05, 0.17, 0.15) * max(n.y, 0.0);
    // Edges that face away from the camera catch the moon behind them.
    light += vec3(0.20, 0.30, 0.48) * pow(1.0 - max(dot(n, -d), 0.0), 3.0) * 0.6;
    return base * (light * corner + lamplight(p, n));
}
vec3 fog(vec3 c, vec3 o, vec3 d, float t) {
    vec3 haze = mix(vec3(0.075, 0.140, 0.265), vec3(0.20, 0.25, 0.38), pow(max(dot(d, MOON), 0.0), 4.0));
    float y = o.y + d.y * t;
    float amount = 1.0 - exp(-t * 0.0105) * (1.0 - 0.30 * exp(-max(y, 0.0) * 0.35) * smoothstep(12.0, 60.0, t));
    return mix(c, haze, amount);
}
vec3 scene(vec3 o, vec3 d) {
    Hit hit = march(o, d, 150);
    if (hit.t < 0.0) return sky(d) + halo(o, d, 1e3);
    vec3 p = o + d * hit.t, c;
    if (hit.kind == 2.0) {
        // The frozen lake mirrors the scene, softened by frost and split by cracks.
        float frost = noise(p.xz * 0.55) * 0.6 + noise(p.xz * 2.3) * 0.4;
        vec2 bump = (vec2(noise(p.xz * 3.1), noise(p.xz * 3.1 + 40.0)) - 0.5) * 0.035 * (0.4 + frost);
        vec3 r = normalize(vec3(d.x + bump.x, -d.y + abs(bump.y), d.z));
        Hit back = march(p + vec3(0, 0.02, 0), r, 70);
        vec3 mirror = back.t < 0.0 ? sky(r) : fog(shade(p, r, back), p, r, back.t);
        mirror += halo(p, r, back.t < 0.0 ? 1e3 : back.t) * 0.75;
        float fresnel = 0.22 + 0.78 * pow(1.0 - max(-d.y, 0.0), 4.0);
        vec3 body = mix(vec3(0.035, 0.095, 0.19), vec3(0.17, 0.29, 0.47), smoothstep(0.45, 0.9, frost));
        // Two nearest points of a jittered grid; cracks run where they are equally far.
        vec2 q = p.xz * 0.17 + (noise(p.xz * 0.9) - 0.5) * 0.10, cell = floor(q);
        float first = 9.0, second = 9.0;
        for (int i = 0; i < 9; i++) {
            vec2 g = cell + vec2(i % 3 - 1, i / 3 - 1);
            float w = length(g + 0.15 + 0.7 * vec2(hash(g + 3.0), hash(g + 8.0)) - q);
            second = min(second, max(first, w));
            first = min(first, w);
        }
        float gap = (second - first) / max(fwidth(q.x) + fwidth(q.y), 0.002);
        body += vec3(0.32, 0.48, 0.66) * (0.42 * smoothstep(1.8, 0.3, gap) + 0.12 * smoothstep(0.16, 0.0, second - first)) * smoothstep(42.0, 6.0, hit.t);
        c = mix(body + body * lamplight(p, vec3(0, 1, 0)), mirror, fresnel * (1.0 - 0.45 * smoothstep(0.5, 0.95, frost)));
    } else c = shade(o, d, hit);
    return fog(c, o, d, hit.t) + halo(o, d, hit.t);
}
// Snow in four sheets; the nearest are large and out of focus.
float snowfall(vec2 uv) {
    float sum = 0.0;
    for (int i = 0; i < 4; i++) {
        float f = float(i), size = 5.0 + f * f * 3.2;
        vec2 p = uv * size;
        p += vec2(TIME * (0.16 + 0.05 * f) + sin(TIME * 0.25 + f * 2.0) * 0.4 - LOOK.x * (3.0 - f) * 0.5, TIME * (0.42 + 0.10 * f));
        vec2 cell = floor(p);
        float r = hash(cell + f * 71.0);
        if (r < 0.62) continue;
        vec2 at = 0.28 + 0.44 * vec2(hash(cell + 3.1), hash(cell + 7.7));
        float radius = (0.055 + 0.075 * hash(cell + 1.9)) * (1.0 + 0.4 * (1.0 - f * 0.3));
        float soft = mix(0.75, 0.35, f / 3.0);
        sum += smoothstep(radius, radius * (1.0 - soft), length(fract(p) - at)) * mix(0.10, 0.42, f / 3.0) * (0.5 + 0.5 * hash(cell + 5.0));
    }
    return sum;
}
vec3 render(vec2 uv) {
    vec2 s = vec2((uv.x - 0.5) * SIZE.x / SIZE.y, uv.y - 0.5);
    vec3 o = vec3(0.8 * sin(TIME * 0.045) + LOOK.x * 1.2, 4.3 + 0.18 * sin(TIME * 0.11) + LOOK.y * 0.4, 0.0);
    float yaw = 0.035 * sin(TIME * 0.032) + LOOK.x * 0.03 + 0.03, pitch = 0.105 + LOOK.y * 0.012;
    vec3 d = normalize(vec3(s.x, s.y, 1.08));
    d.yz = mat2(cos(pitch), sin(pitch), -sin(pitch), cos(pitch)) * d.yz;
    d.xz = mat2(cos(yaw), -sin(yaw), sin(yaw), cos(yaw)) * d.xz;
    vec3 c = scene(o, d);
    c += vec3(0.75, 0.85, 1.0) * snowfall(s) * 0.55;
    // Film look: soft shoulder, cool shadows, darker left side for the menu, vignette and grain against banding.
    c = 1.0 - exp(-c * 2.0);
    c = mix(c, c * c * (3.0 - 2.0 * c), 0.45);
    c = mix(vec3(dot(c, vec3(0.3, 0.5, 0.2))), c, 1.10);
    c *= mix(0.68, 1.0, smoothstep(-0.05, 0.50, uv.x));
    c *= 1.0 - 0.42 * pow(length((uv - 0.5) * vec2(1.05, 1.15)), 2.4) * 2.0;
    return c + (hash(gl_FragCoord.xy + fract(TIME) * 61.0) - 0.5) / 160.0;
}
void main() {
    fragColor = vec4(render(gl_FragCoord.xy / SIZE), 1.0);
}
