#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>
uniform sampler2D Sampler0;
layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;
// ColorModulator holds the source size and the sample distance.
vec4 tap(vec2 offset) {
    vec2 texel = 1.0 / ColorModulator.xy;
    return texture(Sampler0, clamp(texCoord + offset * texel * 0.5 * ColorModulator.z, texel * 0.5, 1.0 - texel * 0.5));
}
void main() {
#ifdef UP
    vec4 sum = tap(vec2(-2, 0)) + tap(vec2(2, 0)) + tap(vec2(0, 2)) + tap(vec2(0, -2));
    sum += 2.0 * (tap(vec2(-1, 1)) + tap(vec2(1, 1)) + tap(vec2(1, -1)) + tap(vec2(-1, -1)));
    fragColor = vec4(sum.rgb / 12.0, 1.0);
#else
    vec4 sum = 4.0 * tap(vec2(0)) + tap(vec2(-1, -1)) + tap(vec2(1, 1)) + tap(vec2(1, -1)) + tap(vec2(-1, 1));
    fragColor = vec4(sum.rgb / 8.0, 1.0);
#endif
}
