#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>
uniform sampler2D Sampler0;
layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;
layout(location = 0) out vec4 fragColor;
float rand(vec2 uv) {
    return fract(sin(dot(uv, vec2(12.9898, 78.233))) * 43758.5453);
}
vec2 triangle(vec2 uv) {
    float x = uv.x - uv.y / 2.0;
    float part = fract(x);
    return vec2(floor(x) * 2.0 + part + step(fract(1.0 - uv.y), part), uv.y);
}
float glow(vec2 uv, float time) {
    return max(0.0, sin((1.2 + 3.3 * rand(floor(triangle(uv)))) * time));
}
void main() {
    float time = GameTime * 1200.0;
    vec2 pos = gl_FragCoord.xy / ScreenSize;
    vec2 uv = (gl_FragCoord.xy - ScreenSize / 2.0) / ScreenSize.y;
    float t1 = time / 2.0;
    float t2 = t1 + 0.5;
    float near = glow(uv * (2.0 + 4.0 * fract(t1)) + floor(t1), time);
    float far = glow(uv * (2.0 + 4.0 * fract(t2)) + floor(t2), time);
    float shade = 1.0 - abs((pos.y - 0.5) * 3.0 * cos(time));
    vec4 color = mix(near, far, abs(1.0 - 2.0 * fract(t1))) * vertexColor * ColorModulator;
    color.rgb *= shade;
    color.a = clamp(color.a * 0.42, 0.0, 0.34);
    if (color.a < 0.004 || textureSize(Sampler0, 0).x == 0) discard;
    fragColor = color;
}
