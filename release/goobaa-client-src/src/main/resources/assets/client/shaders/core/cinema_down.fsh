#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// Bloom: one level down (dual filter). TextureMat[0] = (source texel w, source texel h, spread, -)

uniform sampler2D InSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec2 h = TextureMat[0].xy * TextureMat[0].z;
    vec3 c = texture(InSampler, texCoord).rgb * 4.0;
    c += texture(InSampler, texCoord + vec2(-h.x, -h.y)).rgb;
    c += texture(InSampler, texCoord + vec2(h.x, -h.y)).rgb;
    c += texture(InSampler, texCoord + vec2(-h.x, h.y)).rgb;
    c += texture(InSampler, texCoord + vec2(h.x, h.y)).rgb;
    fragColor = vec4(c / 8.0, 1.0);
}
