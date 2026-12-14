#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:dynamictransforms.glsl>

// Goobaa Glass: a held item as frosted glass: the world behind blurred and gently bent through it, one clean colour (the
// item's own, averaged, and the chosen tint), a soft specular streak, and a lit outline round its whole silhouette.
//   Sampler3 = settings: texel 0 = tint, texel 1 = (frost, edge glow, how much the item's colour tints the glass, -)
//   Sampler4 = a copy of the screen

uniform sampler2D Sampler0;
uniform sampler2D Sampler3;
uniform sampler2D Sampler4;
#ifdef GLASS_GLINT
// Custom Glint on the same item: its settings (as gear_material reads them); its material plays over the glass
uniform sampler2D Sampler5;
#moj_import <goobaa:glint_styles.glsl>
#endif

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec2 texCoord0;
in vec2 effectCoord;

out vec4 fragColor;

float height(vec2 uv) {
    vec4 c = texture(Sampler0, uv);
    return c.a < 0.1 ? 0.0 : 0.35 + 0.65 * dot(c.rgb, vec3(0.299, 0.587, 0.114));
}

float solid(vec2 uv) {
    return texture(Sampler0, uv).a < 0.1 ? 0.0 : 1.0;
}

// one texel of the sprite, in "where on the sprite" units (effectCoord, 0..1 across the sprite): past the sprite's own
// border is the edge of the face (a block item's cube faces have no transparent texels to find their edges by)
vec2 spriteStep = vec2(0.0);

float solidAt(vec2 uv, vec2 texels) {
    vec2 e = effectCoord + texels * spriteStep;
    if (e.x < -0.001 || e.y < -0.001 || e.x > 1.001 || e.y > 1.001) return 0.0;
    return solid(uv);
}

// the sprite's average colour round here (a wide, soft sample) so the glass is one clean colour, not a pixel mosaic
vec3 averageColour(vec2 uv, vec2 ts) {
    vec3 acc = vec3(0.0);
    float n = 0.0;
    for (int y = -2; y <= 2; y++) {
        for (int x = -2; x <= 2; x++) {
            vec4 c = texture(Sampler0, uv + vec2(float(x), float(y)) * ts * 2.0);
            acc += c.rgb * step(0.1, c.a);
            n += step(0.1, c.a);
        }
    }
    return n > 0.0 ? acc / n : vec3(1.0);
}

