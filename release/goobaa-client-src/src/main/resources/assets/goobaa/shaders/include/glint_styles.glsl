// Goobaa Custom Glint: the animated materials (p: about one unit per item, t: seconds, a / b: the two colours).

const float TAU = 6.2831853;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

vec2 hash2(vec2 p) {
    return vec2(hash(p), hash(p + 17.13));
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
}

float fbm(vec2 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 5; i++) {
        v += a * noise(p);
        p = mat2(1.6, 1.2, -1.2, 1.6) * p + vec2(5.3, 1.7);
        a *= 0.5;
    }
    return v;
}

// distance to the nearest cell point (x), to the second (y), and the nearest cell's id (zw)
vec4 cells(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    float d1 = 8.0, d2 = 8.0;
    vec2 id = vec2(0.0);
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 g = vec2(float(x), float(y));
            vec2 o = hash2(i + g);
            float d = length(g + o - f);
            if (d < d1) { d2 = d1; d1 = d; id = i + g; } else if (d < d2) { d2 = d; }
        }
    }
    return vec4(d1, d2, id);
}

// a twinkling four-point star field
float stars(vec2 p, float t, float density, float size) {
    vec2 i = floor(p), f = fract(p) - 0.5;
    float h = hash(i);
    if (h < 1.0 - density) return 0.0;
    vec2 o = (hash2(i + 3.1) - 0.5) * 0.6;
    vec2 d = f - o;
    float tw = 0.5 + 0.5 * sin(t * (1.5 + h * 3.0) + h * 40.0);
    tw = tw * tw;
    float core = exp(-dot(d, d) / (size * size));
    float spikes = exp(-abs(d.x) / (size * 0.35)) * exp(-abs(d.y) / (size * 2.6)) + exp(-abs(d.y) / (size * 0.35)) * exp(-abs(d.x) / (size * 2.6));
    return (core + spikes * 0.45) * tw;
}

vec3 galaxy(vec2 p, float t, vec3 a, vec3 b) {
    vec2 q = p * 1.3;
    float n1 = fbm(q + vec2(t * 0.05, -t * 0.03));
    float n2 = fbm(q * 1.8 + n1 * 1.6 + vec2(-t * 0.04, t * 0.02));
    vec3 deep = a * 0.18 + vec3(0.01, 0.01, 0.03);
    vec3 col = mix(deep, a * 0.9, smoothstep(0.3, 0.75, n2));
    col = mix(col, b, smoothstep(0.55, 0.95, n1 * n2 * 1.9));
    col *= 0.55 + 0.65 * smoothstep(0.15, 0.7, n1);
    col += vec3(1.0) * stars(p * 9.0, t, 0.22, 0.08) * 1.3;
    col += mix(b, vec3(1.0), 0.5) * stars(p * 3.5 + 7.0, t * 0.7, 0.12, 0.06) * 1.6;
    return col;
}

vec3 voidStyle(vec2 p, float t, vec3 a, vec3 b) {
    float w = fbm(p * 1.6 + vec2(t * 0.05, t * 0.03));
    float n = fbm(p * 1.2 + w * 1.8);
    float seam = exp(-abs(n - 0.5) * 38.0);
    float seam2 = exp(-abs(fbm(p * 2.3 - w + t * 0.04) - 0.5) * 50.0) * 0.6;
    float pulse = 0.65 + 0.35 * sin(t * 1.8 + n * 9.0);
    vec3 col = a * 0.06 + vec3(0.005, 0.0, 0.015);
    col += mix(a, b, w) * (seam + seam2) * pulse * 1.3;
    col += vec3(1.0) * stars(p * 10.0, t, 0.08, 0.05) * 0.5;
    return col;
}

// stars drifting in layers at different depths, like looking into the End portal
vec3 starLayers(vec2 p, float t, vec3 tint, float amount) {
    vec3 col = vec3(0.0);
    for (int i = 0; i < 4; i++) {
        float fi = float(i);
        float scale = 3.0 + fi * 2.6;
        vec2 drift = vec2(cos(fi * 1.7), sin(fi * 2.3)) * t * (0.04 + fi * 0.025);
        vec3 c = mix(tint, vec3(1.0), 0.35 + 0.15 * fi);
        col += c * stars(p * scale + drift + fi * 13.0, t * (0.8 + fi * 0.2), 0.18 * amount, 0.06) * (1.0 - fi * 0.18);
    }
    return col;
}

