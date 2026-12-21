#version 330
#moj_import <minecraft:dynamictransforms.glsl>
uniform sampler2D Sampler0;
in vec2 texCoord0;
in vec4 vertexColor;
out vec4 fragColor;
// texCoord0.x holds the corner radius (+256 bends the glass edge), texCoord0.y the opacity.
void main() {
    vec2 size = 1.0 / max(fwidth(texCoord0), vec2(0.00001));
    vec2 halfSize = size * 0.5 - 1.5;
    float bend = step(256.0, texCoord0.x);
    float r = (floor(texCoord0.x) - 256.0 * bend) * max(0.0, min(size.x, size.y) - 3.0) / 256.0;
    vec2 q = (abs(fract(texCoord0) - 0.5) - 0.5) * size + r + 1.5;
    // Corners flow into the sides like on an iPhone; circles and capsules stay round.
    float n = (floor(texCoord0.x) - 256.0 * bend) < 115.0 ? 2.6 : 2.0;
    vec2 c = pow(max(q, 0.0), vec2(n));
    float d = pow(c.x + c.y, 1.0 / n) + min(max(q.x, q.y), 0.0) - r;
    float a = clamp(0.5 - d / max(1.0, fwidth(d)), 0.0, 1.0);
    if (a <= 0.0) discard;
    vec2 uv = gl_FragCoord.xy / textureSize(Sampler0, 0);
    vec2 slope = vec2(dFdx(d), dFdy(d));
    slope /= max(length(slope), 0.00001);
    if (bend > 0.0) {
        float edge = 1.0 - clamp(abs(d) / max(1.0, min(halfSize.x, halfSize.y)), 0.0, 1.0);
        uv -= slope * pow(edge, 75.0) * 125.0 / textureSize(Sampler0, 0);
    }
    vec3 back = texture(Sampler0, clamp(uv, 0.0, 1.0)).rgb;
    // Vivid backdrop, with light catching the top left and bottom right rim.
    back = clamp(mix(vec3(dot(back, vec3(0.299, 0.587, 0.114))), back, 1.55), 0.0, 1.0);
    vec3 color = mix(back, vertexColor.rgb, vertexColor.a);
    float facing = pow(abs(dot(slope, normalize(vec2(-0.5, 0.85)))), 2.5);
    color += (1.0 - smoothstep(0.6, 2.4, -d)) * facing * 0.38 + exp(d / 9.0) * 0.07;
    fragColor = vec4(color, a * floor(texCoord0.y) / 255.0) * ColorModulator;
}
