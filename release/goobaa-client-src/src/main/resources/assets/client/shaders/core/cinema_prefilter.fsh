#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// Bloom, step 1 (half size): what is bright enough to glow, with a soft knee so it eases in.
//   TextureMat[0] = (screen texel w, screen texel h, threshold, knee)
//   TextureMat[1] = (how much the marked sky (alpha 0) may glow, -, -, -)

uniform sampler2D InSampler;

in vec2 texCoord;

out vec4 fragColor;

vec3 bright(vec2 uv) {
    vec4 c = texture(InSampler, uv);
    float b = max(c.r, max(c.g, c.b));
    float threshold = TextureMat[0].z, knee = TextureMat[0].w;
    float soft = clamp(b - threshold + knee, 0.0, 2.0 * knee);
    soft = soft * soft / (4.0 * knee + 1.0e-4);
    float w = max(soft, b - threshold) / max(b, 1.0e-4);
    return c.rgb * w * mix(TextureMat[1].x, 1.0, c.a);
}

void main() {
    vec2 h = TextureMat[0].xy;
    // four taps a pixel apart: no flicker from single bright pixels
    vec3 c = bright(texCoord + vec2(-h.x, -h.y)) + bright(texCoord + vec2(h.x, -h.y)) + bright(texCoord + vec2(-h.x, h.y)) + bright(texCoord + vec2(h.x, h.y));
    fragColor = vec4(c * 0.25, 1.0);
}