vec3 abyss(vec2 p, float t, vec3 a, vec3 b) {
    // the deep sea: dark currents, soft caustic light rippling through, glowing plankton drifting up
    float cur = fbm(p * 1.1 + vec2(t * 0.05, -t * 0.03));
    float cur2 = fbm(p * 2.0 + cur * 1.4 + vec2(-t * 0.04, t * 0.02));
    vec3 col = mix(vec3(0.01, 0.03, 0.07), a * 0.7, smoothstep(0.2, 0.8, cur2));
    vec4 c1 = cells(p * 2.0 + vec2(t * 0.12, t * 0.05));
    float caustic = 1.0 - smoothstep(0.0, 0.14, c1.y - c1.x);
    col += mix(a, b, 0.6) * caustic * 0.75 * smoothstep(0.25, 0.75, cur);
    col += b * stars(p * 6.0 + vec2(0.0, -t * 0.25), t, 0.16, 0.06) * 1.3;
    col += vec3(0.8, 1.0, 1.0) * stars(p * 11.0 + vec2(3.0, -t * 0.4), t * 1.4, 0.12, 0.04) * 0.8;
    return col;
}

vec3 ender(vec2 p, float t, vec3 a, vec3 b) {
    // the End portal: near-black, a slow teal-violet swirl, layer after layer of drifting stars
    float sw = fbm(p * 0.9 + vec2(t * 0.03, t * 0.02));
    float sw2 = fbm(p * 1.7 + sw * 2.0 - vec2(t * 0.02, 0.0));
    vec3 col = mix(vec3(0.01, 0.035, 0.04), mix(a, b, sw2) * 0.55, smoothstep(0.35, 0.85, sw2));
    return col + starLayers(p, t, mix(a, b, sw), 1.3) * 1.5;
}

vec3 inferno(vec2 p, float t, vec3 a, vec3 b) {
    // cooling magma: dark cracked rock, lava glowing in the cracks and welling up, embers rising
    vec2 q = p * 1.5 + vec2(0.0, -t * 0.08);
    vec4 c = cells(q * 1.6);
    float crack = 1.0 - smoothstep(0.0, 0.1, c.y - c.x);
    float heat = fbm(q * 1.3 + vec2(0.0, -t * 0.3));
    float pool = smoothstep(0.55, 0.85, heat);
    float h = clamp(crack * (0.6 + 0.6 * heat) + pool * 0.8, 0.0, 1.4);
    vec3 rock = mix(vec3(0.03, 0.015, 0.012), vec3(0.09, 0.04, 0.03), fbm(q * 3.0));
    vec3 col = mix(rock, a, smoothstep(0.1, 0.6, h));
    col = mix(col, b, smoothstep(0.6, 1.0, h));
    col = mix(col, vec3(1.0, 0.95, 0.8), smoothstep(1.05, 1.35, h));
    return col + b * stars(p * 8.0 + vec2(0.0, -t * 0.7), t * 2.0, 0.12, 0.05) * 1.5;
}

vec3 amethyst(vec2 p, float t, vec3 a, vec3 b) {
    // dark amethyst crystal: facets of deep violet, each catching the light in turn, bright edges, glints
    vec4 c = cells(p * 2.2);
    float facet = hash(c.zw);
    float edge = 1.0 - smoothstep(0.0, 0.07, c.y - c.x);
    float catchLight = pow(0.5 + 0.5 * sin(t * 1.1 + facet * TAU), 6.0);
    vec3 col = mix(vec3(0.03, 0.01, 0.06), a * (0.35 + 0.5 * facet), 0.65);
    col += mix(a, b, facet) * catchLight * 0.55;
    col += mix(b, vec3(1.0), 0.4) * edge * 0.6;
    return col + vec3(1.0) * stars(p * 7.0, t * 1.3, 0.12, 0.05) * 1.1;
}

