#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>
uniform sampler2D Sampler0;
layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;
layout(location = 0) out vec4 fragColor;
void main() {
    vec2 size = 1.0 / max(fwidth(texCoord0), vec2(0.00001));
    // Values below zero are the classic look with plain round corners.
    float corner = floor(texCoord0.x);
    bool ios = corner >= 0.0;
    if (!ios) corner += 129.0;
    float r = corner * max(0.0, min(size.x, size.y) - 3.0) / 256.0;
    vec2 q = (abs(fract(texCoord0) - 0.5) - 0.5) * size + r + 1.5;
    // Corners flow into the sides like on an iPhone; circles and capsules stay round.
    float n = ios && corner < 115.0 ? 2.6 : 2.0;
    vec2 c = pow(max(q, 0.0), vec2(n));
    float d = pow(c.x + c.y, 1.0 / n) + min(max(q.x, q.y), 0.0) - r;
    float mode = floor(texCoord0.y);
    float aa = max(1.0, fwidth(d));
    float a = clamp(0.5 - d / aa, 0.0, 1.0);
    if (mode >= 2.0) a = smoothstep(0.0, 1.0, clamp(-d / (2.0 * (mode - 2.0)), 0.0, 1.0));
    else if (mode >= 1.0) a -= clamp(0.5 - (d + 1.05) / aa, 0.0, 1.0);
    if (a <= 0.0 || textureSize(Sampler0, 0).x == 0) discard;
    fragColor = vertexColor * ColorModulator;
#ifdef TEXTURED
    fragColor *= texture(Sampler0, gl_FragCoord.xy / textureSize(Sampler0, 0));
#endif
    fragColor.a *= a;
}
