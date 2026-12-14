#version 150

// Silk Waves (high quality): three depth layers of translucent silk ribbons in shades of the theme / sky colour,
// flowing round the whole sky. Each ribbon twists - shaded like real cloth (lit face, darker back, bright rim when
// edge-on) with highlights sliding along it - and has pixel-accurate anti-aliased edges. Far layers are softer,
// dimmer and slower (depth / parallax); every ribbon carries a soft glow so overlapping ones melt into each other,
// over a slowly drifting colour wash with faint mist bands and twinkling dust. Tone mapped and dithered.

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
float hash2(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }
float hash3(vec3 p) { return fract(sin(dot(p, vec3(127.1, 311.7, 74.7))) * 43758.5453); }

float noise(vec3 x) {
    vec3 p = floor(x);
    vec3 f = fract(x);
    f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    float n = p.x + p.y * 157.0 + 113.0 * p.z;
    return mix(mix(mix(hash1(n + 0.0), hash1(n + 1.0), f.x), mix(hash1(n + 157.0), hash1(n + 158.0), f.x), f.y),
               mix(mix(hash1(n + 113.0), hash1(n + 114.0), f.x), mix(hash1(n + 270.0), hash1(n + 271.0), f.x), f.y), f.z);
}

vec3 hueShift(vec3 c, float a) {
    const vec3 k = vec3(0.57735);
    float ca = cos(a);
    return c * ca + cross(k, c) * sin(a) + k * dot(k, c) * (1.0 - ca);
}

vec3 tonemap(vec3 x) {
    return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
}

// centre line of a ribbon (elevation) at this azimuth - whole-number frequencies only, so it wraps without a seam
float ribbonY(float az, float base, float k, float t, float wav) {
    return base
        + 0.070 * wav * sin(az * 2.0 + t * (0.42 + k * 0.05) + k * 1.7)
        + 0.038 * wav * sin(az * 3.0 - t * (0.66 + k * 0.04) + k * 0.9)
        + 0.020 * wav * sin(az * 5.0 + t * 1.10 - k * 2.1)
        + 0.010 * sin(az * 9.0 - t * 1.6 + k * 1.3);
}

