#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// Bloom: one level up (dual filter), added onto the level below. TextureMat[0] = (source texel w, h, spread, weight)

uniform sampler2D InSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec2 h = TextureMat[0].xy * TextureMat[0].z;
    vec3 c = texture(InSampler, texCoord + vec2(-2.0 * h.x, 0.0)).rgb;
    c += texture(InSampler, texCoord + vec2(-h.x, h.y)).rgb * 2.0;
    c += texture(InSampler, texCoord + vec2(0.0, 2.0 * h.y)).rgb;
    c += texture(InSampler, texCoord + vec2(h.x, h.y)).rgb * 2.0;
    c += texture(InSampler, texCoord + vec2(2.0 * h.x, 0.0)).rgb;
    c += texture(InSampler, texCoord + vec2(h.x, -h.y)).rgb * 2.0;
    c += texture(InSampler, texCoord + vec2(0.0, -2.0 * h.y)).rgb;
    c += texture(InSampler, texCoord + vec2(-h.x, -h.y)).rgb * 2.0;
    fragColor = vec4(c / 12.0 * TextureMat[0].w, 1.0);
}
