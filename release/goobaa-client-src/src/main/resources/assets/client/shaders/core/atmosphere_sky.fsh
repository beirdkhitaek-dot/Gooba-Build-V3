#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// Atmosphere's sky, drawn where the sky is drawn (before the world, so everything see-through in front of it stays):
// Violet Aurora, Cyberspace's starry dark, the grid dome with its horizon line, shooting stars.
//   ModelViewMat   = inverse(projection * camera rotation)
//   ColorModulator = (overlay only 0/1, cyberspace dark 0..1, seconds, sky grid 0..1)
//   TextureMat[1]  = (tint rgb, -), TextureMat[2] = (line colour rgb, shooting stars 0..3)
//   TextureMat[3]  = (-, -, aurora 0/1, planet 0/1)

in vec2 texCoord;

out vec4 fragColor;

const float PI = 3.14159265;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float hash1(float n) {
    return fract(sin(n * 12.9898) * 43758.5453);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
}

vec3 toWorld(vec2 uv, float depth) {
    vec4 p = ModelViewMat * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

// a shooting star: a bright head running along a great circle of the sky with a fading tail behind it
vec3 shootingStars(vec3 dir, float t, float amount, vec3 tint) {
    vec3 acc = vec3(0.0);
    int count = int(clamp(amount * 5.0, 0.0, 15.0));
    float px = 0.0024;
    for (int i = 0; i < 15; i++) {
        if (i >= count) break;
        float fi = float(i);
        float period = 2.4 + hash1(fi * 3.1) * 2.8;
        float clock = t / period + hash1(fi * 7.7);
        float epoch = floor(clock);
        float u = fract(clock) / 0.42;
        if (u > 1.0) continue;
        float s = epoch * 17.0 + fi * 131.0;
        float az = hash1(s + 1.0) * 2.0 * PI, el = mix(0.12, 0.85, hash1(s + 2.0));
        vec3 start = vec3(cos(az) * cos(el), sin(el), sin(az) * cos(el));
        // the direction it flies, across the sky and a little downwards
        vec3 east = normalize(cross(vec3(0.0, 1.0, 0.0), start));
        vec3 north = cross(start, east);
        float heading = hash1(s + 3.0) * 2.0 * PI;
        vec3 travel = normalize(east * cos(heading) + north * (sin(heading) * 0.6 - 0.5));
        vec3 axis = normalize(cross(start, travel));
        float arc = mix(0.35, 0.8, hash1(s + 4.0));
        float head = arc * u;
        float tail = mix(0.12, 0.26, hash1(s + 5.0)) * (1.0 - u * 0.5);
        // where this pixel is along the star's circle, and how far off it
        float off = asin(clamp(dot(dir, axis), -1.0, 1.0));
        vec3 onPlane = normalize(dir - axis * dot(dir, axis));
        float along = atan(dot(onPlane, travel), dot(onPlane, start));
        float fade = smoothstep(0.0, 0.08, u) * (1.0 - smoothstep(0.75, 1.0, u));
        float behind = head - along;
        if (behind > -0.01 && behind < tail) {
            float k = 1.0 - behind / tail;
            float w = px * (0.6 + 1.4 * k);
            acc += mix(tint, vec3(1.0), k * k) * exp(-off * off / (w * w)) * k * 1.1 * fade;
        }
        vec3 hp = start * cos(head) + travel * sin(head);
        float d = acos(clamp(dot(dir, hp), -1.0, 1.0));
        acc += (vec3(1.0) * exp(-d * d / (px * px * 4.0)) * 1.6 + tint * exp(-d * d / (px * px * 40.0)) * 0.5) * fade;
    }
    return acc;
}

vec3 skyBand(vec3 tint) {
    return mix(vec3(0.5, 0.4, 0.82), tint, 0.2);
}

vec2 ring2(vec3 d) {
    // a direction round the horizon as a point on a circle, so noise wraps round without a seam
    float az = atan(d.z, d.x);
    return vec2(cos(az), sin(az));
}

float fbm2(vec2 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p = p * 2.07 + vec2(11.3, 7.9);
        a *= 0.5;
    }
    return v;
}