vec3 aurora(vec2 p, float t, vec3 a, vec3 b) {
    // a night sky: dark blue with aurora curtains folding through it, stars behind
    float w = fbm(p * vec2(0.9, 0.55) + vec2(0.0, t * 0.06));
    vec3 col = mix(vec3(0.005, 0.01, 0.035), vec3(0.02, 0.03, 0.08), p.y * 0.2 + 0.5);
    col += starLayers(p, t, vec3(0.8, 0.85, 1.0), 0.6) * 0.8;
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float y = fract(p.y * 0.42 + w * 1.0 + fi * 0.33 + t * 0.03 * (fi + 1.0));
        float ribbon = exp(-pow((y - 0.5) * (3.2 + fi * 1.4), 2.0));
        float rays = 0.65 + 0.35 * noise(vec2(p.x * 9.0 + w * 3.0, t * 0.3 + fi));
        col += mix(a, b, smoothstep(0.2, 0.8, fract(p.x * 0.25 + w + fi * 0.2))) * ribbon * rays * (0.85 - fi * 0.2);
    }
    return col;
}

vec3 toxic(vec2 p, float t, vec3 a, vec3 b) {
    // dark sludge with glowing acid pools and rising bubbles
    vec2 q = p * 1.8 + vec2(0.0, -t * 0.1);
    vec4 c = cells(q);
    float pool = 1.0 - smoothstep(0.15, 0.55, c.x);
    float ring = exp(-abs(c.x - 0.3 - 0.08 * sin(t * 2.0 + hash(c.zw) * TAU)) * 30.0);
    vec3 col = mix(vec3(0.01, 0.025, 0.008), a * 0.45, pool * fbm(q * 2.0 + t * 0.1));
    col += b * ring * 0.55;
    vec2 bq = p * vec2(5.0, 3.0) + vec2(0.0, -t * 0.6);
    col += mix(b, vec3(1.0), 0.4) * stars(bq, t * 1.5, 0.15, 0.08) * 1.2;
    return col;
}

vec3 solar(vec2 p, float t, vec3 a, vec3 b) {
    // the surface of a star: dark granules split by glowing plasma, flares rippling across
    vec2 q = p * 2.4 + vec2(t * 0.03, 0.0);
    vec4 c = cells(q + fbm(q + t * 0.1) * 0.6);
    float seam = 1.0 - smoothstep(0.0, 0.16, c.y - c.x);
    float granule = 1.0 - smoothstep(0.0, 0.6, c.x);
    float flare = pow(fbm(p * 1.2 + vec2(-t * 0.12, t * 0.05)), 3.0) * 3.0;
    vec3 col = mix(vec3(0.05, 0.008, 0.0), a * 0.55, granule * 0.6);
    col += mix(a, b, seam) * seam * 0.95 + b * flare * 0.5;
    return col;
}

vec3 cosmos(vec2 p, float t, vec3 a, vec3 b) {
    // deep space: almost black, faint coloured dust, a dense field of stars twinkling at every depth
    float d1 = fbm(p * 0.8 + vec2(t * 0.02, 0.0));
    float d2 = fbm(p * 1.6 - vec2(0.0, t * 0.015) + d1);
    vec3 col = vec3(0.008, 0.008, 0.02) + a * 0.35 * smoothstep(0.4, 0.85, d2) + b * 0.25 * smoothstep(0.5, 0.9, d1);
    return col + starLayers(p, t, mix(a, b, d1), 1.4) * 1.3;
}

vec3 material(int style, vec2 p, float t, vec3 a, vec3 b) {
    if (style == 0) return galaxy(p, t, a, b);
    if (style == 1) return voidStyle(p, t, a, b);
    if (style == 2) return abyss(p, t, a, b);
    if (style == 3) return ender(p, t, a, b);
    if (style == 4) return inferno(p, t, a, b);
    if (style == 5) return amethyst(p, t, a, b);
    if (style == 6) return aurora(p, t, a, b);
    if (style == 7) return toxic(p, t, a, b);
    if (style == 8) return solar(p, t, a, b);
    return cosmos(p, t, a, b);
}