void main() {
    vec2 uv = gl_FragCoord.xy / uResolution;
    vec2 sp = uv * 2.0 - 1.0;
    float aspect = uResolution.x / uResolution.y;
    float tanV = tan(radians(uFov) * 0.5);
    vec3 rayV = normalize(vec3(sp.x * tanV * aspect, sp.y * tanV, 1.0));
    vec3 d = normalize(rotY(uCameraDir.x) * rotX(uCameraDir.y) * rayV);
    float el = asin(clamp(d.y, -1.0, 1.0));
    float az = atan(d.z, d.x);
    // size of one pixel in elevation (for anti-aliasing); stable away from the poles
    float px = max(fwidth(el), 1e-4);
    float time = uTime * uSpeed;

    vec3 tint = max(uColor, vec3(0.05));

    // --- background: drifting colour wash, brighter low, deep up top
    float wash = 0.5 + 0.5 * sin(az * 2.0 + time * 0.08 + 1.3 * sin(el * 3.0 - time * 0.06));
    vec3 bgA = tint * 0.09 + vec3(0.007, 0.007, 0.015);
    vec3 bgB = max(hueShift(tint, 0.55), vec3(0.0)) * 0.065 + vec3(0.005, 0.005, 0.013);
    vec3 col = mix(bgA, bgB, wash);
    col = mix(col * 1.5, col * 0.42, smoothstep(-0.2, 1.3, el));
    col *= mix(1.0, 0.45, smoothstep(0.0, -0.6, el));
    // faint mist bands drifting slowly
    float mist = noise(vec3(az * 1.2 + time * 0.03, el * 7.0, time * 0.05));
    col += tint * 0.035 * smoothstep(0.45, 0.85, mist) * smoothstep(-0.1, 0.4, el);

    // --- ribbons: 3 depth layers (far -> near), drawn back to front so near ones sit over far ones
    float wav = uScale / 5.0;
    for (int layer = 0; layer < 3; layer++) {
        float L = float(layer);                       // 0 far, 2 near
        float depth = 1.0 - L / 2.0;                  // 1 far, 0 near
        float t = time * (0.22 + 0.10 * L);            // far layers drift slower (parallax)
        float soft = 1.0 + depth * 2.2;                // far layers are softer
        float bright = 0.45 + 0.55 * (1.0 - depth);    // and dimmer
        int count = layer == 2 ? 4 : 5;
        for (int i = 0; i < 5; i++) {
            if (i >= count) break;
            float k = float(i) + L * 5.0;
            float base = -0.04 + float(i) * 0.15 + L * 0.05;
            float y = ribbonY(az, base, k, t, wav);
            // twist: the ribbon turns over along its length
            float twist = sin(az * 3.0 + t * (0.9 + 0.07 * k) + k * 2.3);
            float facing = abs(twist);                 // 1 = flat towards us, 0 = edge-on
            float halfW = (0.010 + 0.024 * facing) * (0.85 + 0.35 * wav) * (1.0 + depth * 0.35);
            float dist = el - y;
            // anti-aliased body: smooth edge exactly one pixel wide (wider when soft / far)
            float edgeAA = px * 1.5 * soft;
            float body = 1.0 - smoothstep(halfW - edgeAA, halfW + edgeAA, abs(dist));
            float across = clamp(dist / halfW, -1.0, 1.0);
            // cloth shading: lit side vs back side as it twists, a soft crease across it
            float lit = twist > 0.0 ? 1.0 : 0.55;
            float crease = 0.75 + 0.25 * (1.0 - across * across);
            // sliding highlight along the ribbon + bright rim when it's edge-on
            float glint = pow(0.5 + 0.5 * sin(az * 4.0 - t * 2.4 + k * 1.3), 18.0) * (0.4 + 0.6 * facing);
            float rim = (1.0 - facing) * exp(-pow(abs(dist) / max(halfW, px), 2.0) * 2.0);
            // colour: neighbouring hues per ribbon, slowly drifting
            vec3 shade = max(hueShift(tint, (float(i) / 4.0 - 0.5) * 0.85 + L * 0.2 + 0.22 * sin(t * 0.5 + k)), vec3(0.015));
            vec3 light = mix(shade, vec3(1.0), 0.6);
            vec3 c = shade * body * lit * crease * (0.55 + 0.45 * facing)
                   + light * (body * glint * 1.6 + rim * 0.7);
            // soft glow around it so overlapping ribbons blend into each other
            float glow = exp(-abs(dist) / (halfW * 4.0 + px * 6.0)) * 0.16 + exp(-abs(dist) / (halfW * 14.0)) * 0.05;
            c += shade * glow;
            // translucent: near ribbons partly cover what's behind them
            col = col * (1.0 - body * 0.35 * (1.0 - depth)) + c * bright;
        }
    }

    // --- twinkling dust drifting upward
    {
        vec3 g = vec3(az * 34.0, el * 34.0 - time * 0.4, 0.0);
        vec3 cell = floor(g);
        float s = hash3(cell);
        if (s > 0.92) {
            vec2 c = cell.xy + vec2(hash3(cell + 1.0), hash3(cell + 2.0));
            float dd = length(g.xy - c);
            float tw = 0.5 + 0.5 * sin(time * 3.0 + s * 70.0);
            col += mix(tint, vec3(1.0), 0.65) * exp(-dd * dd * 45.0) * tw * 0.55 * smoothstep(-0.15, 0.25, el);
        }
    }

    col *= 0.85 + uIntensity * 14.0;
    col = tonemap(col * 1.3);
    col += (hash2(gl_FragCoord.xy + fract(time)) - 0.5) / 255.0;
    col = mix(vec3(0.003, 0.003, 0.01), col, uAlpha);
    fragColor = vec4(col, uAlpha);
}