// Violet Aurora: a deep violet night, curtains of light rising off a white-hot horizon, stars, and a ringed planet
vec3 auroraSky(vec3 dir, float t, vec3 tint, bool planet) {
    float el = asin(clamp(dir.y, -1.0, 1.0));
    float h = max(el, 0.0);
    vec3 band = skyBand(tint);
    // deep navy overhead, indigo in the middle, a soft lilac haze down at the horizon
    vec3 col = mix(band * 0.66, vec3(0.11, 0.08, 0.22), smoothstep(0.0, 0.2, h));
    col = mix(col, vec3(0.018, 0.02, 0.055), smoothstep(0.2, 1.15, h));
    if (el < 0.0) col = mix(band * 0.55, vec3(0.05, 0.025, 0.1), smoothstep(0.0, -0.3, el));
    // the horizon: a thin white-hot line inside a wide soft glow
    col += vec3(0.95, 0.92, 1.0) * exp(-abs(el) / 0.0018) * 0.45 + band * exp(-abs(el) / 0.05) * 0.16;

    // aurora: three layers of curtains, hanging rays brightest at their feet, pink low and violet high
    vec2 rc = ring2(dir);
    vec3 aurora = vec3(0.0);
    for (int L = 0; L < 3; L++) {
        float fl = float(L);
        // the curtain's lower edge folds up and down along the horizon like a hanging ribbon
        float base = 0.05 + 0.04 * fl + 0.16 * (fbm2(rc * 2.6 + vec2(fl * 7.0, t * 0.03)) - 0.5);
        float hang = smoothstep(0.47, 0.68, fbm2(rc * (2.4 + fl) + vec2(t * 0.015 * (fl + 1.0), fl * 3.1)));
        float drift = fbm2(rc * 5.0 + vec2(t * 0.05, fl));
        float rays = noise(rc * (22.0 + 7.0 * fl) + vec2(drift * 4.0, t * 0.12 + fl * 5.0));
        float fine = noise(rc * (70.0 + 11.0 * fl) + vec2(drift * 6.0, t * 0.2));
        rays = 0.45 + 0.4 * rays * rays + 0.15 * fine;
        float rise = el - base;
        float vertical = smoothstep(-0.006, 0.012, rise) * (0.35 + 0.65 * exp(-max(rise, 0.0) / 0.035)) * exp(-max(rise, 0.0) / (0.24 + 0.07 * fl));
        vec3 low = vec3(0.86, 0.66, 0.96), high = mix(vec3(0.5, 0.46, 0.95), tint, 0.25);
        aurora += mix(low, high, smoothstep(0.0, 0.22, rise)) * hang * rays * vertical * (1.0 - 0.22 * fl);
    }
    col += aurora * 0.58;

    // stars, twinkling, only above the horizon
    vec3 sp = dir * 210.0;
    vec3 cell = floor(sp);
    float sh = hash(cell.xy + cell.z * 17.13);
    if (sh > 0.9965 && el > 0.02) {
        float d = length(fract(sp) - 0.5);
        float tw = 0.65 + 0.35 * sin(t * (1.5 + sh * 4.0) + sh * 50.0);
        col += vec3(0.95, 0.9, 1.0) * exp(-d * d * 30.0) * tw * smoothstep(0.02, 0.2, el);
    }

    // the planet, with its ring
    if (planet) {
        vec3 at = normalize(vec3(cos(0.75) * cos(0.52), sin(0.52), sin(0.75) * cos(0.52)));
        if (dot(dir, at) > 0.8) {
            vec3 right = normalize(cross(vec3(0.0, 1.0, 0.0), at));
            vec3 up = cross(at, right);
            float R = 0.085;
            vec2 p = vec2(dot(dir, right), dot(dir, up)) / R;
            float r = length(p);
            float ca = cos(-0.38), sa = sin(-0.38);
            vec2 q = vec2(ca * p.x - sa * p.y, sa * p.x + ca * p.y);
            float rr = length(vec2(q.x, q.y / 0.27));
            float ringBands = 0.55 + 0.45 * sin(rr * 26.0) * sin(rr * 7.0 + 1.0);
            float ringA = smoothstep(1.32, 1.4, rr) * (1.0 - smoothstep(2.1, 2.2, rr)) * (0.45 + 0.4 * ringBands) * (1.0 - smoothstep(1.62, 1.66, rr) * (1.0 - smoothstep(1.7, 1.74, rr)) * 0.8);
            vec3 ringC = mix(vec3(0.62, 0.48, 0.95), vec3(0.95, 0.85, 1.0), ringBands);
            // the back half of the ring, behind the planet
            if (q.y > 0.0) col = mix(col, ringC, ringA * 0.85);
            // a soft glow of atmosphere round it
            col += band * exp(-max(r - 1.0, 0.0) / 0.12) * 0.35 * step(1.0, r);
            if (r < 1.0) {
                vec3 n = vec3(p, sqrt(1.0 - r * r));
                vec3 light = normalize(vec3(-0.65, 0.45, 0.62));
                float lit = smoothstep(-0.15, 0.55, dot(n, light));
                float surf = fbm2(p * 2.6 + n.xy * 1.5 + vec2(3.0, 1.0));
                float spots = smoothstep(0.55, 0.7, fbm2(p * 5.0 + vec2(9.0, 2.0)));
                vec3 ground = mix(vec3(0.9, 0.86, 0.98), vec3(0.5, 0.44, 0.66), surf * 0.9 + spots * 0.35);
                vec3 planetC = ground * (0.06 + 1.0 * lit) + band * pow(1.0 - n.z, 3.0) * 0.6;
                col = mix(col, planetC, smoothstep(1.0, 0.985, r));
            }
            // the front half crosses in front of it
            if (q.y <= 0.0) col = mix(col, ringC, ringA * 0.9);
        }
    }
    return col;
}

