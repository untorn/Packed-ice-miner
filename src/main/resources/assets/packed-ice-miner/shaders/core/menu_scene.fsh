#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>
// The background of the home page. Sampler0 holds the light in the fluid: the square root of half its brightness, top row first.
// ColorModulator holds the target size and the clock, ModelOffset where the mouse is, from -1 to 1.
uniform sampler2D Sampler0;
layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;
#define TIME ColorModulator.z
#define LOOK ModelOffset.xy
#define SIZE ColorModulator.xy
const ivec2 CELLS = ivec2(384, 216);
float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}
vec3 cell(ivec2 at) {
    vec3 c = texelFetch(Sampler0, clamp(at, ivec2(0), CELLS - 1), 0).rgb * 2.0;
    return c * c;
}
// Weights of a smooth curve through four cells, and of its slope.
vec4 curve(float t) {
    float s = 1.0 - t;
    return vec4(s * s * s, 4.0 - 6.0 * t * t + 3.0 * t * t * t, 4.0 - 6.0 * s * s + 3.0 * s * s * s, t * t * t) / 6.0;
}
vec4 slope(float t) {
    float s = 1.0 - t;
    return vec4(-s * s, 3.0 * t * t - 4.0 * t, 4.0 * s - 3.0 * s * s, t * t) * 0.5;
}
float stars(vec2 p, float size) {
    vec2 at = floor(p * size), in_cell = fract(p * size);
    float r = hash(at);
    if (r < 0.90) return 0.0;
    vec2 middle = 0.2 + 0.6 * vec2(hash(at + 3.1), hash(at + 7.7));
    float twinkle = 0.55 + 0.45 * sin(TIME * (0.6 + 2.0 * hash(at + 1.7)) + r * 400.0);
    return smoothstep(0.09, 0.0, length(in_cell - middle)) * twinkle * (r - 0.90) * 10.0;
}
void main() {
    vec2 uv = gl_FragCoord.xy / SIZE, wide = vec2(SIZE.x / SIZE.y, 1.0);
    vec2 p = vec2(uv.x, 1.0 - uv.y) * vec2(CELLS) - 0.5, start = floor(p), t = p - start;
    vec4 wx = curve(t.x), wy = curve(t.y), sx = slope(t.x), sy = slope(t.y);
    vec3 light = vec3(0.0);
    vec2 tilt = vec2(0.0);
    for (int j = 0; j < 4; j++) {
        for (int i = 0; i < 4; i++) {
            vec3 c = cell(ivec2(start) + ivec2(i - 1, j - 1));
            light += c * wx[i] * wy[j];
            float bright = sqrt(dot(c, vec3(0.4, 0.4, 0.3)));
            tilt += bright * vec2(sx[i] * wy[j], -wx[i] * sy[j]);
        }
    }
    float bright = dot(light, vec3(0.4, 0.4, 0.3));
    vec2 space = (uv - 0.5) * wide;
    // Deep sky with stars that shift with the mouse; the light in front hides them.
    vec3 c = mix(vec3(0.010, 0.016, 0.045), vec3(0.022, 0.020, 0.060), uv.y) + vec3(0.012, 0.016, 0.03) * (1.0 - length(space));
    float sky = stars(space + LOOK * 0.008 + 5.0, 34.0) + 0.7 * stars(space + LOOK * 0.004 + 9.0, 62.0);
    c += vec3(0.75, 0.85, 1.0) * sky * 0.7 / (1.0 + bright * 14.0);
    // The light as a glossy surface: raised where it is bright, lit from the mouse.
    vec3 normal = normalize(vec3(-tilt * 9.0, 1.0)), lamp = normalize(vec3((LOOK * 0.5 + 0.5 - uv) * wide, 0.45));
    float shine = pow(max(dot(normal, normalize(lamp + vec3(0.0, 0.0, 1.0))), 0.0), 60.0), edge = 1.0 - normal.z;
    c += light * (0.9 + 0.5 * dot(normal, lamp)) + light.gbr * edge * 0.55;
    c += (light + 0.25 * bright) * shine * 0.9 * smoothstep(0.02, 0.4, length(tilt) * 9.0);
    // A little glow around the mouse.
    vec2 away = (uv - LOOK * 0.5 - 0.5) * wide;
    c += (vec3(0.02, 0.03, 0.05) + light * 0.35) * exp(-dot(away, away) * 26.0);
    c = 1.0 - exp(-c * 1.7);
    c = mix(vec3(dot(c, vec3(0.3, 0.5, 0.2))), c, 1.12);
    c *= 1.0 - 0.55 * pow(length((uv - 0.5) * vec2(1.05, 1.1)), 2.2) * 1.6;
    fragColor = vec4(c + (hash(gl_FragCoord.xy + fract(TIME) * 61.0) - 0.5) / 140.0, 1.0);
}
