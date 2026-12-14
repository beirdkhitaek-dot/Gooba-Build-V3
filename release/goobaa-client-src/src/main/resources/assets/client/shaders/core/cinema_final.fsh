#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// The finished frame: the bloom added, a dreamy violet grade, a vignette.
//   TextureMat[0] = (bloom strength, grade strength, vignette, aspect)
//   TextureMat[1] = (shadow tint rgb, -), TextureMat[2] = (highlight tint rgb, seconds)

uniform sampler2D SceneSampler;
uniform sampler2D BloomSampler;

in vec2 texCoord;

out vec4 fragColor;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    vec3 scene = texture(SceneSampler, texCoord).rgb;
    vec3 bloom = texture(BloomSampler, texCoord).rgb;
    vec3 col = scene + bloom * TextureMat[0].x;
    // a soft shoulder so the glow never clips to flat white
    col = col / (1.0 + max(col - 1.0, 0.0));

    float g = TextureMat[0].y;
    if (g > 0.0) {
        float lum = dot(col, vec3(0.299, 0.587, 0.114));
        // a little less colour, then shadows lean violet and highlights lean soft lavender-pink
        col = mix(col, vec3(lum), 0.18 * g);
        vec3 shadow = TextureMat[1].rgb, light = TextureMat[2].rgb;
        col += shadow * (1.0 - lum) * (1.0 - lum) * 0.16 * g;
        col = mix(col, col * light, smoothstep(0.35, 1.0, lum) * 0.22 * g);
        // a gentle S-curve for depth
        vec3 s = col * col * (3.0 - 2.0 * col);
        col = mix(col, s, 0.25 * g);
    }
    // vignette, round on any screen shape
    vec2 v = (texCoord - 0.5) * vec2(TextureMat[0].w, 1.0);
    col *= 1.0 - TextureMat[0].z * smoothstep(0.35, 1.05, length(v));
    // a whisper of grain, so gradients never band
    col += (hash(texCoord * 1000.0 + TextureMat[2].w) - 0.5) / 255.0;
    fragColor = vec4(col, 1.0);
}
