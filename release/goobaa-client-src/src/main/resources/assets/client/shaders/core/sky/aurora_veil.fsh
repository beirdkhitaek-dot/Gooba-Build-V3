#version 150

// Aurora Veil: folding, flickering aurora curtains in the theme / sky colour (base hue at the bottom, a shifted hue up
// top), with hanging light rays, a slowly moving haze, twinkling stars and the odd shooting star. Tone mapped and
// dithered so every gradient stays smooth.

in vec2 texCoord;
out vec4 fragColor;

layout(std140) uniform ShaderFogData {
    vec2 uResolution;
    vec2 uCameraDir;
    vec3 uColor;
    float uTime;
    float uAlpha;
    float uSpeed;
    float uScale;
    float uIntensity;
    float uFov;
};

mat3 rotX(float a) { float c = cos(a), s = sin(a); return mat3(1.0, 0.0, 0.0, 0.0, c, s, 0.0, -s, c); }
mat3 rotY(float a) { float c = cos(a), s = sin(a); return mat3(c, 0.0, s, 0.0, 1.0, 0.0, -s, 0.0, c); }

float hash1(float n) { return fract(sin(n) * 43758.5453123); }
float hash3(vec3 p) { return fract(sin(dot(p, vec3(127.1, 311.7, 74.7))) * 43758.5453); }
float hash2(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }

float noise(vec3 x) {
    vec3 p = floor(x);
    vec3 f = fract(x);
    f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    float n = p.x + p.y * 157.0 + 113.0 * p.z;
    return mix(mix(mix(hash1(n + 0.0), hash1(n + 1.0), f.x), mix(hash1(n + 157.0), hash1(n + 158.0), f.x), f.y),
               mix(mix(hash1(n + 113.0), hash1(n + 114.0), f.x), mix(hash1(n + 270.0), hash1(n + 271.0), f.x), f.y), f.z);
}

float fbm(vec3 p, int oct) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 6; ++i) {
        if (i >= oct) break;
        v += a * noise(p);
        p = p * 2.03 + vec3(17.0, 9.0, 5.0);
        a *= 0.5;
    }
    return v;
}

// rotate the hue of a colour (keeps brightness), for the second aurora colour
vec3 hueShift(vec3 c, float a) {
    const vec3 k = vec3(0.57735);
    float ca = cos(a);
    return c * ca + cross(k, c) * sin(a) + k * dot(k, c) * (1.0 - ca);
}

vec3 tonemap(vec3 x) {
    // ACES fit
    return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
}

