#version 330
#moj_import <minecraft:dynamictransforms.glsl>
uniform sampler2D Sampler0;
in vec2 texCoord0;
in vec4 vertexColor;
out vec4 fragColor;
void main() {
    float d = length(texCoord0 - 0.5);
    float coverage = clamp((0.5 - d) / fwidth(d), 0.0, 1.0);
    if (coverage <= 0.0) discard;
    vec2 uv = (texCoord0 + 1.0) / 8.0;
    vec4 face = texture(Sampler0, uv);
    vec4 hat = texture(Sampler0, uv + vec2(0.5, 0.0));
    fragColor = vec4(mix(face.rgb, hat.rgb, hat.a), coverage) * vertexColor * ColorModulator;
}