void main() {
    vec3 dir = normalize(toWorld(texCoord, 1.0));
    float t = ColorModulator.z;
    vec3 tint = TextureMat[1].rgb;
    vec3 lineColor = TextureMat[2].rgb;
    float az = atan(dir.z, dir.x) / (2.0 * PI) * 24.0;
    float el = asin(clamp(dir.y, -1.0, 1.0));
    float ge = el / (PI / 18.0);
    float wa = min(fwidth(az), fwidth(az + 0.5 - floor(az + 0.5)));
    float we = fwidth(ge);
    bool overlay = ColorModulator.x > 0.5;

    vec3 col = vec3(0.0);
    if (!overlay) {
        col = TextureMat[3].z > 0.5 ? auroraSky(dir, t, tint, TextureMat[3].w > 0.5) : vec3(0.02, 0.012, 0.04);
        // Cyberspace: a starry dark with a violet glow low down
        float dark = ColorModulator.y;
        if (dark > 0.0) {
            float stars = step(0.9975, hash(floor(vec2(atan(dir.z, dir.x) * 300.0, asin(dir.y) * 300.0))));
            vec3 space = mix(vec3(0.02, 0.012, 0.04), tint * 0.12, smoothstep(0.35, -0.05, dir.y)) + vec3(stars) * 0.8;
            col = mix(col, space, dark);
        }
    }
    float grid = ColorModulator.w;
    if (grid > 0.0) {
        float a1 = abs(fract(az) - 0.5);
        float da = 0.5 - a1;
        float de = 0.5 - abs(fract(ge) - 0.5);
        float lines = max(1.0 - smoothstep(0.4 * wa, 1.4 * wa, da), el > 0.02 ? 1.0 - smoothstep(0.4 * we, 1.4 * we, de) : 0.0);
        lines *= smoothstep(-0.02, 0.06, el) * (1.0 - smoothstep(1.1, 1.45, el));
        float horizon = exp(-abs(el) / 0.0035) + 0.35 * exp(-abs(el) / 0.05);
        col += mix(lineColor, vec3(1.0), 0.35) * (lines * 0.32 + horizon * 0.55) * grid;
    }
    float amount = TextureMat[2].w;
    if (amount > 0.0) col += shootingStars(dir, t, amount, mix(lineColor, vec3(1.0), 0.2));
    fragColor = vec4(col, 1.0);
}
