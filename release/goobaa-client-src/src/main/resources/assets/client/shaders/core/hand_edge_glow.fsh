#version 150

in vec2 texCoord;

out vec4 fragColor;

uniform sampler2D MaskSampler;
uniform sampler2D SceneSampler;

// glowColor = rgb, a > 1.5 = take the colour from the hand/item itself ("Item Color");
// params = (width, height, radius in pixels, intensity)
layout(std140) uniform GlowData {
    vec4 glowColor;
    vec4 params;
};

const int RINGS = 6;
const int SAMPLES = 14;
const float GOLDEN = 2.3999632;

vec3 vivid(vec3 color) {
    float peak = max(max(color.r, color.g), color.b);
    if (peak < 0.05) return glowColor.rgb;
    return clamp(mix(color, color / max(peak, 0.2), 0.5) * 1.05, 0.0, 1.0);
}

void main() {
    float center = texture(MaskSampler, texCoord).r;
    // Nothing is drawn over the hand/item itself: the glow sits only around it.
    if (center > 0.98) {
        discard;
    }

    vec2 texel = 1.0 / params.xy;
    float radius = params.z;
    bool itemColors = glowColor.a > 1.5;

    // Most of the screen is nowhere near the hand: a coarse probe (3 rings x 10 taps, plus the outline distance)
    // finds those pixels and skips the full glow for them.
    if (center <= 0.0) {
        float probe = 0.0;
        for (int ring = 0; ring < 3; ring++) {
            float r = ring == 0 ? 1.5 : radius * (ring == 1 ? 0.45 : 0.9);
            float rot = float(ring) * 0.31;
            for (int i = 0; i < 10; i++) {
                float a = rot + 0.6283185 * float(i);
                probe += texture(MaskSampler, texCoord + vec2(cos(a), sin(a)) * r * texel).r;
            }
        }
        if (probe <= 0.0) {
            discard;
        }
    }

    // Crisp 1.5px outline hugging the silhouette.
    float near = 0.0;
    vec3 nearColor = vec3(0.0);
    for (int i = 0; i < 8; i++) {
        float a = 0.7853982 * float(i);
        vec2 uv = texCoord + vec2(cos(a), sin(a)) * 1.5 * texel;
        float m = texture(MaskSampler, uv).r;
        if (m > near) {
            near = m;
            if (itemColors) nearColor = texture(SceneSampler, clamp(uv, vec2(0.0), vec2(1.0))).rgb;
        }
    }
    float outline = smoothstep(0.25, 0.85, near) * (1.0 - center);

    // Soft glow: gaussian-weighted rings, each ring turned by the golden angle so there is no banding.
    float acc = 0.0;
    float total = 0.0;
    vec3 colorAcc = vec3(0.0);
    float colorWeight = 0.0;
    for (int ring = 1; ring <= RINGS; ring++) {
        float f = float(ring) / float(RINGS);
        float r = radius * f;
        float weight = exp(-2.2 * f * f);
        float rot = float(ring) * GOLDEN;
        for (int i = 0; i < SAMPLES; i++) {
            float a = rot + 6.2831853 * float(i) / float(SAMPLES);
            vec2 uv = texCoord + vec2(cos(a), sin(a)) * r * texel;
            float m = texture(MaskSampler, uv).r;
            acc += m * weight;
            total += weight;
            if (itemColors && m > 0.0) {
                float w = m * weight * weight;
                colorAcc += texture(SceneSampler, clamp(uv, vec2(0.0), vec2(1.0))).rgb * w;
                colorWeight += w;
            }
        }
    }

    float spread = acc / total;
    float glow = (1.0 - exp(-spread * 4.5)) * (1.0 - center);
    float alpha = clamp(max(glow * 0.85, outline) * params.w, 0.0, 1.0);
    if (alpha <= 0.003) {
        discard;
    }

    vec3 color = glowColor.rgb;
    if (itemColors) {
        if (outline > glow && near > 0.0) {
            color = vivid(nearColor);
        } else if (colorWeight > 0.0001) {
            color = vivid(colorAcc / colorWeight);
        }
    }

    // The outline reads a touch brighter than the haze around it.
    color = mix(color, vec3(1.0), 0.18 * outline);
    fragColor = vec4(color, alpha);
}
