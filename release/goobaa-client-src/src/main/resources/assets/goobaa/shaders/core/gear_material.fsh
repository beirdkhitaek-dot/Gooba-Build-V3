#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <goobaa:glint_styles.glsl>

// Goobaa Custom Glint on gear: the item's own texture with an animated material blended into it.
// Sampler3 is a tiny settings texture: texel 0 = colour A, 1 = colour B,
//   2 = (style / 32, speed / 4, strength, how much of the item still shows), 3 = (pattern size / 4, flow, glow, -)

uniform sampler2D Sampler0;
uniform sampler2D Sampler3;

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec2 texCoord0;
in vec2 effectCoord;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    if (tex.a < 0.1) discard;
    vec4 base = tex * vertexColor * ColorModulator;
    base.rgb *= lightMapColor.rgb;

    vec3 a = texelFetch(Sampler3, ivec2(0, 0), 0).rgb;
    vec3 b = texelFetch(Sampler3, ivec2(1, 0), 0).rgb;
    vec4 k = texelFetch(Sampler3, ivec2(2, 0), 0);
    vec4 k3 = texelFetch(Sampler3, ivec2(3, 0), 0);
    int style = int(k.r * 32.0 + 0.5);
    float flow = k3.g > 0.5 ? 1.0 : -1.0;
    float t = GameTime * 1200.0 * k.g * 4.0 * flow;
    float size = max(k3.r * 4.0, 0.1);
    vec2 p = effectCoord * 2.2 / size;
    vec3 m = clamp(material(style, p, t, a, b), 0.0, 4.0);
    m = m / (1.0 + max(m - 1.0, 0.0));
    // glow: how much the material ignores the dark (1 = shines at night)
    m *= mix(lightMapColor.rgb * vertexColor.rgb, vec3(1.0), k3.b);
    float strength = k.b, show = k.a;

    // Overlay: the material's light screened over the item, so it glows while the item's own detail stays.
    // Full: the item becomes the material, keeping its pixel light and shade. Blend: half way.
    float lum = dot(tex.rgb, vec3(0.299, 0.587, 0.114));
    vec3 overlay = 1.0 - (1.0 - base.rgb) * (1.0 - m * strength);
    // Full takes the surface over: the material is the colour, the item's own pixels only shade it lightly
    vec3 shaded = m * (0.66 + 0.5 * lum) * vertexColor.rgb * mix(vec3(1.0), lightMapColor.rgb, 1.0 - k3.b);
    vec3 full = mix(base.rgb, shaded, strength);
    vec3 col = mix(full, overlay, show);
    // it glows: the bright parts of the material give off their own light (more with Glow)
    col += m * m * 0.32 * k3.b * strength;
    // a soft sheen sweeps across every few seconds, like light catching polished gear
    float phase = fract(GameTime * 1200.0 / 3.2) * 4.0 - 1.0;
    float band = exp(-pow((effectCoord.x * 0.55 + effectCoord.y * 0.45 - phase) * 4.0, 2.0));
    col += band * mix(b, vec3(1.0), 0.55) * 0.42 * strength;
    fragColor = apply_fog(vec4(col, base.a), sphericalVertexDistance, cylindricalVertexDistance,
        FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