// distance from here to the item's outline, in texels, measured inside the pixel (so thin items stay glass, with only a
// fine line on their true silhouette)
float toOutline(vec2 uv, vec2 ts) {
    vec2 f = fract(uv / ts);
    float d = 9.0;
    if (solidAt(uv - vec2(ts.x, 0.0), vec2(-1.0, 0.0)) < 0.5) d = min(d, f.x);
    if (solidAt(uv + vec2(ts.x, 0.0), vec2(1.0, 0.0)) < 0.5) d = min(d, 1.0 - f.x);
    if (solidAt(uv - vec2(0.0, ts.y), vec2(0.0, -1.0)) < 0.5) d = min(d, f.y);
    if (solidAt(uv + vec2(0.0, ts.y), vec2(0.0, 1.0)) < 0.5) d = min(d, 1.0 - f.y);
    if (solidAt(uv + vec2(-ts.x, -ts.y), vec2(-1.0, -1.0)) < 0.5) d = min(d, length(f));
    if (solidAt(uv + vec2(ts.x, -ts.y), vec2(1.0, -1.0)) < 0.5) d = min(d, length(vec2(1.0 - f.x, f.y)));
    if (solidAt(uv + vec2(-ts.x, ts.y), vec2(-1.0, 1.0)) < 0.5) d = min(d, length(vec2(f.x, 1.0 - f.y)));
    if (solidAt(uv + vec2(ts.x, ts.y), vec2(1.0, 1.0)) < 0.5) d = min(d, length(1.0 - f));
    if (d > 8.0) {
        // one texel further in
        float e = solidAt(uv - vec2(ts.x * 2.0, 0.0), vec2(-2.0, 0.0)) * solidAt(uv + vec2(ts.x * 2.0, 0.0), vec2(2.0, 0.0))
            * solidAt(uv - vec2(0.0, ts.y * 2.0), vec2(0.0, -2.0)) * solidAt(uv + vec2(0.0, ts.y * 2.0), vec2(0.0, 2.0));
        d = e < 0.5 ? 1.5 : 3.0;
    }
    return d;
}

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    if (tex.a < 0.1) discard;
    vec3 tintSetting = texelFetch(Sampler3, ivec2(0, 0), 0).rgb;
    vec4 k = texelFetch(Sampler3, ivec2(1, 0), 0);
    float frost = k.r, edgeGain = k.g * 2.0, ownTint = k.b;

    vec2 ts = 1.0 / vec2(textureSize(Sampler0, 0));
    // the sprite's size on the atlas: texCoord0 and effectCoord change together across the quad
    vec2 fe = fwidth(effectCoord), ft = fwidth(texCoord0);
    vec2 spriteSize = vec2(fe.x > 1.0e-7 ? ft.x / fe.x : 1.0, fe.y > 1.0e-7 ? ft.y / fe.y : 1.0);
    spriteStep = ts / max(spriteSize, ts);
    // an overlay (a second quad laid on the same face, like the grass on a grass block's side; marked by the item code)
    // has no outline of its own: its cut-out shape is not an edge of the item
    bool overlay = vertexColor.a < 0.75;
    float d = overlay ? 9.0 : toOutline(texCoord0, ts);
    float rim = exp(-d / 1.2);

    // the world behind: gently bent (more near the rim, like a thick edge), magnified a touch, and frosted
    vec2 screenUv = gl_FragCoord.xy / ScreenSize;
    vec2 off = (effectCoord - 0.5) * vec2(-0.02, 0.02) * (0.6 + rim);
    vec3 scene = vec3(0.0);
    float spin = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) * 6.2831853;
    vec2 px = (ScreenSize.y / 1080.0) * (2.5 + 11.0 * frost) / ScreenSize;
    for (int i = 0; i < 14; i++) {
        float r = sqrt((float(i) + 0.5) / 14.0);
        float a = float(i) * 2.3999632 + spin;
        vec2 o = vec2(cos(a), sin(a)) * r * px;
        scene.r += texture(Sampler4, screenUv + off * 0.94 + o).r;
        scene.g += texture(Sampler4, screenUv + off + o).g;
        scene.b += texture(Sampler4, screenUv + off * 1.07 + o).b;
    }
    scene /= 14.0;

    // one clean colour: the item's own (averaged), and the chosen tint
    vec3 own = mix(vec3(1.0), clamp(averageColour(texCoord0, ts) * vertexColor.rgb * 1.3, 0.0, 1.1), ownTint);
    vec3 tint = own * mix(vec3(1.0), tintSetting, 0.5);
    vec3 glass = scene * tint * 1.03 + tint * 0.04;

    // a soft specular streak across the item, and the milkiness of the frost
    float streak = exp(-pow((effectCoord.x * 0.8 + effectCoord.y * 0.6 - 0.62) * 7.0, 2.0));
    glass += vec3(1.0) * streak * 0.22 * lightMapColor.rgb;
    glass = mix(glass, vec3(1.0), frost * 0.1);

    // the lit outline: a fine bright line on the silhouette (and a block's edges) and a faint tinted glow inside it
    float line = 1.0 - smoothstep(0.0, 0.16, d);
    float glow = exp(-d / 0.8);
    glass = mix(glass, mix(tint, vec3(1.0), 0.7), clamp(line * 0.7 * edgeGain, 0.0, 0.85));
    glass += mix(tint, vec3(1.0), 0.4) * glow * 0.1 * edgeGain;
#ifdef GLASS_GLINT
    {
        // the glint's material as light in the glass (screened over it, so the glass stays clear where the pattern is dark),
        // and its sweep
        vec3 ga = texelFetch(Sampler5, ivec2(0, 0), 0).rgb;
        vec3 gb = texelFetch(Sampler5, ivec2(1, 0), 0).rgb;
        vec4 gk = texelFetch(Sampler5, ivec2(2, 0), 0);
        vec4 gk3 = texelFetch(Sampler5, ivec2(3, 0), 0);
        int style = int(gk.r * 32.0 + 0.5);
        float flow = gk3.g > 0.5 ? 1.0 : -1.0;
        float t = GameTime * 1200.0 * gk.g * 4.0 * flow;
        vec3 m = clamp(material(style, effectCoord * 2.2 / max(gk3.r * 4.0, 0.1), t, ga, gb), 0.0, 4.0);
        m = m / (1.0 + max(m - 1.0, 0.0));
        float strength = gk.b;
        glass = 1.0 - (1.0 - glass) * (1.0 - m * strength * 0.8);
        float phase = fract(GameTime * 1200.0 / 3.2) * 4.0 - 1.0;
        float band = exp(-pow((effectCoord.x * 0.55 + effectCoord.y * 0.45 - phase) * 4.0, 2.0));
        glass += band * mix(gb, vec3(1.0), 0.55) * 0.35 * strength;
    }
#endif
    fragColor = apply_fog(vec4(glass, 0.97), sphericalVertexDistance, cylindricalVertexDistance,
        FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