void main() {
    vec2 uv = gl_FragCoord.xy / uResolution;
    vec2 sp = uv * 2.0 - 1.0;
    float aspect = uResolution.x / uResolution.y;
    float tanV = tan(radians(uFov) * 0.5);
    vec3 rayV = normalize(vec3(sp.x * tanV * aspect, sp.y * tanV, 1.0));
    vec3 d = normalize(rotY(uCameraDir.x) * rotX(uCameraDir.y) * rayV);
    float h = d.y;
    float t = uTime * uSpeed;

    vec3 tint = max(uColor, vec3(0.05));
    vec3 tint2 = max(hueShift(tint, 1.15), vec3(0.02));   // upper aurora colour
    vec3 tint3 = max(hueShift(tint, -0.7), vec3(0.02));   // haze accent

    // --- night sky: deep gradient, faint tinted glow along the horizon, slow moving haze
    vec3 col = mix(tint * 0.06 + vec3(0.006, 0.008, 0.018), vec3(0.002, 0.003, 0.008), smoothstep(-0.05, 0.9, h));
    col += tint * 0.16 * exp(-abs(h) * 6.0);
    float haze = fbm(vec3(d.xz / (abs(d.y) + 0.35) * 0.9 + vec2(t * 0.006, -t * 0.004), t * 0.01), 4);
    col += mix(tint, tint3, haze) * 0.05 * smoothstep(0.25, 0.85, haze) * smoothstep(-0.05, 0.3, h);

    // --- stars: twinkling, with a little glow; brighter ones are rarer
    if (h > -0.02) {
        float starSum = 0.0;
        for (int layer = 0; layer < 2; layer++) {
            float scale = layer == 0 ? 140.0 : 320.0;
            vec3 g = d * scale;
            vec3 cell = floor(g);
            float s = hash3(cell + float(layer) * 31.0);
            if (s > 0.985 - float(layer) * 0.01) {
                vec3 c = cell + vec3(hash3(cell + 1.0), hash3(cell + 2.0), hash3(cell + 3.0));
                float dist = length(g - c);
                float tw = 0.55 + 0.45 * sin(t * (1.5 + s * 4.0) + s * 80.0);
                starSum += (exp(-dist * dist * 22.0) + 0.15 * exp(-dist * 3.5)) * tw * (layer == 0 ? 1.0 : 0.55);
            }
        }
        col += vec3(0.85, 0.9, 1.0) * starSum * smoothstep(0.0, 0.35, h) * 0.9;

        // a shooting star every few seconds
        float slot = floor(t * 0.22);
        float ph = fract(t * 0.22);
        if (hash1(slot * 3.1) > 0.35) {
            float az0 = hash1(slot * 7.7) * 6.2831;
            vec3 a0 = normalize(vec3(cos(az0), 0.55 + 0.3 * hash1(slot), sin(az0)));
            vec3 dir = normalize(cross(a0, vec3(0.0, 1.0, 0.0)) + vec3(0.0, -0.45, 0.0));
            vec3 head = normalize(a0 + dir * ph * 0.7);
            vec3 tail = normalize(a0 + dir * max(ph - 0.12, 0.0) * 0.7);
            vec3 seg = head - tail;
            float k = clamp(dot(d - tail, seg) / max(dot(seg, seg), 1e-6), 0.0, 1.0);
            float dl = length(d - (tail + seg * k));
            float fadeIn = smoothstep(0.0, 0.1, ph) * smoothstep(0.75, 0.35, ph);
            col += mix(tint, vec3(1.0), 0.6) * exp(-dl * 900.0) * k * fadeIn * 2.2;
        }
    }

    // --- aurora: stacked curtains, each a sheet that folds and drifts, flickering pulses running along it
    if (h > 0.0) {
        vec3 acc = vec3(0.0);
        float sc = 0.28 * (uScale / 5.0);
        const int STEPS = 18;
        for (int i = 0; i < STEPS; i++) {
            float fi = float(i) / float(STEPS - 1);
            float height = 0.9 + fi * 1.6;                     // the curtain's height above us
            vec2 p = d.xz / max(d.y, 0.02) * height * sc;
            // folding: domain-warped sway that changes over time
            float w1 = fbm(vec3(p * 0.35 + vec2(t * 0.012, 0.0), t * 0.035), 3);
            float w2 = fbm(vec3(p * 0.9 - vec2(0.0, t * 0.02), t * 0.05 + 4.0), 2);
            float fold = sin(p.x * 0.55 + t * 0.07 + w1 * 6.0) * 1.1 + (w2 - 0.5) * 1.6;
            float sheet = p.y * 0.55 + fold;
            float bd = (sheet - 0.6) * 2.4;
            float band = exp(-bd * bd);
            // vertical light rays and flicker pulses travelling along the curtain
            float rays = 0.45 + 0.55 * noise(vec3(p.x * 7.0 + w1 * 3.0, fi * 2.0, t * 0.6));
            float pulse = 0.65 + 0.35 * sin(p.x * 1.7 - t * 1.4 + w2 * 5.0);
            // bottom of the curtain is the base colour, the top fades into the shifted hue
            vec3 c = mix(tint * 1.25, tint2, smoothstep(0.15, 0.95, fi));
            c = mix(c, vec3(1.0), 0.18 * (1.0 - fi));
            float weight = (1.0 - fi * 0.65) * (fi < 0.08 ? fi / 0.08 : 1.0);
            acc += c * band * rays * pulse * weight;
        }
        acc /= float(STEPS) * 0.16;
        float strength = 0.75 + uIntensity * 28.0;
        col += acc * smoothstep(0.0, 0.2, h) * smoothstep(1.05, 0.55, h) * strength;
        // soft glow the aurora casts over the low sky
        col += tint * 0.10 * smoothstep(0.0, 0.25, h) * smoothstep(0.6, 0.1, h) * strength;
    } else {
        // below the horizon: dim mirror of the glow
        col += tint * 0.05 * exp(h * 9.0);
        col *= mix(1.0, 0.4, smoothstep(0.0, -0.5, h));
    }

    col = tonemap(col * 1.35);
    col = pow(col, vec3(0.95));
    col += (hash2(gl_FragCoord.xy + fract(t)) - 0.5) / 255.0;   // dither: no banding
    col = mix(vec3(0.003, 0.003, 0.01), col, uAlpha);
    fragColor = vec4(col, uAlpha);
}
