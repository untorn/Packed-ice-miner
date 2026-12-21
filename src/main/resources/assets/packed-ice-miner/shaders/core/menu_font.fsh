#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

float median(vec3 color) {
    return max(min(color.r, color.g), min(max(color.r, color.g), color.b));
}

void main() {
    float distance = median(texture(Sampler0, texCoord0).rgb) - 0.5;
    vec2 derivative = vec2(dFdx(texCoord0.x), dFdy(texCoord0.y)) * textureSize(Sampler0, 0);
    float pixels = 10.0 * inversesqrt(dot(derivative, derivative));
    float alpha = smoothstep(-0.5, 0.5, distance * pixels);
    vec4 color = vertexColor * ColorModulator;
    color.a *= alpha;
    if (color.a <= 0.0) {
        discard;
    }
    fragColor = color;
}
