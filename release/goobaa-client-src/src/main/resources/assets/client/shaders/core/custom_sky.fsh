#version 330

#ifndef SKY
#define SKY 0
#endif

// Mexican Finder - Custom Sky. Fully procedural space skies, drawn in the vanilla sky pass.

layout(std140) uniform SkyData {
    mat4 InvViewProj;
    vec4 Params;   // x: time, y: opacity (for fades), z: brightness, w: noise octaves
    vec4 Toggles;  // x: meteors, y: ships, z: star density, w: comets
    vec4 Anim;     // x: sky rotation angle, y: ship time, z: meteor time, w: satellites
    vec4 Event;    // x: slim arms, y: skin rocket on, z: rocket flight time, w: rocket heading
};

uniform sampler2D NoiseTex;    // 256x256 value noise, linear + repeat
uniform sampler2D SkinAtlas;   // 64x64 skin at (0,0), rocket text at y 64..96, nametag at y 96..128

in vec2 ndcPos;

out vec4 fragColor;

const float PI = 3.14159265;
const float TAU = 6.28318531;

// ------------------------------------------------------------------ hashing / noise

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

vec3 hash31(float p) {
    vec3 p3 = fract(vec3(p) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xxy + p3.yzz) * p3.zyx);
}

float hash13(vec3 p3) {
    p3 = fract(p3 * 0.1031);
    p3 += dot(p3, p3.zyx + 31.32);
    return fract((p3.x + p3.y) * p3.z);
}

vec3 hash33(vec3 p3) {
    p3 = fract(p3 * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yxz + 33.33);
    return fract((p3.xxy + p3.yxx) * p3.zyx);
}

// Value noise from a 256x256 texture: one bilinear fetch gives two z-slices (G is R shifted by 37,17).
float noise(vec3 x) {
    vec3 p = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    vec2 uv = (p.xy + vec2(37.0, 17.0) * p.z) + f.xy;
    vec2 rg = textureLod(NoiseTex, (uv + 0.5) / 256.0, 0.0).yx;
    return mix(rg.x, rg.y, f.z);
}
const mat3 OCT_ROT = mat3(0.00, 0.80, 0.60, -0.80, 0.36, -0.48, -0.60, -0.48, 0.64);

float fbm(vec3 p, int oct) {
    float v = 0.0;
    float a = 0.5;
    float sum = 0.0;
    for (int i = 0; i < 8; i++) {
        if (i >= oct) break;
        v += a * noise(p);
        sum += a;
        p = OCT_ROT * p * 2.02 + vec3(1.7, 9.2, 4.3);
        a *= 0.5;
    }
    return v / max(sum, 0.001);
}

// ------------------------------------------------------------------ geometry helpers

mat3 rotAxis(vec3 a, float ang) {
    float s = sin(ang);
    float c = cos(ang);
    float oc = 1.0 - c;
    return mat3(oc * a.x * a.x + c, oc * a.x * a.y + a.z * s, oc * a.z * a.x - a.y * s,
                oc * a.x * a.y - a.z * s, oc * a.y * a.y + c, oc * a.y * a.z + a.x * s,
                oc * a.z * a.x + a.y * s, oc * a.y * a.z - a.x * s, oc * a.z * a.z + c);
}

void basis(vec3 n, out vec3 t, out vec3 b) {
    vec3 up = abs(n.y) < 0.99 ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0);
    t = normalize(cross(up, n));
    b = cross(n, t);
}

vec2 cubeUV(vec3 d, out float face) {
    vec3 a = abs(d);
    if (a.x >= a.y && a.x >= a.z) {
        face = d.x > 0.0 ? 0.0 : 1.0;
        return d.yz / a.x;
    }
    if (a.y >= a.z) {
        face = d.y > 0.0 ? 2.0 : 3.0;
        return d.xz / a.y;
    }
    face = d.z > 0.0 ? 4.0 : 5.0;
    return d.xy / a.z;
}

vec3 cubeDir(vec2 uv, float face) {
    vec3 v;
    if (face < 0.5) v = vec3(1.0, uv);
    else if (face < 1.5) v = vec3(-1.0, uv);
    else if (face < 2.5) v = vec3(uv.x, 1.0, uv.y);
    else if (face < 3.5) v = vec3(uv.x, -1.0, uv.y);
    else if (face < 4.5) v = vec3(uv, 1.0);
    else v = vec3(uv, -1.0);
    return normalize(v);
}

float sdTri(vec2 p, vec2 p0, vec2 p1, vec2 p2) {
    vec2 e0 = p1 - p0;
    vec2 e1 = p2 - p1;
    vec2 e2 = p0 - p2;
    vec2 v0 = p - p0;
    vec2 v1 = p - p1;
    vec2 v2 = p - p2;
    vec2 pq0 = v0 - e0 * clamp(dot(v0, e0) / dot(e0, e0), 0.0, 1.0);
    vec2 pq1 = v1 - e1 * clamp(dot(v1, e1) / dot(e1, e1), 0.0, 1.0);
    vec2 pq2 = v2 - e2 * clamp(dot(v2, e2) / dot(e2, e2), 0.0, 1.0);
    float s = sign(e0.x * e2.y - e0.y * e2.x);
    vec2 d = min(min(vec2(dot(pq0, pq0), s * (v0.x * e0.y - v0.y * e0.x)),
                     vec2(dot(pq1, pq1), s * (v1.x * e1.y - v1.y * e1.x))),
                     vec2(dot(pq2, pq2), s * (v2.x * e2.y - v2.y * e2.x)));
    return -sqrt(d.x) * sign(d.y);
}

float sdBox(vec2 p, vec2 b) {
    vec2 d = abs(p) - b;
    return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0);
}

float sdTaper(vec2 p, vec2 a, vec2 b, float ra, float rb) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0);
    return length(pa - ba * h) - mix(ra, rb, h);
}

float smin(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

// ------------------------------------------------------------------ stars

vec3 starColor(float h) {
    vec3 c = mix(vec3(0.62, 0.74, 1.0), vec3(1.0, 0.98, 0.95), smoothstep(0.0, 0.45, h));
    c = mix(c, vec3(1.0, 0.86, 0.64), smoothstep(0.55, 0.85, h));
    c = mix(c, vec3(1.0, 0.64, 0.45), smoothstep(0.92, 1.0, h));
    return c;
}

// Screen-space derivatives of the view direction (set in main) for star supersampling.
vec3 gDx;
vec3 gDy;

vec3 starLayer(vec3 d, float px, float scale, float prob, float size, float bright, float t, float seed, float spikes) {
    float face;
    vec2 uv = cubeUV(d, face);
    vec2 cell = floor(uv * scale);
    vec3 h = hash33(vec3(cell, face * 13.0 + seed * 71.0));
    if (h.x > prob) return vec3(0.0);
    vec3 j = hash33(vec3(cell + 19.19, face * 7.0 + seed * 31.0));
    vec2 sc = (cell + 0.3 + 0.4 * j.xy) / scale;
    vec3 o = d - cubeDir(sc, face);
    float base = size * (0.5 + 0.8 * h.y);
    float s = min(max(base, px * 0.42), 0.17 / scale);
    float energy = clamp(base * base / (s * s), 0.0, 1.5);
    float r2 = dot(o, o);
    float core = exp(-r2 / (s * s));
    float tw = 0.72 + 0.28 * sin(t * (0.7 + 2.3 * j.z) + h.y * 50.0);
    vec3 c = starColor(h.z) * bright * (0.3 + 0.7 * h.y * h.y);
    vec3 res = c * core * tw * energy;
    res += c * exp(-r2 / (s * s * 5.0)) * 0.05 * tw * energy;
    if (spikes > 0.5) {
        vec2 du = abs(uv - sc);
        float lim = 0.3 / scale;
        float w = s * 0.22;
        float sx = exp(-du.x / (s * 2.2)) * exp(-du.y * du.y / (w * w));
        float sy = exp(-du.y / (s * 2.2)) * exp(-du.x * du.x / (w * w));
        float fade = smoothstep(lim, lim * 0.4, max(du.x, du.y));
        res += c * (sx + sy) * 0.4 * tw * fade * h.y;
        res += c * exp(-r2 / (s * s * 8.0)) * 0.12 * tw * fade;
    }
    return res;
}

vec3 starField(vec3 d, float px, float t) {
    float dens = Toggles.z;
    vec3 s = starLayer(d, px, 95.0, 0.32 * dens, 0.0007, 0.9, t, 1.0, 0.0);
    s += starLayer(d, px, 48.0, 0.18 * dens, 0.001, 1.5, t, 2.0, 0.0);
    s += starLayer(d, px, 20.0, 0.10 * dens, 0.0015, 3.0, t, 3.0, 1.0);
    s += starLayer(d, px, 190.0, 0.4 * dens, 0.00045, 0.65, t, 4.0, 0.0);
    s += starLayer(d, px, 330.0, 0.35 * dens, 0.0003, 0.45, t, 5.0, 0.0);
    return s;
}

// All stars render at 4K quality: below 4K pixel density each pixel takes 4 rotated-grid sub-samples,
// the same as rendering the stars at 4K and downscaling, so every star stays a crisp pin-point.
vec3 stars(vec3 d, float px, float t, float vis) {
    if (px < 0.0009) return starField(d, px, t) * vis;
    float sp = px * 0.5;
    vec3 acc = starField(normalize(d + gDx * 0.125 + gDy * 0.375), sp, t);
    acc += starField(normalize(d + gDx * 0.375 - gDy * 0.125), sp, t);
    acc += starField(normalize(d - gDx * 0.125 - gDy * 0.375), sp, t);
    acc += starField(normalize(d - gDx * 0.375 + gDy * 0.125), sp, t);
    return acc * 0.25 * vis;
}
// ------------------------------------------------------------------ nebula / galaxy

vec3 nebula(vec3 p, int oct, float t, vec3 c1, vec3 c2, vec3 c3, out float dust) {
    float drift = t * 0.015;
    int warpOct = max(oct - 2, 2);
    float qx = fbm(p + vec3(0.0, drift, 0.0), warpOct);
    float qy = fbm(p + vec3(5.2, 1.3, 2.8 - drift), warpOct);
    float n = fbm(p + 2.4 * vec3(qx, qy, qx - qy), oct);
    float n2 = fbm(p * 2.1 + vec3(qy, qx, 0.0) * 1.6 + 11.0, max(oct - 1, 2));
    float mask = smoothstep(0.26, 0.56, fbm(p * 0.45 + 7.3, 2));
    float den = smoothstep(0.34, 0.74, n) * mask;
    vec3 col = mix(c1, c2, smoothstep(0.3, 0.72, n2)) * den;
    col += c3 * pow(smoothstep(0.55, 0.88, n), 3.0) * 1.4 * mask;
    dust = smoothstep(0.52, 0.72, n2) * smoothstep(0.3, 0.55, n) * mask;
    col *= 1.0 - dust * 0.75;
    return col;
}

vec3 galaxyBand(vec3 d, vec3 nrm, vec3 coreDir, vec3 armCol, vec3 coreCol, int oct, out float dust) {
    float h = dot(d, nrm);
    float band = exp(-h * h / 0.035);
    float ca = acos(clamp(dot(d, coreDir), -1.0, 1.0));
    float core = exp(-ca * ca / 0.22);
    float n = fbm(d * 3.2 + 7.0, oct);
    float n2 = fbm(d * 6.5 + 3.0, oct);
    vec3 col = mix(armCol, coreCol, core) * band * (0.25 + 0.95 * n);
    col += coreCol * core * band * 1.5;
    col += mix(coreCol, vec3(1.0), 0.5) * exp(-ca * ca / 0.02) * exp(-h * h / 0.006) * 1.4;
    dust = smoothstep(0.46, 0.66, n2) * exp(-h * h / 0.004);
    col *= 1.0 - dust * 0.85;
    return col;
}

vec3 spiralGalaxy(vec3 d, vec3 c, float size, float tilt, float spin, float t) {
    if (dot(d, c) < cos(size * 1.6)) return vec3(0.0);
    vec3 T;
    vec3 B;
    basis(c, T, B);
    vec2 p = vec2(dot(d, T), dot(d, B)) / size;
    float ca = cos(spin);
    float sa = sin(spin);
    p = vec2(ca * p.x - sa * p.y, sa * p.x + ca * p.y);
    p.y /= tilt;
    float r = length(p);
    float a = atan(p.y, p.x);
    float arms = pow(0.5 + 0.5 * cos(2.0 * (a - log(r + 0.04) * 2.6) - t * 0.01), 2.5);
    float disk = exp(-r * 3.2);
    float core = exp(-r * r * 45.0);
    vec3 col = vec3(0.55, 0.65, 1.0) * arms * disk * 0.9 + vec3(1.0, 0.86, 0.7) * core * 1.6 + vec3(0.6, 0.5, 0.9) * disk * 0.15;
    return col * smoothstep(1.3, 0.6, r);
}

// ------------------------------------------------------------------ suns / planets

float craters(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    float res = 0.0;
    for (int z = -1; z <= 1; z++) {
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                vec3 g = vec3(float(x), float(y), float(z));
                vec3 o = hash33(i + g);
                if (o.y > 0.55) continue;
                float k = length(g + o - f) / (0.18 + 0.22 * o.x);
                float bowl = smoothstep(1.0, 0.55, k);
                float rim = smoothstep(0.7, 1.0, k) * smoothstep(1.35, 1.0, k);
                res += rim * 0.22 - bowl * 0.3;
            }
        }
    }
    return res;
}

vec3 sunGlow(vec3 d, float px, vec3 c, float rad, vec3 color) {
    float ang = acos(clamp(dot(d, c), -1.0, 1.0));
    float disk = smoothstep(rad + px, rad - px, ang);
    float limb = sqrt(max(1.0 - (ang / rad) * (ang / rad), 0.0));
    vec3 col = mix(color, vec3(1.0), 0.55) * disk * (1.6 + 1.6 * limb);
    col += color * exp(-max(ang - rad, 0.0) / (rad * 0.5)) * 1.1 * (1.0 - disk);
    col += color * exp(-ang / (rad * 5.0)) * 0.3;
    col += color * exp(-ang * 2.2) * 0.07;
    return col;
}

void drawPlanet(inout vec3 col, vec3 d, float px, float t, vec3 c, float angR, vec3 L,
                vec3 colA, vec3 colB, vec3 colC, vec3 atmo, float atmoStr,
                float bandFreq, float seed, int kind, float ringOn, vec3 axis, vec3 ringCol) {
    float dc = dot(d, c);
    float reach = angR * (ringOn > 0.5 ? 2.6 : 1.7);
    if (dc < cos(min(reach, 1.5))) return;
    float s = sin(angR);
    float ang = acos(clamp(dc, -1.0, 1.0));
    float cover = smoothstep(angR + px, angR - px, ang);
    float disc = dc * dc - (1.0 - s * s);
    float tHit = dc - sqrt(max(disc, 0.0));
    vec3 n = normalize(d * tHit - c);

    vec3 shade = vec3(0.0);
    vec3 emit = vec3(0.0);
    if (cover > 0.0) {
        vec3 pn = rotAxis(axis, t * 0.06 + seed) * n;
        float lat = dot(pn, axis);
        vec3 surf;
        if (kind == 0) {
            float turb = fbm(pn * vec3(2.5, 7.0, 2.5) + seed * 3.0, 5) - 0.5;
            float band = sin(lat * bandFreq + turb * 6.0);
            surf = mix(colA, colB, 0.5 + 0.5 * band);
            float fine = fbm(pn * 9.0 + seed, 4);
            surf = mix(surf, colC, smoothstep(0.55, 0.8, fine) * 0.35);
            float spot = smoothstep(0.26, 0.12, length((pn - normalize(vec3(0.6, -0.28, 0.75))) * vec3(1.0, 2.4, 1.0)));
            surf = mix(surf, colC * 1.1, spot * 0.75);
        } else if (kind == 1) {
            float n1 = fbm(pn * 2.6 + seed * 5.0, 5);
            float n2 = fbm(pn * 7.0 + seed * 3.0, 4);
            surf = mix(colA, colB, smoothstep(0.32, 0.68, n1));
            surf *= 0.85 + 0.3 * n2;
            float cr = craters(pn * 5.0 + seed * 7.0) + craters(pn * 11.0 + seed * 3.0) * 0.5;
            surf *= 1.0 + cr;
            surf = mix(surf, colC, smoothstep(0.62, 0.78, n2) * 0.25);
        } else if (kind == 2) {
            float n1 = fbm(pn * 2.5 + seed * 5.0, 5);
            surf = mix(colA, colB, smoothstep(0.35, 0.7, n1));
            float ridge = 1.0 - abs(noise(pn * 7.0 + seed) * 2.0 - 1.0);
            surf += colC * pow(ridge, 14.0) * 0.7;
            surf = mix(surf, vec3(0.94, 0.93, 1.0), smoothstep(0.65, 0.85, abs(lat)) * 0.7);
        } else {
            float n1 = fbm(pn * 3.0 + seed * 5.0, 5);
            surf = mix(colA, colB, smoothstep(0.3, 0.7, n1));
            float r1 = 1.0 - abs(fbm(pn * 4.0 + seed * 2.0, 3) * 2.0 - 1.0);
            float r2 = 1.0 - abs(noise(pn * 14.0 + seed) * 2.0 - 1.0);
            float lava = pow(r1, 9.0) * 1.3 + pow(r2, 16.0) * 0.5;
            emit = colC * lava * (0.8 + 0.2 * sin(t * 1.5 + n1 * 12.0));
        }
        float ndl = dot(n, L);
        float lit = smoothstep(-0.12, 0.55, ndl);
        float facing = clamp(dot(n, -d), 0.0, 1.0);
        shade = surf * (0.012 + 1.1 * lit) * mix(0.55, 1.0, pow(facing, 0.35));
        shade += atmo * pow(1.0 - facing, 2.5) * atmoStr * smoothstep(-0.3, 0.5, ndl);
        shade += emit * mix(1.0, 0.55, lit);
    }

    vec4 ring = vec4(0.0);
    float tRing = 1e9;
    if (ringOn > 0.5) {
        float dn = dot(d, axis);
        if (abs(dn) > 1e-4) {
            float tr = dot(c, axis) / dn;
            if (tr > 0.0) {
                vec3 hp = d * tr - c;
                float rho = length(hp) / s;
                float aa = px * tr / (s * max(abs(dn), 0.03));
                float dens = smoothstep(1.35 - aa, 1.39 + aa, rho) * smoothstep(2.35 + aa, 2.27 - aa, rho);
                if (dens > 0.0) {
                    float bands = 0.6 + 0.4 * sin(rho * 42.0 + sin(rho * 11.0) * 2.0);
                    bands = mix(bands, 0.6, clamp(aa * 42.0 / PI, 0.0, 1.0));
                    float gap = 1.0 - 0.85 * smoothstep(0.05 + aa, 0.0, abs(rho - 1.95));
                    dens *= bands * gap * mix(0.5, 1.0, smoothstep(1.35, 1.75, rho));
                    float along = dot(hp, L);
                    float perp = length(hp - L * along);
                    float shadow = along < 0.0 ? smoothstep(s * 0.97, s * 1.03, perp) : 1.0;
                    ring = vec4(ringCol * (0.06 + 0.95 * shadow) * (0.75 + 0.25 * bands), clamp(dens * 0.9, 0.0, 1.0));
                    tRing = tr;
                }
            }
        }
        if (cover > 0.0) {
            vec3 P = d * tHit;
            float ln = dot(L, axis);
            if (abs(ln) > 1e-3) {
                float ts = dot(c - P, axis) / ln;
                if (ts > 0.0) {
                    float rho2 = length(P + L * ts - c) / s;
                    shade *= 1.0 - smoothstep(1.35, 1.45, rho2) * smoothstep(2.35, 2.25, rho2) * 0.55;
                }
            }
        }
    }

    bool ringFront = tRing < tHit || cover <= 0.0;
    if (!ringFront) col = mix(col, ring.rgb, ring.a);
    col = mix(col, shade, cover);
    if (ringFront) col = mix(col, ring.rgb, ring.a);

    float hd = max(ang - angR, 0.0) / angR;
    vec3 outward = d - c * dc;
    float ol = length(outward);
    float lf = ol > 1e-5 ? smoothstep(-0.5, 0.7, dot(outward / ol, L)) : 0.5;
    col += atmo * exp(-hd * 11.0) * atmoStr * 0.7 * lf * (1.0 - cover);
}

// ------------------------------------------------------------------ meteors / comets

// style: 0 shooting stars, 1 glittering ice, 2 curved (gravity), 3 radiant shower, 4 fireballs
vec3 meteors(vec3 d, float px, float t, float rate, vec3 tailCol, float count, int style) {
    vec3 acc = vec3(0.0);
    float fire = style == 4 ? 1.0 : 0.0;
    vec3 radiant = normalize(vec3(0.3, 0.75, -0.4));
    for (int i = 0; i < 12; i++) {
        float fi = float(i);
        if (fi >= count) break;
        float period = (2.5 + hash11(fi * 3.7 + 1.0) * 5.0) / rate;
        if (style == 3) period *= 0.7;
        float tt = t + hash11(fi * 9.1 + 0.3) * period;
        float k = floor(tt / period);
        float life = tt - k * period;
        float dur = 0.8 + hash11(k * 1.31 + fi * 7.7) * 0.9 + fire * 0.8;
        if (style == 3) dur *= 0.6;
        if (life > dur) continue;
        float lf = life / dur;
        vec3 h = hash31(k * 12.9898 + fi * 78.233);
        vec3 s;
        vec3 v;
        vec3 sq = style == 3 ? normalize(radiant + (h - 0.5) * vec3(0.9, 0.5, 0.9)) : normalize(vec3(h.x * 2.0 - 1.0, 0.3 + h.y * 0.65, h.z * 2.0 - 1.0));
        if (dot(d, sq) < 0.6) continue;
        if (style == 3) {
            s = normalize(radiant + (h - 0.5) * vec3(0.9, 0.5, 0.9));
            v = s - radiant * dot(s, radiant);
            float vl = length(v);
            v = vl > 1e-3 ? v / vl : normalize(cross(s, vec3(0.0, 1.0, 0.0)));
        } else {
            s = normalize(vec3(h.x * 2.0 - 1.0, 0.3 + h.y * 0.65, h.z * 2.0 - 1.0));
            vec3 dn = normalize(vec3(0.0, -1.0, 0.0) - s * dot(vec3(0.0, -1.0, 0.0), s));
            vec3 side = cross(s, dn);
            v = normalize(dn * 0.75 + side * (hash11(k + fi * 3.3) - 0.5) * 2.2);
        }
        vec3 nrm = cross(s, v);
        float x = dot(d, s);
        if (x <= 0.0) continue;
        float phi = atan(dot(d, v), x);
        float z = dot(d, nrm);
        float total = style == 3 ? 0.2 + h.z * 0.2 : 0.3 + h.z * 0.35;
        float theta = lf * total;
        float tailLen = (0.1 + 0.08 * h.y) * (1.0 + fire * 0.6) * (style == 3 ? 0.6 : 1.0);
        float behind = theta - phi;
        float w = (style == 3 ? 0.0008 : 0.0011 + fire * 0.0018) + px * 0.6;
        if (style == 2) z -= (hash11(k * 2.7 + fi) - 0.5) * 7.0 * max(behind, 0.0) * max(behind, 0.0);
        if (behind < -w * 4.0 || behind > tailLen || abs(z) > w * 8.0) continue;
        float fade = smoothstep(0.0, 0.12, lf) * smoothstep(1.0, 0.75, lf);
        float along = clamp(behind / tailLen, 0.0, 1.0);
        float ww = w * (1.0 - along * 0.6);
        float tail = behind >= 0.0 ? pow(1.0 - along, 2.0) * exp(-z * z / (ww * ww)) * smoothstep(0.0, 0.02, phi) : 0.0;
        float head = exp(-(behind * behind + z * z) / (w * w * 3.0));
        vec3 c = tailCol * tail * 1.4 + vec3(1.0, 0.96, 0.95) * head * 3.0;
        if (style == 1) {
            float glit = smoothstep(0.78, 0.95, noise(vec3(behind * 320.0, z * 1400.0, t * 9.0 + fi * 7.0)));
            c += vec3(0.85, 0.92, 1.0) * glit * exp(-z * z / (ww * ww * 9.0)) * (1.0 - along) * 2.4 * step(0.0, behind);
        } else if (style == 2) {
            c += tailCol * exp(-z * z / (ww * ww * 12.0)) * pow(1.0 - along, 3.0) * 0.35 * step(0.0, behind);
        } else if (style == 4) {
            vec3 fireCol = mix(vec3(1.0, 0.85, 0.5), tailCol, smoothstep(0.0, 0.5, along));
            fireCol = mix(fireCol, vec3(0.3, 0.1, 0.3), smoothstep(0.5, 1.0, along));
            c = fireCol * tail * 2.0 + vec3(1.0, 0.92, 0.75) * head * 4.0;
            float spark = smoothstep(0.75, 0.95, noise(vec3(behind * 260.0 + t * 6.0, z * 900.0, fi * 13.0)));
            c += mix(vec3(1.0, 0.75, 0.4), tailCol, 0.4) * spark * exp(-z * z / (ww * ww * 6.0)) * (1.0 - along) * 2.0 * step(0.0, behind);
        }
        acc += c * fade;
    }
    return acc;
}

vec3 comet(vec3 d, float px, vec3 c, vec3 sunDir, float t, vec3 ionCol, vec3 dustCol) {
    float dc = dot(d, c);
    if (dc < 0.6) return vec3(0.0);
    float reachFade = smoothstep(0.6, 0.85, dc);
    vec3 a = normalize(-sunDir + c * dot(sunDir, c));
    vec3 b = cross(c, a);
    vec2 p = vec2(dot(d, a), dot(d, b));
    float r2 = dot(p, p);
    float w0 = 0.003 + px;
    vec3 col = vec3(0.92, 0.97, 1.0) * (exp(-r2 / (w0 * w0)) * 2.5 + exp(-r2 / 0.0003) * 0.35);
    float x = p.x;
    if (x > 0.0) {
        float wi = 0.003 + x * 0.04;
        float ion = exp(-p.y * p.y / (wi * wi)) * exp(-x * 4.0) * (0.65 + 0.35 * noise(vec3(x * 25.0 - t * 0.4, p.y * 60.0, 2.0)));
        float yc = p.y + x * x * 1.6;
        float wd = 0.005 + x * 0.11;
        float dust = exp(-yc * yc / (wd * wd)) * exp(-x * 3.0) * 0.55;
        col += (ionCol * ion * 1.3 + dustCol * dust) * reachFade;
    }
    return col;
}

vec3 horizonHaze(vec3 d, vec3 c) {
    return c * exp(-abs(d.y) * 7.0) * 0.55;
}

vec3 satellites(vec3 d, float px, float t) {
    vec3 acc = vec3(0.0);
    for (int i = 0; i < 5; i++) {
        float fi = float(i);
        float period = 35.0 + hash11(fi * 4.3 + 2.0) * 30.0;
        float tt = t + hash11(fi * 7.9 + 0.5) * period;
        float k = floor(tt / period);
        float ph = tt / period - k;
        vec3 r = hash31(k * 5.13 + fi * 9.71 + 40.0);
        float yaw = r.x * TAU;
        float elev = 0.35 + r.y * 0.8;
        vec3 start = normalize(vec3(cos(yaw) * cos(elev), sin(elev), sin(yaw) * cos(elev)));
        vec3 side = normalize(cross(vec3(0.0, 1.0, 0.0), start));
        vec3 up = cross(start, side);
        vec3 head = normalize(side + up * (r.z - 0.5) * 1.6);
        float arc = (ph - 0.5) * 2.6;
        vec3 pos = start * cos(arc) + head * sin(arc);
        vec3 o = d - pos;
        float w = 0.0009 + px * 0.6;
        float flash = smoothstep(0.06, 0.0, abs(fract(t * 0.45 + fi * 0.37) - 0.5) - 0.44);
        float fade = smoothstep(0.0, 0.08, ph) * smoothstep(1.0, 0.92, ph);
        acc += vec3(0.85, 0.92, 1.0) * exp(-dot(o, o) / (w * w)) * (0.45 + 2.5 * flash) * fade;
    }
    return acc;
}

// ------------------------------------------------------------------ ships / station

float shipShape(vec2 p, int design, float t) {
    vec2 q = vec2(p.x, abs(p.y));
    if (design == 0) {
        float body = sdTaper(p, vec2(-0.85, 0.0), vec2(0.95, 0.0), 0.15, 0.03);
        float wing = sdTri(q, vec2(0.25, 0.06), vec2(-0.55, 0.78), vec2(-0.68, 0.06));
        float fin = sdTri(q, vec2(-0.45, 0.05), vec2(-0.9, 0.36), vec2(-0.9, 0.05));
        float pod = sdTaper(q, vec2(-0.75, 0.62), vec2(-0.2, 0.62), 0.045, 0.03);
        return smin(smin(body, wing, 0.05), min(fin, pod), 0.03);
    }
    if (design == 1) {
        float hull = sdTri(p, vec2(1.7, 0.0), vec2(-1.1, 0.62), vec2(-1.1, -0.62));
        float spine = sdBox(p - vec2(-0.2, 0.0), vec2(0.95, 0.12));
        float tower = sdBox(p - vec2(-0.6, 0.0), vec2(0.2, 0.3));
        float pods = sdBox(q - vec2(-0.85, 0.66), vec2(0.3, 0.09));
        return min(min(hull, spine), min(tower, pods));
    }
    if (design == 2) {
        float disc = (length(p / vec2(1.0, 0.2)) - 1.0) * 0.2;
        float dome = max(length(p - vec2(0.0, 0.05)) - 0.36, 0.05 - p.y);
        float base = (length((p - vec2(0.0, -0.13)) / vec2(0.42, 0.1)) - 1.0) * 0.1;
        return min(min(disc, dome), base);
    }
    if (design == 3) {
        float hull = sdTaper(p, vec2(-1.2, 0.0), vec2(1.45, 0.0), 0.13, 0.015);
        float fin = sdTri(q, vec2(-0.25, 0.05), vec2(-1.1, 0.6), vec2(-1.18, 0.05));
        float canard = sdTri(q, vec2(0.55, 0.04), vec2(0.18, 0.3), vec2(0.08, 0.04));
        return smin(hull, min(fin, canard), 0.03);
    }
    if (design == 4) {
        float a = t * 1.2;
        vec2 r = vec2(cos(a) * p.x - sin(a) * p.y, sin(a) * p.x + cos(a) * p.y);
        float ring = abs(length(r) - 0.78) - 0.1;
        float core = length(r) - 0.26;
        float strut = 1e9;
        for (int k = 0; k < 3; k++) {
            float sa = float(k) * 2.0944;
            strut = min(strut, sdTaper(r, vec2(0.0), vec2(cos(sa), sin(sa)) * 0.75, 0.05, 0.025));
        }
        return min(ring, min(core, strut));
    }
    if (design == 5) {
        float spine = sdBox(p - vec2(-0.3, 0.0), vec2(0.82, 0.06));
        vec2 rq = vec2(mod(p.x + 1.05, 0.42) - 0.21, p.y);
        float boxes = max(sdBox(rq, vec2(0.17, 0.26)), sdBox(p - vec2(-0.42, 0.0), vec2(0.63, 1.0)));
        float cab = sdBox(p - vec2(0.6, 0.0), vec2(0.2, 0.15)) - 0.03;
        float nose = sdTri(p, vec2(1.02, 0.0), vec2(0.8, 0.17), vec2(0.8, -0.17));
        float eng = sdBox(q - vec2(-1.08, 0.14), vec2(0.08, 0.06));
        return min(min(spine, boxes), min(min(cab, nose), eng));
    }
    float wing = sdTri(q, vec2(0.95, 0.0), vec2(-0.55, 0.95), vec2(-0.3, 0.0));
    float body = (length(p / vec2(0.75, 0.22)) - 1.0) * 0.22;
    float tail = sdTaper(p, vec2(-0.3, 0.0), vec2(-1.45, 0.0), 0.06, 0.008);
    return smin(min(wing, tail), body, 0.06);
}

bool shipEngine(int design, int i, out vec2 ep, out float gk) {
    gk = 0.1;
    ep = vec2(0.0);
    if (design == 0) { ep = vec2(-0.86, 0.0); gk = 0.11; return i == 0; }
    if (design == 1) { ep = vec2(-1.12, (float(i) - 1.0) * 0.36); gk = 0.15; return true; }
    if (design == 3) { ep = vec2(-1.2, i == 0 ? 0.1 : -0.1); gk = 0.08; return i < 2; }
    if (design == 5) { ep = vec2(-1.17, i == 0 ? 0.14 : -0.14); gk = 0.1; return i < 2; }
    if (design == 6) { ep = vec2(-0.42, i == 0 ? 0.12 : -0.12); gk = 0.08; return i < 2; }
    return false;
}

void drawShipAt(inout vec3 col, vec3 d, float px, float t, float seed, float size, vec3 cs, vec3 hd, float fade,
                vec3 hullCol, vec3 engCol, int design, vec3 L);

void drawShip(inout vec3 col, vec3 d, float px, float t, float seed, float size, float period,
              vec3 hullCol, vec3 engCol, int design, vec3 L) {
    float tt = t + seed * 37.0;
    float k = floor(tt / period);
    float ph = fract(tt / period);
    vec3 r = hash31(k * 3.17 + seed * 19.3);
    float yaw = r.x * TAU;
    float elev = 0.22 + r.y * 0.5;
    vec3 start = normalize(vec3(cos(yaw) * cos(elev), sin(elev), sin(yaw) * cos(elev)));
    vec3 east = normalize(cross(vec3(0.0, 1.0, 0.0), start));
    vec3 north = cross(start, east);
    float dirSign = r.z > 0.5 ? 1.0 : -1.0;
    vec3 head = normalize(east * dirSign + north * (r.z - 0.5) * 0.5);
    float arc = (ph - 0.5) * 2.4;
    vec3 cs = start * cos(arc) + head * sin(arc);
    vec3 hd = head * cos(arc) - start * sin(arc);
    float fade = smoothstep(0.0, 0.05, ph) * smoothstep(1.0, 0.95, ph);
    drawShipAt(col, d, px, t, seed, size, cs, hd, fade, hullCol, engCol, design, L);
}

void drawShipAt(inout vec3 col, vec3 d, float px, float t, float seed, float size, vec3 cs, vec3 hd, float fade,
                vec3 hullCol, vec3 engCol, int design, vec3 L) {
    if (dot(d, cs) < cos(size * 9.0)) return;
    vec3 sv = cross(cs, hd);
    vec2 p = vec2(dot(d, hd), dot(d, sv)) / size;
    if (design == 2) p.y += sin(t * 1.7 + seed * 5.0) * 0.18;
    float pxl = px / size;

    float sd = shipShape(p, design, t);
    float cover = smoothstep(pxl, -pxl, sd) * fade;
    if (cover > 0.0) {
        vec2 e = vec2(0.02, 0.0);
        vec2 g = vec2(shipShape(p + e.xy, design, t) - shipShape(p - e.xy, design, t),
                      shipShape(p + e.yx, design, t) - shipShape(p - e.yx, design, t));
        g /= max(length(g), 1e-5);
        vec2 L2 = vec2(dot(L, hd), dot(L, sv));
        L2 /= max(length(L2), 1e-5);
        float rim = smoothstep(-0.08, 0.0, sd) * max(dot(g, L2), 0.0);
        float panel = 1.0 - 0.25 * step(0.9, fract(p.x * 4.0 + 0.5));
        float top = smoothstep(-0.8, 0.8, dot(p, L2));
        vec3 hull = hullCol * (0.09 + 0.2 * top) * panel + hullCol * rim * 0.95;
        if (design == 0) {
            float cp = length((p - vec2(0.42, 0.0)) * vec2(1.0, 2.4)) - 0.1;
            hull = mix(hull, vec3(0.35, 0.85, 1.0) * 0.9, smoothstep(pxl, -pxl, cp));
        } else if (design == 1) {
            vec2 wc = floor(p * 22.0);
            float win = step(0.8, hash13(vec3(wc, seed))) * step(sd, -0.04);
            hull += vec3(1.0, 0.8, 0.5) * win * (0.55 + 0.35 * sin(t * 2.0 + wc.x));
        } else if (design == 2) {
            float domeD = length(p - vec2(0.0, 0.05)) - 0.36;
            float glass = smoothstep(pxl, -pxl, max(domeD, 0.05 - p.y));
            vec3 glassCol = mix(engCol, vec3(1.0), 0.35) * (0.35 + 0.5 * smoothstep(0.3, -0.1, length(p - vec2(-0.1, 0.25))));
            hull = mix(hull, glassCol, glass);
            vec3 hue = 0.55 + 0.45 * cos(TAU * (p.x * 0.6 + t * 0.35 + vec3(0.0, 0.33, 0.67)));
            float lights = smoothstep(0.35, 0.5, fract(p.x * 5.0 - t * 1.8)) * smoothstep(0.65, 0.5, fract(p.x * 5.0 - t * 1.8));
            hull += hue * lights * smoothstep(0.05, 0.0, abs(p.y + 0.01)) * 1.6;
        } else if (design == 3) {
            hull += engCol * smoothstep(-0.05, 0.0, sd) * 0.55;
            hull += engCol * smoothstep(0.025, 0.0, abs(p.y)) * step(-1.1, p.x) * step(p.x, 1.2) * 0.6;
        } else if (design == 4) {
            float rr = length(p);
            float pulse = 0.8 + 0.2 * sin(t * 4.0);
            hull = mix(hull, engCol * 1.8 * pulse + vec3(0.3), smoothstep(0.27, 0.18, rr));
            float runes = step(0.55, fract(atan(p.y, p.x) * 12.0 / TAU - t * 0.8)) * smoothstep(0.035, 0.0, abs(rr - 0.78));
            hull += engCol * runes * 1.4 * pulse;
        } else if (design == 5) {
            if (p.x > -1.05 && p.x < 0.21 && abs(p.y) > 0.07) {
                vec3 cc = hash31(floor((p.x + 1.05) / 0.42) + seed * 10.0);
                vec3 pal = mix(vec3(0.5, 0.22, 0.55), vec3(0.28, 0.42, 0.5), cc.x);
                pal = mix(pal, vec3(0.62, 0.38, 0.22), step(0.66, cc.y));
                float ribs = 0.85 + 0.15 * step(0.5, fract(p.y * 9.0));
                hull = pal * (0.18 + 0.4 * top) * ribs + hullCol * rim * 0.7;
            }
            float win = smoothstep(pxl, -pxl, sdBox(p - vec2(0.72, 0.0), vec2(0.06, 0.1)));
            hull = mix(hull, vec3(1.0, 0.9, 0.6), win * 0.9);
        } else {
            hull += engCol * smoothstep(-0.05, 0.0, sd) * (0.6 + 0.3 * sin(t * 3.0 + p.x * 4.0));
            float eye = length((p - vec2(0.35, 0.0)) * vec2(1.0, 3.0)) - 0.08;
            hull = mix(hull, engCol * 1.5, smoothstep(pxl, -pxl, eye));
        }
        col = mix(col, hull, cover);
    }

    vec3 em = vec3(0.0);
    float flick = 0.85 + 0.15 * sin(t * 37.0 + seed * 9.0);
    for (int i = 0; i < 3; i++) {
        vec2 ep;
        float gk;
        if (!shipEngine(design, i, ep, gk)) continue;
        vec2 dp = p - ep;
        gk = max(gk, pxl * 1.2);
        em += engCol * exp(-dot(dp, dp) / (gk * gk)) * 2.2 * flick;
        float tx = -dp.x;
        if (tx > 0.0) {
            float wdt = max(0.05 + tx * 0.05, pxl);
            float decay = design == 3 ? 0.35 : 0.6;
            em += engCol * exp(-dp.y * dp.y / (wdt * wdt)) * exp(-tx * decay) * 0.55 * flick;
        }
    }
    if (design == 2) {
        vec2 o = (p - vec2(0.0, -0.2)) / vec2(0.5, 0.12);
        em += engCol * exp(-dot(o, o)) * 0.9 * (0.75 + 0.25 * sin(t * 6.0 + seed));
    } else if (design == 4) {
        em += engCol * exp(-length(p) * 2.6) * 0.45 * (0.8 + 0.2 * sin(t * 4.0));
    } else {
        float blink = step(0.55, fract(t * 0.9 + seed));
        vec2 nl = design == 0 ? vec2(-0.6, 0.74) : design == 1 ? vec2(-1.0, 0.62) : design == 3 ? vec2(-1.1, 0.58) : design == 5 ? vec2(-0.9, 0.28) : vec2(-0.5, 0.9);
        float nk = max(0.04, pxl * 1.2);
        vec2 n1 = p - nl;
        vec2 n2 = p - vec2(nl.x, -nl.y);
        em += vec3(1.0, 0.15, 0.1) * exp(-dot(n1, n1) / (nk * nk)) * blink * 2.5;
        em += vec3(0.1, 1.0, 0.3) * exp(-dot(n2, n2) / (nk * nk)) * blink * 2.5;
    }
    col += em * fade;
}

void drawStation(inout vec3 col, vec3 d, float px, float t, vec3 c, float size, vec3 L) {
    if (dot(d, c) < cos(size * 1.6)) return;
    vec3 T;
    vec3 B;
    basis(c, T, B);
    vec2 p = vec2(dot(d, T), dot(d, B)) / size;
    float pxl = px / size;
    float tilt = 0.36;
    vec2 e = vec2(p.x, p.y / tilt);
    float rr = length(e);
    float ang = atan(e.y, e.x);
    float aa = pxl / tilt;
    float ringD = abs(rr - 1.0) - 0.085;
    float ringCov = smoothstep(aa, -aa, ringD);
    float spin = t * 0.08;
    float spokes = 1e9;
    for (int i = 0; i < 3; i++) {
        float a = spin + float(i) * 2.0944;
        spokes = min(spokes, sdTaper(p, vec2(0.0), vec2(cos(a), sin(a) * tilt), 0.03, 0.02));
    }
    float hub = length(p * vec2(1.0, 1.6)) - 0.17;
    float inner = min(spokes, hub);
    float innerCov = smoothstep(pxl, -pxl, inner);
    vec3 metal = vec3(0.62, 0.68, 0.78);
    vec2 l2 = vec2(dot(L, T), dot(L, B));
    l2 /= max(length(l2), 1e-5);
    float lit = 0.35 + 0.65 * smoothstep(-1.0, 1.0, dot(l2, p));
    float seg = fract((ang + spin) * 32.0 / TAU);
    float lights = smoothstep(0.35, 0.45, seg) * smoothstep(0.65, 0.55, seg) * smoothstep(0.04, 0.0, abs(rr - 1.0));
    float panel = 0.8 + 0.2 * step(0.5, fract((ang + spin) * 8.0 / TAU));
    vec3 ringCol = metal * lit * 0.55 * panel + vec3(1.0, 0.82, 0.5) * lights * 1.3;
    float back = step(0.0, e.y);
    col = mix(col, ringCol * 0.75, ringCov * back);
    col = mix(col, metal * lit * 0.55, innerCov);
    col = mix(col, ringCol, ringCov * (1.0 - back));
    col += vec3(0.4, 0.75, 1.0) * exp(-abs(rr - 1.0) * 9.0) * 0.06 * (1.0 - ringCov);
    float blink = step(0.6, fract(t * 0.7));
    float bk = max(0.05, pxl * 1.3);
    col += vec3(1.0, 0.2, 0.15) * exp(-dot(p, p) / (bk * bk)) * blink * 3.0;
}

// ------------------------------------------------------------------ Goobaa's Kingdom event

mat3 rotX3(float a) { float c = cos(a), s = sin(a); return mat3(1.0, 0.0, 0.0, 0.0, c, s, 0.0, -s, c); }
mat3 rotY3(float a) { float c = cos(a), s = sin(a); return mat3(c, 0.0, -s, 0.0, 1.0, 0.0, s, 0.0, c); }
mat3 rotZ3(float a) { float c = cos(a), s = sin(a); return mat3(c, s, 0.0, -s, c, 0.0, 0.0, 0.0, 1.0); }

bool boxHit(vec3 ro, vec3 rd, vec3 hs, out float tN, out vec3 nrm) {
    vec3 m = 1.0 / rd;
    vec3 n = m * ro;
    vec3 k = abs(m) * hs;
    vec3 t1 = -n - k;
    vec3 t2 = -n + k;
    tN = max(max(t1.x, t1.y), t1.z);
    float tF = min(min(t2.x, t2.y), t2.z);
    if (tN > tF || tF < 0.0) return false;
    nrm = -sign(rd) * step(t1.yzx, t1.xyz) * step(t1.zxy, t1.xyz);
    return true;
}

// Minecraft skin box UV: dims = (w, h, d) in skin pixels, uv0 = texture origin; p = hit point relative to box centre.
vec4 skinTexel(vec3 p, vec3 n, vec3 dims, vec2 uv0, vec3 hs) {
    vec3 q = p / hs * dims * 0.5;   // map an inflated box back onto the base texture size
    float w = dims.x, h = dims.y, dd = dims.z;
    vec2 tc;
    if (n.z < -0.5) tc = vec2(uv0.x + dd + (q.x + w * 0.5), uv0.y + dd + (h * 0.5 - q.y));
    else if (n.z > 0.5) tc = vec2(uv0.x + 2.0 * dd + w + (w * 0.5 - q.x), uv0.y + dd + (h * 0.5 - q.y));
    else if (n.x < -0.5) tc = vec2(uv0.x + (dd * 0.5 - q.z), uv0.y + dd + (h * 0.5 - q.y));
    else if (n.x > 0.5) tc = vec2(uv0.x + dd + w + (q.z + dd * 0.5), uv0.y + dd + (h * 0.5 - q.y));
    else if (n.y > 0.5) tc = vec2(uv0.x + dd + (q.x + w * 0.5), uv0.y + (dd * 0.5 - q.z));
    else tc = vec2(uv0.x + dd + w + (q.x + w * 0.5), uv0.y + (q.z + dd * 0.5));
    ivec2 ic = clamp(ivec2(floor(tc)), ivec2(0), ivec2(63));
    return texelFetch(SkinAtlas, ic, 0);
}

void skinPart(vec3 ro, vec3 rd, mat3 limb, vec3 pivot, vec3 center, vec3 hs, vec3 dims, vec2 uv0,
              inout float bestT, inout vec4 bestCol, inout vec3 bestN) {
    vec3 lro = transpose(limb) * (ro - pivot) + pivot - center;
    vec3 lrd = transpose(limb) * rd;
    float tN;
    vec3 n;
    if (!boxHit(lro, lrd, hs, tN, n)) return;
    if (tN >= bestT) return;
    vec4 c = skinTexel(lro + lrd * tN, n, dims, uv0, hs);
    if (c.a < 0.5) return;
    bestT = tN;
    bestCol = c;
    bestN = limb * n;
}

// q: screen position in skin pixels relative to the body centre. Returns colour + coverage.
// Ray-traces the skin model in its own space (skin pixels, front faces -z). pose: 0 tumble, 1 wave, 2 cheer.
vec4 figureCore(vec3 ro, vec3 rd, float tau, float slim, float pose, out vec3 n, out float bestT) {
    float swing = sin(tau * 7.0) * 1.2;
    float kick = sin(tau * 7.0) * 0.8;
    float aw = slim > 0.5 ? 1.5 : 2.0;
    bestT = 1e9;
    vec4 col = vec4(0.0);
    n = vec3(0.0, 0.0, -1.0);
    mat3 I = mat3(1.0);
    mat3 head = pose > 0.5 ? rotX3(sin(tau * 2.3) * 0.12) * rotY3(sin(tau * 1.1) * 0.25) : I;
    skinPart(ro, rd, head, vec3(0.0, 6.0, 0.0), vec3(0.0, 10.0, 0.0), vec3(4.5), vec3(8.0), vec2(32.0, 0.0), bestT, col, n);
    skinPart(ro, rd, head, vec3(0.0, 6.0, 0.0), vec3(0.0, 10.0, 0.0), vec3(4.0), vec3(8.0), vec2(0.0, 0.0), bestT, col, n);
    skinPart(ro, rd, I, vec3(0.0), vec3(0.0), vec3(4.0, 6.0, 2.0), vec3(8.0, 12.0, 4.0), vec2(16.0, 16.0), bestT, col, n);
    mat3 armR;
    mat3 armL;
    if (pose > 1.5) {
        armR = rotZ3(-2.75 + sin(tau * 9.0) * 0.2);
        armL = rotZ3(2.75 - sin(tau * 9.0 + 1.0) * 0.2);
    } else if (pose > 0.5) {
        armR = rotZ3(-2.55 + sin(tau * 7.0) * 0.35);
        armL = rotZ3(0.15) * rotX3(sin(tau * 1.3) * 0.2);
    } else {
        armR = rotX3(swing) * rotZ3(-0.6 - 0.4 * sin(tau * 5.0));
        armL = rotX3(-swing) * rotZ3(0.6 + 0.4 * sin(tau * 5.0 + 1.0));
    }
    skinPart(ro, rd, armR, vec3(-4.0 - aw, 5.0, 0.0), vec3(-4.0 - aw, 0.0, 0.0), vec3(aw, 6.0, 2.0), vec3(aw * 2.0, 12.0, 4.0), vec2(40.0, 16.0), bestT, col, n);
    skinPart(ro, rd, armL, vec3(4.0 + aw, 5.0, 0.0), vec3(4.0 + aw, 0.0, 0.0), vec3(aw, 6.0, 2.0), vec3(aw * 2.0, 12.0, 4.0), vec2(32.0, 48.0), bestT, col, n);
    skinPart(ro, rd, rotX3(kick), vec3(-2.0, -6.0, 0.0), vec3(-2.0, -12.0, 0.0), vec3(2.0, 6.0, 2.0), vec3(4.0, 12.0, 4.0), vec2(0.0, 16.0), bestT, col, n);
    skinPart(ro, rd, rotX3(-kick), vec3(2.0, -6.0, 0.0), vec3(2.0, -12.0, 0.0), vec3(2.0, 6.0, 2.0), vec3(4.0, 12.0, 4.0), vec2(16.0, 48.0), bestT, col, n);
    return col;
}

float figureShade(vec3 wn, vec3 L) {
    return 0.45 + 0.55 * max(dot(wn, L), 0.0) + 0.08 * wn.y;
}

// Screen-space wrapper: q in skin pixels around the body centre, tumbling or posed.
vec4 goobaaFigure(vec2 q, float tau, float slim, vec3 L, float pilot) {
    if (abs(q.x) > 26.0 || abs(q.y) > 26.0) return vec4(0.0);
    float spin = tau * (0.55 + 0.9 * exp(-tau * 0.6));
    mat3 R = pilot > 0.5 ? rotY3(sin(tau * 0.8) * 0.45) : rotZ3(sin(tau * 0.9) * 0.5 + spin) * rotY3(spin * 1.4 + 0.4) * rotX3(sin(tau * 0.7) * 0.6);
    mat3 Rt = transpose(R);
    vec3 n;
    float t;
    vec4 c = figureCore(Rt * vec3(q, -60.0), Rt * vec3(0.0001, 0.0001, 1.0), tau, slim, pilot, n, t);
    if (t > 1e8) return vec4(0.0);
    return vec4(c.rgb * figureShade(R * n, normalize(vec3(L.x, L.y, -0.6))), 1.0);
}

float atlasText(vec2 uv, float rowY) {
    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) return 0.0;
    vec2 tc = vec2(uv.x * 256.0, rowY + uv.y * 32.0) - 0.5;
    ivec2 i = ivec2(floor(tc));
    vec2 f = fract(tc);
    int y0 = clamp(i.y, int(rowY), int(rowY) + 31);
    int y1 = clamp(i.y + 1, int(rowY), int(rowY) + 31);
    int x0 = clamp(i.x, 0, 255);
    int x1 = clamp(i.x + 1, 0, 255);
    float a = mix(mix(texelFetch(SkinAtlas, ivec2(x0, y0), 0).a, texelFetch(SkinAtlas, ivec2(x1, y0), 0).a, f.x),
                  mix(texelFetch(SkinAtlas, ivec2(x0, y1), 0).a, texelFetch(SkinAtlas, ivec2(x1, y1), 0).a, f.x), f.y);
    return a;
}

// ------------------------------------------------------------------ 3D skin rocket (ray-traced)
// Model space: x = rocket axis (nose +x), y = up, z = toward the viewer. Body radius 0.34.

const float HATCH_OPEN = 12.0;
const float JUMP = 14.2;
const float WIN_X = 1.36;
const float WIN_R = 0.15;

bool hitCylX(vec3 ro, vec3 rd, float x0, float x1, float r, inout float bestT, inout vec3 bestN) {
    float a = rd.y * rd.y + rd.z * rd.z;
    float b = ro.y * rd.y + ro.z * rd.z;
    float c = ro.y * ro.y + ro.z * ro.z - r * r;
    float h = b * b - a * c;
    bool hit = false;
    if (h >= 0.0 && a > 1e-7) {
        float t = (-b - sqrt(h)) / a;
        float x = ro.x + rd.x * t;
        if (t > 0.0 && t < bestT && x >= x0 && x <= x1) {
            vec3 q = ro + rd * t;
            bestT = t;
            bestN = normalize(vec3(0.0, q.y, q.z));
            hit = true;
        }
    }
    if (abs(rd.x) > 1e-6) {
        float tc = (x0 - ro.x) / rd.x;
        vec3 q = ro + rd * tc;
        if (tc > 0.0 && tc < bestT && q.y * q.y + q.z * q.z <= r * r) {
            bestT = tc;
            bestN = vec3(-1.0, 0.0, 0.0);
            hit = true;
        }
    }
    return hit;
}

// Cone frustum along x; inner = true also accepts the inside surface (open engine bells).
bool hitConeX(vec3 ro, vec3 rd, float x0, float x1, float r0, float r1, bool inner, inout float bestT, inout vec3 bestN, out bool inside) {
    inside = false;
    float k = (r1 - r0) / (x1 - x0);
    float A = r0 + k * (ro.x - x0);
    float B = k * rd.x;
    float a = rd.y * rd.y + rd.z * rd.z - B * B;
    float b = ro.y * rd.y + ro.z * rd.z - A * B;
    float c = ro.y * ro.y + ro.z * ro.z - A * A;
    float h = b * b - a * c;
    if (h < 0.0 || abs(a) < 1e-7) return false;
    float sq = sqrt(h);
    bool hit = false;
    for (int i = 0; i < 2; i++) {
        float t = (-b + (i == 0 ? -sq : sq)) / a;
        vec3 q = ro + rd * t;
        float lo = min(x0, x1);
        float hi = max(x0, x1);
        if (t <= 0.0 || t >= bestT || q.x < lo || q.x > hi || A + B * t < 0.0) continue;
        vec3 n = normalize(vec3(-(A + B * t) * k, q.y, q.z));
        bool back = dot(n, rd) > 0.0;
        if (back && !inner) continue;
        bestT = t;
        bestN = back ? -n : n;
        inside = back;
        hit = true;
        break;
    }
    return hit;
}

bool hitSphere(vec3 ro, vec3 rd, vec3 c, float r, inout float bestT, inout vec3 bestN) {
    vec3 oc = ro - c;
    float b = dot(oc, rd);
    float h = b * b - dot(oc, oc) + r * r;
    if (h < 0.0) return false;
    float t = -b - sqrt(h);
    if (t <= 0.0 || t >= bestT) return false;
    bestT = t;
    bestN = normalize(oc + rd * t);
    return true;
}

bool hitBoxAt(vec3 ro, vec3 rd, vec3 c, vec3 hs, mat3 rot, inout float bestT, inout vec3 bestN) {
    vec3 lro = transpose(rot) * ro - c;
    vec3 lrd = transpose(rot) * rd;
    float t;
    vec3 n;
    if (!boxHit(lro, lrd, hs, t, n) || t <= 0.0 || t >= bestT) return false;
    bestT = t;
    bestN = rot * n;
    return true;
}

mat3 rocketRot(float u) {
    float calm = 1.0 - smoothstep(9.0, 11.0, u) * (1.0 - smoothstep(19.0, 22.0, u));
    float roll = sin(u * 0.45) * 0.3 * calm;
    float recoil = u > JUMP ? exp(-(u - JUMP) * 2.5) * sin((u - JUMP) * 14.0) * 0.07 : 0.0;
    float pitch = sin(u * 0.6) * 0.035 + recoil;
    return rotY3(0.42) * rotZ3(pitch) * rotX3(roll);
}

float hatchAngle(float u) {
    float o = smoothstep(HATCH_OPEN, HATCH_OPEN + 0.9, u);
    float overshoot = sin(clamp((u - HATCH_OPEN - 0.9) * 6.0, 0.0, PI)) * 0.12 * step(HATCH_OPEN + 0.9, u);
    return (o * 1.95 + overshoot) * smoothstep(25.0, 23.0, u);
}

// Traces the rocket. part: 1 body, 2 capsule, 3 nose, 4 bell, 5 bell inside, 6 grid fin, 7 leg, 8 base plate, 9 hatch.
float traceRocket(vec3 ro, vec3 rd, float hatchAng, out vec3 n, out int part) {
    float t = 1e9;
    n = vec3(0.0, 0.0, 1.0);
    part = 0;
    bool inside;
    if (hitCylX(ro, rd, -1.9, 1.1, 0.34, t, n)) part = n.x < -0.5 ? 8 : 1;
    if (hitConeX(ro, rd, 1.1, 1.74, 0.34, 0.135, false, t, n, inside)) part = 2;
    if (hitSphere(ro, rd, vec3(1.73, 0.0, 0.0), 0.14, t, n)) part = 3;
    for (int i = 0; i < 3; i++) {
        float a = 1.5708 + float(i) * 2.0944;
        vec3 off = vec3(0.0, cos(a), sin(a)) * 0.18;
        if (hitConeX(ro - off, rd, -1.9, -2.17, 0.06, 0.1, true, t, n, inside)) part = inside ? 5 : 4;
    }
    for (int i = 0; i < 4; i++) {
        mat3 rf = rotX3(float(i) * 1.5708);
        if (hitBoxAt(ro, rd, vec3(0.02, 0.41, 0.0), vec3(0.075, 0.075, 0.012), rf, t, n)) part = 6;
        mat3 rl = rotX3(float(i) * 1.5708 + 0.7854);
        if (hitBoxAt(ro, rd, vec3(-1.5, 0.355, 0.0), vec3(0.28, 0.02, 0.035), rl, t, n)) part = 7;
        if (hitBoxAt(ro, rd, vec3(-1.8, 0.39, 0.0), vec3(0.035, 0.055, 0.045), rl, t, n)) part = 7;
    }
    if (hatchAng > 0.01) {
        float rw = 0.34 + (WIN_X - 1.1) * (0.135 - 0.34) / 0.64;
        vec3 hinge = vec3(WIN_X, WIN_R + 0.02, rw);
        mat3 rh = rotX3(-hatchAng);
        vec3 hro = transpose(rh) * (ro - hinge);
        vec3 hrd = transpose(rh) * rd;
        float th;
        vec3 hn;
        if (boxHit(hro - vec3(0.0, -(WIN_R + 0.02), 0.008), hrd, vec3(WIN_R + 0.03, WIN_R + 0.03, 0.009), th, hn) && th > 0.0 && th < t) {
            vec3 hq = hro + hrd * th - vec3(0.0, -(WIN_R + 0.02), 0.0);
            if (length(hq.xy) < WIN_R + 0.03) {
                t = th;
                n = rh * hn;
                part = 9;
            }
        }
    }
    return t;
}

// Interior seen through the open or glass window: the player (until the jump) and a lit cabin.
vec3 cabinView(vec3 ro, vec3 rd, float u, float slim, vec3 Lm, float pxm) {
    vec3 cabin = mix(vec3(0.07, 0.05, 0.11), vec3(0.3, 0.21, 0.36), smoothstep(-0.15, 0.2, (ro + rd * 0.3).y));
    if (u >= JUMP) return cabin + vec3(1.0, 0.8, 0.55) * 0.12;
    float prep = smoothstep(HATCH_OPEN + 0.6, JUMP, u);
    vec3 fp = vec3(WIN_X + 0.01, -0.21 + 0.03 * prep, 0.06 + 0.12 * prep);
    float fs = 0.019;
    mat3 rf = rotY3(PI + sin(u * 0.8) * 0.35 * (1.0 - prep));
    vec3 fro = transpose(rf) * ((ro - fp) / fs);
    vec3 frd = transpose(rf) * rd;
    vec3 n;
    float t;
    vec4 c = figureCore(fro, frd, u, slim, prep > 0.3 ? 2.0 : 1.0, n, t);
    if (t > 1e8) return cabin;
    return c.rgb * figureShade(rf * n, Lm);
}

vec3 shadeRocket(vec3 q, vec3 n, int part, vec3 rd, vec3 Lm, float u, float t, float slim, float pxm, float hatchAng, out float glassOpen) {
    glassOpen = 0.0;
    vec3 base = vec3(0.9, 0.9, 0.93);
    float rough = 0.35;
    float phi = atan(q.y, q.z);
    if (part == 1) {
        if (q.x > 0.12 && q.x < 0.3) base = vec3(0.07, 0.07, 0.09);
        if (q.x > 1.0) base = vec3(0.1, 0.1, 0.12);
        if (q.x > -0.62 && q.x < -0.48) base = vec3(0.48, 0.24, 0.78);
        base = mix(base, vec3(0.24, 0.21, 0.19), smoothstep(-1.15, -1.85, q.x) * 0.8);
        float seam = smoothstep(0.014, 0.0, abs(fract(q.x * 2.2 + 0.3) - 0.5) - 0.486);
        float str = smoothstep(0.03, 0.0, abs(fract(phi * 6.0 / PI) - 0.5) - 0.47);
        base *= 1.0 - seam * 0.25 - str * 0.07;
    } else if (part == 2) {
        float rq = length(q.yz);
        float arc = phi * rq;
        float wd = length(vec2(q.x - WIN_X, arc));
        if (wd < WIN_R + 0.035) base = vec3(0.55, 0.55, 0.62);
        if (wd < WIN_R) {
            glassOpen = 1.0;
            return vec3(0.0);
        }
        float seam = smoothstep(0.012, 0.0, abs(q.x - 1.55));
        base *= 1.0 - seam * 0.3;
    } else if (part == 3) {
        base = vec3(0.16, 0.15, 0.18);
        rough = 0.6;
    } else if (part == 4) {
        base = mix(vec3(0.2, 0.2, 0.23), vec3(0.62, 0.32, 0.16), smoothstep(-1.95, -2.17, q.x));
        rough = 0.25;
    } else if (part == 5) {
        float flick = 0.85 + 0.15 * sin(t * 53.0);
        return mix(vec3(1.0, 0.6, 0.3), vec3(1.0, 0.95, 0.85), smoothstep(-2.17, -1.95, q.x)) * 1.6 * flick;
    } else if (part == 6) {
        vec2 g = fract(vec2(q.x, length(q.yz)) * 30.0);
        base = mix(vec3(0.4, 0.4, 0.45), vec3(0.12), step(0.72, max(g.x, g.y)));
        rough = 0.5;
    } else if (part == 7) {
        base = vec3(0.13, 0.13, 0.15);
        rough = 0.6;
    } else if (part == 8) {
        base = vec3(0.15, 0.14, 0.16);
    } else if (part == 9) {
        bool outer = dot(n, rd) < 0.0;
        base = outer ? vec3(0.8, 0.8, 0.86) : vec3(0.45, 0.43, 0.5);
        rough = 0.3;
    }
    vec3 V = -rd;
    float diff = max(dot(n, Lm), 0.0);
    vec3 H = normalize(Lm + V);
    float spec = pow(max(dot(n, H), 0.0), mix(80.0, 12.0, rough)) * mix(0.9, 0.15, rough);
    float rim = pow(1.0 - max(dot(n, V), 0.0), 3.0);
    vec3 amb = vec3(0.24, 0.22, 0.3);
    vec3 col = base * (amb + vec3(1.0, 0.98, 0.95) * diff * 1.25) + vec3(1.0) * spec + vec3(0.6, 0.45, 0.95) * rim * 0.3;
    return col;
}

void goobaaRocket(inout vec3 col, vec3 d, float px, float t, vec3 L, float slim) {
    const float DUR = 32.0;
    // Flight clock and heading come from the mod, so a launch can be aimed right across the player's view.
    float u = Event.z;
    if (u < 0.0 || u > DUR) return;

    float az = Event.w;
    float el = 0.36;
    vec3 base = normalize(vec3(cos(az) * cos(el), sin(el), sin(az) * cos(el)));
    vec3 up = normalize(vec3(0.0, 1.0, 0.0) - base * base.y);
    vec3 right = normalize(cross(base, up));
    float sArc = (u / DUR - 0.5) * 2.2;
    vec3 cs = base * cos(sArc) + right * sin(sArc);
    vec3 rt = right * cos(sArc) - base * sin(sArc);
    vec3 upc = normalize(cross(rt, cs));
    const float SIZE = 0.1;
    float pxm = px / SIZE;
    float fade = smoothstep(0.0, 1.0, u) * smoothstep(DUR, DUR - 1.0, u);
    float bob = sin(u * 1.1) * 0.05;

    mat3 R = rocketRot(u);
    mat3 Rt = transpose(R);
    vec3 Ls = normalize(vec3(-0.35, 0.75, 0.55));
    vec3 Lm = Rt * Ls;
    float hAng = hatchAngle(u);
    vec3 rwin = vec3(WIN_X, 0.0, 0.34 + (WIN_X - 1.1) * (0.135 - 0.34) / 0.64);
    vec2 winScreen = (R * (rwin + vec3(0.0, 0.0, 0.05))).xy + vec2(0.0, bob);

    float dc = dot(d, cs);
    if (dc > 0.82) {
        vec2 p = vec2(dot(d, rt), dot(d, upc)) / dc / SIZE - vec2(0.0, bob);
        if (p.x > -10.0 && p.x < 3.0 && abs(p.y) < 2.5) {
            // Exhaust plume along the projected rocket axis.
            vec2 rear = (R * vec3(-2.17, 0.0, 0.0)).xy;
            vec2 ax = normalize((R * vec3(1.0, 0.0, 0.0)).xy);
            float fx = dot(rear - p, ax);
            float dy = dot(p - rear, vec2(-ax.y, ax.x));
            // Fully faded well inside the drawing bounds so the trail never ends in a hard edge.
            float plumeFade = smoothstep(4.6, 1.6, fx);
            if (fx > -0.05) {
                float f = max(fx, 0.0);
                float w = 0.13 + f * 0.04;
                float core = exp(-dy * dy / (w * w * 0.2)) * exp(-f * 1.0);
                float diamonds = 0.65 + 0.35 * cos(f * 24.0 - t * 30.0) * exp(-f * 1.1);
                float outer = exp(-dy * dy / (w * w * 1.5)) * exp(-f * 0.55);
                float flick = 0.85 + 0.15 * sin(t * 47.0);
                vec3 plume = vec3(1.0, 0.97, 0.92) * core * diamonds * 1.5 + vec3(1.0, 0.55, 0.22) * outer * 0.65 + vec3(0.65, 0.35, 1.0) * outer * 0.25;
                float sw = 0.22 + f * 0.09;
                float smoke = exp(-dy * dy / (sw * sw)) * smoothstep(0.2, 1.2, f) * exp(-f * 0.45);
                smoke *= 0.5 + 0.5 * noise(vec3(f * 2.2 - t * 1.8, dy * 4.0, 3.0));
                col = mix(col, vec3(0.42, 0.38, 0.5), clamp(smoke * 0.55, 0.0, 0.8) * fade * plumeFade);
                col += plume * flick * fade * plumeFade;
            }

            if (length(p) < 2.6) {
                vec3 ro = Rt * vec3(p, 6.0);
                vec3 rd = Rt * vec3(0.0, 0.0, -1.0);
                // 2x supersampling for clean edges
                vec3 acc = vec3(0.0);
                float cov = 0.0;
                for (int sIdx = 0; sIdx < 2; sIdx++) {
                    vec2 off = (sIdx == 0 ? vec2(-0.25, -0.25) : vec2(0.25, 0.25)) * pxm;
                    vec3 sro = Rt * vec3(p + off, 6.0);
                    vec3 n;
                    int part;
                    float th = traceRocket(sro, rd, hAng, n, part);
                    if (th > 1e8) continue;
                    vec3 q = sro + rd * th;
                    float glass;
                    vec3 c = shadeRocket(q, n, part, rd, Lm, u, t, slim, pxm, hAng, glass);
                    if (glass > 0.5) {
                        vec3 inner = cabinView(q, rd, u, slim, Lm, pxm);
                        float closed = 1.0 - smoothstep(0.0, 0.4, hAng);
                        vec3 refl = vec3(0.75, 0.82, 1.0) * pow(1.0 - max(dot(n, -rd), 0.0), 2.0) * 0.6 + vec3(0.9) * pow(max(dot(reflect(rd, n), Lm), 0.0), 40.0);
                        c = inner + (refl + vec3(0.25, 0.3, 0.5) * 0.12) * closed;
                    }
                    acc += c;
                    cov += 1.0;
                }
                if (cov > 0.0) col = mix(col, acc / cov, (cov / 2.0) * fade);
                float blink = step(0.6, fract(t * 0.8));
                vec2 nav = p - (R * vec3(1.0, 0.34, 0.0)).xy;
                col += vec3(1.0, 0.25, 0.25) * exp(-dot(nav, nav) / max(0.0009, pxm * pxm)) * blink * 2.0 * fade;
            }

            // Burst of air and sparkles when the hatch pops open.
            float bt = u - HATCH_OPEN - 0.3;
            if (bt > 0.0 && bt < 1.4) {
                for (int i = 0; i < 10; i++) {
                    float fi = float(i);
                    float a = fi * 0.628 + hash11(fi + 3.0) * 0.5;
                    vec2 sp = winScreen + vec2(cos(a), sin(a) * 0.8 + 0.3) * bt * (0.5 + hash11(fi) * 0.5) + vec2(-0.35, 0.0) * bt * bt;
                    vec2 o = p - sp;
                    float sz = max(0.02, pxm);
                    col += vec3(0.85, 0.9, 1.0) * exp(-dot(o, o) / (sz * sz)) * (1.0 - bt / 1.4) * 1.6 * fade;
                }
            }
        }
    }

    // The jump: leaves from exactly where they stood in the window, same size and facing, then drifts back
    // from the rocket and falls, shrinking with distance while the tumble eases in.
    float tau = u - JUMP;
    if (tau > 0.0) {
        vec2 start = (R * vec3(WIN_X + 0.01, -0.18, 0.18)).xy + vec2(0.0, bob);
        float g = 0.32 * smoothstep(0.0, 1.0, tau);
        vec2 pos = start + vec2(-0.32, 0.28) * tau + vec2(0.0, -g) * tau * tau;
        vec3 fd = normalize(cs + rt * tan(pos.x * SIZE) + upc * tan(pos.y * SIZE));
        float fdot = dot(d, fd);
        if (fdot > 0.995) {
            vec3 fUp = normalize(vec3(0.0, 1.0, 0.0) - fd * fd.y);
            vec3 fRt = normalize(cross(fd, fUp));
            float scale = 0.019 * SIZE / (1.0 + 0.12 * tau);
            vec2 fq = vec2(dot(d, fRt), dot(d, fUp)) / fdot / scale;
            if (abs(fq.x) < 30.0 && abs(fq.y) < 30.0) {
                float ease = smoothstep(0.0, 1.2, tau);
                float spin = tau * 0.6 * ease;
                mat3 FR = rotZ3((sin(tau * 0.9) * 0.5 + spin) * ease) * rotY3(-0.42 + spin * 1.3) * rotX3(sin(tau * 0.7) * 0.6 * ease);
                mat3 FRt = transpose(FR);
                float pose = tau < 0.45 ? 2.0 : 0.0;
                float pq = px / scale;
                vec3 Lf = normalize(vec3(L.x, L.y, -0.6));
                vec4 acc = vec4(0.0);
                for (int sIdx = 0; sIdx < 2; sIdx++) {
                    vec2 sq = fq + (sIdx == 0 ? vec2(-0.25, -0.25) : vec2(0.25, 0.25)) * pq;
                    vec3 n;
                    float th;
                    vec4 c = figureCore(FRt * vec3(sq, -60.0), FRt * vec3(0.0001, 0.0001, 1.0), tau + JUMP, slim, pose, n, th);
                    if (th < 1e8) acc += vec4(c.rgb * figureShade(FR * n, Lf), 1.0);
                }
                acc *= 0.5;
                col = mix(col, acc.rgb / max(acc.a, 1e-4), acc.a * fade);
            }
        }
    }
}
// ------------------------------------------------------------------ black hole / nova

vec4 accretion(vec3 d, vec3 c, vec3 dn, float rs, float t, float wantFar) {
    float den = dot(d, dn);
    if (abs(den) < 1e-4) return vec4(0.0);
    // Place the hole far away so the disk keeps a clean, near-orthographic ellipse shape.
    const float DIST = 40.0;
    float tp = dot(c, dn) * DIST / den;
    if (tp <= 0.0) return vec4(0.0);
    bool far = tp > DIST;
    if ((wantFar > 0.5) != far) return vec4(0.0);
    vec3 hp = d * tp - c * DIST;
    float r = length(hp) / (rs * DIST);
    if (r < 1.5 || r > 7.0) return vec4(0.0);
    vec3 U;
    vec3 W;
    basis(dn, U, W);
    float phi = atan(dot(hp, W), dot(hp, U)) + t * 0.6 / pow(r, 1.5);
    vec2 pc = vec2(cos(phi), sin(phi)) * r;
    float streak = noise(vec3(pc * 1.6, r * 3.0)) * 0.6 + noise(vec3(pc * 4.5, r * 9.0)) * 0.4;
    float temp = pow(1.5 / r, 1.4);
    vec3 col = mix(vec3(0.95, 0.22, 0.55), vec3(1.0, 0.72, 0.82), temp);
    col = mix(col, vec3(1.0, 0.95, 0.97), temp * temp);
    float edge = smoothstep(1.5, 1.8, r) * smoothstep(7.0, 4.5, r);
    vec3 vel = normalize(cross(dn, hp));
    float beam = pow(clamp(1.0 + 0.35 * dot(vel, -d), 0.3, 2.0), 3.0);
    float inten = edge * (0.35 + 0.9 * streak) * temp * 2.6 * beam;
    return vec4(col * inten, clamp(edge * (0.5 + 0.5 * streak), 0.0, 1.0));
}

vec3 supernova(vec3 d, float px, vec3 c, float R, float t, int oct) {
    if (dot(d, c) < cos(R * 2.2)) return vec3(0.0);
    vec3 T;
    vec3 B;
    basis(c, T, B);
    vec2 p = vec2(dot(d, T), dot(d, B)) / R;
    float r = length(p);
    float fil = fbm(vec3(p * 3.5, t * 0.01), oct);
    float ridge = 1.0 - abs(fil * 2.0 - 1.0);
    float shell = exp(-pow((r - 1.0 - (fil - 0.5) * 0.25) / 0.11, 2.0));
    vec3 col = mix(vec3(1.0, 0.18, 0.22), vec3(1.0, 0.55, 0.3), ridge) * shell * (0.4 + 1.6 * pow(ridge, 3.0));
    col += vec3(0.25, 0.85, 1.0) * exp(-r * r / 0.35) * (0.15 + 0.5 * pow(fbm(vec3(p * 5.0, 3.0 + t * 0.01), oct), 2.0));
    float pulse = 0.7 + 0.3 * pow(0.5 + 0.5 * sin(t * 6.0), 8.0);
    float w0 = 0.02 + px / R;
    col += vec3(0.8, 0.95, 1.0) * exp(-r * r / (w0 * w0)) * 4.0 * pulse;
    float ba = t * 1.4;
    vec2 bd = vec2(cos(ba), sin(ba) * 0.55);
    bd /= length(bd);
    float along = dot(p, bd);
    float perp = abs(p.x * bd.y - p.y * bd.x);
    float bw = 0.015 + abs(along) * 0.06 + px / R;
    col += vec3(0.6, 0.85, 1.0) * exp(-perp * perp / (bw * bw)) * exp(-abs(along) * 1.6) * 1.1 * pulse;
    return col;
}

// ------------------------------------------------------------------ skies

vec3 skyNebulaDrift(vec3 d, vec3 cd, float px, float t, int oct) {
    vec3 col = mix(vec3(0.012, 0.004, 0.026), vec3(0.03, 0.008, 0.055), smoothstep(-0.2, 0.9, cd.y));
    float dust;
    col += nebula(cd * 1.6 + vec3(3.1, 0.7, 1.9), oct, t, vec3(0.30, 0.05, 0.55), vec3(0.85, 0.16, 0.62), vec3(1.0, 0.62, 0.95), dust) * 1.5;
    col += stars(cd, px, t, 1.0 - dust * 0.85);
    col += spiralGalaxy(cd, normalize(vec3(-0.6, 0.55, 0.58)), 0.13, 0.42, 0.6, t);
    vec3 L = normalize(vec3(-0.8, 0.35, 0.4));
    drawPlanet(col, cd, px, t, normalize(vec3(0.55, 0.42, -0.72)), 0.17, L,
               vec3(0.40, 0.18, 0.60), vec3(0.86, 0.52, 0.80), vec3(0.98, 0.86, 0.96), vec3(0.75, 0.45, 1.0), 0.9,
               14.0, 1.3, 0, 1.0, normalize(vec3(0.28, 1.0, 0.38)), vec3(0.85, 0.72, 0.95));
    drawPlanet(col, cd, px, t, normalize(vec3(0.95, 0.28, -0.12)), 0.035, L,
               vec3(0.42, 0.40, 0.48), vec3(0.76, 0.73, 0.82), vec3(0.9, 0.9, 1.0), vec3(0.6, 0.5, 0.9), 0.25,
               0.0, 4.2, 1, 0.0, normalize(vec3(0.1, 1.0, 0.0)), vec3(0.0));
    if (Toggles.x > 0.5) col += meteors(d, px, Anim.z, 1.0, vec3(0.85, 0.45, 1.0), 6.0, 0);
    if (Toggles.y > 0.5) {
        drawShip(col, d, px, Anim.y, 1.0, 0.034, 48.0, vec3(0.74, 0.72, 0.86), vec3(0.85, 0.5, 1.0), 2, L);
        drawShip(col, d, px, Anim.y, 11.0, 0.026, 63.0, vec3(0.74, 0.72, 0.86), vec3(0.4, 1.0, 0.75), 2, L);
    }
    if (Anim.w > 0.5) col += satellites(d, px, Anim.y);
    col += horizonHaze(d, vec3(0.24, 0.06, 0.34));
    return col;
}

vec3 skyAmethystFrost(vec3 d, vec3 cd, float px, float t, int oct) {
    vec3 col = mix(vec3(0.010, 0.007, 0.030), vec3(0.024, 0.018, 0.062), smoothstep(-0.2, 0.9, cd.y));
    float dust;
    col += nebula(cd * 1.4 + vec3(8.3, 2.1, 5.5), oct, t, vec3(0.16, 0.11, 0.48), vec3(0.52, 0.46, 0.98), vec3(0.88, 0.86, 1.0), dust) * 1.05;
    col += stars(cd, px, t, 1.0 - dust * 0.85);
    vec3 L = normalize(vec3(0.7, 0.45, 0.55));
    col += sunGlow(cd, px, L, 0.012, vec3(0.82, 0.78, 1.0)) * 0.8;
    drawPlanet(col, cd, px, t, normalize(vec3(-0.35, 0.2, -0.92)), 0.3, L,
               vec3(0.36, 0.30, 0.68), vec3(0.80, 0.76, 0.98), vec3(0.72, 0.52, 1.0), vec3(0.62, 0.52, 1.0), 1.2,
               0.0, 2.7, 2, 0.0, normalize(vec3(0.2, 1.0, 0.1)), vec3(0.0));
    drawPlanet(col, cd, px, t, normalize(vec3(-0.05, 0.42, -0.9)), 0.028, L,
               vec3(0.22, 0.2, 0.3), vec3(0.5, 0.47, 0.6), vec3(0.8, 0.78, 0.92), vec3(0.55, 0.5, 0.9), 0.2,
               0.0, 7.7, 1, 0.0, normalize(vec3(0.0, 1.0, 0.2)), vec3(0.0));
    drawStation(col, cd, px, t, normalize(vec3(0.62, 0.5, -0.6)), 0.12, L);
    if (Toggles.x > 0.5) col += meteors(d, px, Anim.z, 1.3, vec3(0.68, 0.6, 1.0), 7.0, 1);
    if (Toggles.y > 0.5) {
        drawShip(col, d, px, Anim.y, 2.0, 0.03, 42.0, vec3(0.8, 0.8, 0.95), vec3(0.62, 0.55, 1.0), 3, L);
        drawShip(col, d, px, Anim.y, 5.0, 0.024, 57.0, vec3(0.8, 0.8, 0.95), vec3(0.62, 0.55, 1.0), 3, L);
    }
    if (Anim.w > 0.5) col += satellites(d, px, Anim.y);
    col += horizonHaze(d, vec3(0.14, 0.11, 0.34));
    return col;
}

vec3 skyEventHorizon(vec3 d, vec3 cd, float px, float t, int oct) {
    vec3 c = normalize(vec3(0.25, 0.38, -0.89));
    float rs = 0.055;
    float dc = dot(cd, c);
    vec3 perp = cd - c * dc;
    float pl = max(length(perp), 1e-5);
    float ang = atan(pl, dc);
    float defl = rs * rs * 2.2 / max(ang, rs * 0.6);
    vec3 pdir = perp / pl;
    vec3 ld = c * cos(ang + defl) + pdir * sin(ang + defl);

    vec3 col = mix(vec3(0.008, 0.003, 0.022), vec3(0.02, 0.007, 0.045), smoothstep(-0.2, 0.9, ld.y));
    float dust;
    col += nebula(ld * 1.5 + vec3(1.3, 6.7, 2.2), oct, t, vec3(0.17, 0.04, 0.42), vec3(0.50, 0.10, 0.78), vec3(0.95, 0.55, 1.0), dust) * 0.9;
    col += stars(ld, px, t, 1.0 - dust * 0.85);

    vec3 sun = normalize(vec3(-0.6, 0.3, 0.75));
    drawPlanet(col, cd, px, t, normalize(vec3(-0.6, 0.22, -0.77)), 0.055, sun,
               vec3(0.16, 0.08, 0.36), vec3(0.46, 0.30, 0.78), vec3(0.82, 0.72, 1.0), vec3(0.62, 0.42, 1.0), 0.8,
               20.0, 3.9, 0, 0.0, normalize(vec3(0.3, 1.0, -0.2)), vec3(0.0));

    vec3 dn = normalize(vec3(0.05, 1.0, 0.05));
    float lensMask = smoothstep(rs * 4.5, rs * 1.6, ang);
    vec4 farDisk = accretion(cd, c, dn, sin(rs), t, 1.0);
    col = col * (1.0 - farDisk.a * 0.85) + farDisk.rgb;
    col += accretion(ld, c, dn, sin(rs), t, 1.0).rgb * lensMask * 0.55;
    float hole = smoothstep(rs * 1.02 + px, rs * 1.02 - px, ang);
    col *= 1.0 - hole;
    float pr = (ang - rs * 1.06) / (rs * 0.035 + px);
    col += vec3(1.0, 0.82, 0.95) * exp(-pr * pr) * 1.6;
    col += vec3(0.9, 0.35, 0.8) * exp(-max(ang - rs, 0.0) / (rs * 0.6)) * 0.25 * (1.0 - hole);
    vec4 nearDisk = accretion(cd, c, dn, sin(rs), t, 0.0);
    col = col * (1.0 - nearDisk.a * 0.85) + nearDisk.rgb;

    if (Toggles.w > 0.5) col += comet(cd, px, normalize(vec3(-0.75, 0.45, -0.48)), sun, t, vec3(0.55, 0.45, 1.0), vec3(1.0, 0.8, 0.9));
    if (Toggles.x > 0.5) col += meteors(d, px, Anim.z, 0.9, vec3(0.92, 0.45, 1.0), 6.0, 2);
    if (Toggles.y > 0.5) {
        drawShip(col, d, px, Anim.y, 3.0, 0.036, 58.0, vec3(0.55, 0.5, 0.62), vec3(1.0, 0.35, 0.85), 4, sun);
        drawShip(col, d, px, Anim.y, 12.0, 0.026, 71.0, vec3(0.55, 0.5, 0.62), vec3(0.55, 0.45, 1.0), 4, sun);
    }
    if (Anim.w > 0.5) col += satellites(d, px, Anim.y);
    col += horizonHaze(d, vec3(0.17, 0.05, 0.28));
    return col;
}

vec3 skyRoyalCore(vec3 d, vec3 cd, float px, float t, int oct) {
    vec3 col = vec3(0.010, 0.006, 0.024);
    float dust;
    vec3 nrm = normalize(vec3(0.42, 0.25, 0.87));
    col += galaxyBand(cd, nrm, normalize(vec3(0.6, 0.55, -0.45)), vec3(0.42, 0.26, 0.95), vec3(1.0, 0.70, 0.88), oct, dust);
    col += stars(cd, px, t, 1.0 - dust * 0.9);
    vec3 L = normalize(vec3(0.6, 0.55, -0.45));

    vec3 beltN = normalize(vec3(-0.15, 1.0, 0.25));
    vec3 bd = rotAxis(beltN, t * 0.004) * cd;
    float bh = dot(cd, beltN);
    float bandMask = exp(-bh * bh / 0.006);
    col += vec3(0.40, 0.30, 0.48) * bandMask * (0.05 + 0.08 * fbm(bd * 9.0, 3));
    if (bandMask > 0.02) {
        float face;
        vec2 uv = cubeUV(bd, face);
        for (int layer = 0; layer < 2; layer++) {
            float scale = layer == 0 ? 24.0 : 52.0;
            vec2 cell = floor(uv * scale);
            vec3 h = hash33(vec3(cell, face * 5.0 + 91.0 + float(layer) * 40.0));
            if (h.x > (layer == 0 ? 0.35 : 0.5) * bandMask) continue;
            vec2 sc = (cell + 0.3 + 0.4 * hash33(vec3(cell + 3.3, face + 17.0 + float(layer))).xy) / scale;
            vec2 du = uv - sc;
            float rad = (0.07 + 0.11 * h.y) / scale;
            float a = atan(du.y, du.x) + t * 0.05 * (h.z - 0.5);
            float rr = rad * (1.0 + 0.2 * sin(a * 3.0 + h.z * 6.0) + 0.1 * sin(a * 5.0 + h.x * 9.0));
            float dist = length(du);
            float cov = smoothstep(rr + px, rr - px, dist);
            if (cov <= 0.0) continue;
            vec3 n3 = normalize(vec3(du / rr, sqrt(max(1.0 - (dist / rr) * (dist / rr), 0.0)) + 0.15));
            float lit = clamp(dot(n3, normalize(vec3(-0.55, 0.45, 0.7))), 0.0, 1.0);
            float grain = 0.8 + 0.4 * noise(vec3(du / rad * 2.5, h.x * 10.0));
            vec3 rock = mix(vec3(0.40, 0.35, 0.42), vec3(0.55, 0.50, 0.58), h.z) * (0.05 + 1.05 * lit) * grain;
            rock += vec3(0.95, 0.8, 1.0) * pow(1.0 - n3.z, 4.0) * lit * 0.4;
            col = mix(col, rock, cov);
        }
    }

    drawPlanet(col, cd, px, t, normalize(vec3(-0.55, 0.3, 0.78)), 0.2, L,
               vec3(0.34, 0.17, 0.36), vec3(0.72, 0.50, 0.66), vec3(0.96, 0.82, 0.92), vec3(0.86, 0.5, 0.95), 0.6,
               0.0, 5.1, 1, 0.0, normalize(vec3(0.15, 1.0, -0.1)), vec3(0.0));
    drawPlanet(col, cd, px, t, normalize(vec3(-0.25, 0.48, 0.84)), 0.03, L,
               vec3(0.45, 0.43, 0.48), vec3(0.75, 0.72, 0.78), vec3(0.9), vec3(0.65, 0.6, 0.8), 0.15,
               0.0, 8.8, 1, 0.0, normalize(vec3(0.0, 1.0, 0.0)), vec3(0.0));
    drawPlanet(col, cd, px, t, normalize(vec3(-0.85, 0.15, 0.5)), 0.018, L,
               vec3(0.5, 0.42, 0.5), vec3(0.8, 0.72, 0.8), vec3(0.9), vec3(0.65, 0.6, 0.8), 0.15,
               0.0, 9.9, 1, 0.0, normalize(vec3(0.0, 1.0, 0.0)), vec3(0.0));
    if (Toggles.w > 0.5) col += comet(cd, px, normalize(vec3(0.3, 0.62, 0.72)), L, t, vec3(0.55, 0.5, 1.0), vec3(1.0, 0.85, 0.95));
    if (Toggles.x > 0.5) col += meteors(d, px, Anim.z, 1.2, vec3(0.85, 0.75, 1.0), 11.0, 3);
    if (Toggles.y > 0.5) {
        drawShip(col, d, px, Anim.y, 4.0, 0.05, 80.0, vec3(0.72, 0.7, 0.8), vec3(1.0, 0.6, 0.35), 5, L);
        drawShip(col, d, px, Anim.y, 6.0, 0.022, 40.0, vec3(0.8, 0.78, 0.88), vec3(1.0, 0.5, 0.85), 0, L);
        drawShip(col, d, px, Anim.y, 13.0, 0.02, 47.0, vec3(0.8, 0.78, 0.88), vec3(1.0, 0.5, 0.85), 0, L);
    }
    if (Event.y > 0.5) goobaaRocket(col, d, px, Anim.y, L, Event.x);
    if (Anim.w > 0.5) col += satellites(d, px, Anim.y);
    col += horizonHaze(d, vec3(0.13, 0.08, 0.27));
    return col;
}

vec3 skyMagentaNova(vec3 d, vec3 cd, float px, float t, int oct) {
    vec3 col = mix(vec3(0.02, 0.003, 0.016), vec3(0.045, 0.006, 0.036), smoothstep(-0.2, 0.9, cd.y));
    float dust;
    col += nebula(cd * 1.5 + vec3(4.4, 9.1, 0.6), oct, t, vec3(0.40, 0.03, 0.24), vec3(0.78, 0.10, 0.62), vec3(1.0, 0.55, 0.78), dust) * 0.95;
    col += stars(cd, px, t, 1.0 - dust * 0.85);
    col += supernova(cd, px, normalize(vec3(0.2, 0.6, -0.78)), 0.13, t, oct);
    vec3 sunA = normalize(vec3(-0.7, 0.18, 0.69));
    vec3 sunB = normalize(vec3(-0.6, 0.24, 0.76));
    col += sunGlow(cd, px, sunA, 0.03, vec3(1.0, 0.5, 0.55));
    col += sunGlow(cd, px, sunB, 0.018, vec3(0.72, 0.62, 1.0));
    drawPlanet(col, cd, px, t, normalize(vec3(0.75, 0.22, 0.62)), 0.13, sunA,
               vec3(0.05, 0.025, 0.06), vec3(0.17, 0.08, 0.15), vec3(1.0, 0.22, 0.72), vec3(1.0, 0.32, 0.72), 0.6,
               0.0, 6.6, 3, 0.0, normalize(vec3(-0.3, 1.0, 0.15)), vec3(0.0));
    if (Toggles.x > 0.5) col += meteors(d, px, Anim.z, 1.6, vec3(1.0, 0.3, 0.55), 9.0, 4);
    if (Toggles.y > 0.5) {
        drawShip(col, d, px, Anim.y, 7.0, 0.06, 90.0, vec3(0.66, 0.6, 0.66), vec3(1.0, 0.3, 0.6), 1, sunA);
        drawShip(col, d, px, Anim.y, 8.0, 0.03, 38.0, vec3(0.6, 0.5, 0.6), vec3(1.0, 0.3, 0.75), 6, sunA);
        drawShip(col, d, px, Anim.y, 9.0, 0.026, 46.0, vec3(0.6, 0.5, 0.6), vec3(1.0, 0.3, 0.75), 6, sunA);
    }
    if (Anim.w > 0.5) col += satellites(d, px, Anim.y);
    col += horizonHaze(d, vec3(0.3, 0.05, 0.2));
    return col;
}

// ------------------------------------------------------------------ non-space skies

vec3 skySynthwave(vec3 d, vec3 cd, float px, float t, int oct) {
    float y = d.y;
    vec3 col = mix(vec3(1.0, 0.36, 0.42), vec3(0.55, 0.08, 0.5), smoothstep(-0.02, 0.2, y));
    col = mix(col, vec3(0.06, 0.01, 0.14), smoothstep(0.18, 0.75, y));
    col = mix(col, vec3(0.1, 0.0, 0.14), smoothstep(0.0, -0.25, y));
    col += stars(cd, px, t, smoothstep(0.25, 0.65, y)) * 0.8;

    vec3 S = normalize(vec3(0.0, 0.2, -1.0));
    float ang = acos(clamp(dot(d, S), -1.0, 1.0));
    const float R = 0.3;
    vec3 sUp = normalize(vec3(0.0, 1.0, 0.0) - S * S.y);
    float v = dot(d - S * dot(d, S), sUp) / R;
    float disk = smoothstep(R + px, R - px, ang);
    float stripe = 1.0;
    if (v < 0.45) {
        float k = fract(v * 7.0 + t * 0.2);
        float gap = mix(0.05, 0.6, clamp((0.45 - v) / 1.4, 0.0, 1.0));
        float aa = px / R * 6.0 + 0.01;
        stripe = smoothstep(gap - aa, gap + aa, k);
    }
    vec3 sunCol = mix(vec3(1.0, 0.18, 0.6), vec3(1.0, 0.88, 0.32), smoothstep(-0.9, 0.9, v));
    col = mix(col, sunCol * 1.5, disk * stripe);
    col += sunCol * exp(-max(ang - R, 0.0) / 0.1) * 0.4 * (1.0 - disk);
    col += vec3(1.0, 0.3, 0.6) * exp(-ang * 2.0) * 0.12;

    float az = atan(d.x, -d.z);
    float m = fbm(vec3(az * 2.6, 1.7, 0.0), 4);
    float m2 = fbm(vec3(az * 6.0, 4.1, 2.0), 3);
    float ridge = 1.0 - abs(m2 * 2.0 - 1.0);
    float mh = 0.01 + 0.17 * pow(m, 2.0) + 0.035 * ridge * m;
    float mount = smoothstep(mh + px, mh - px, y);
    float grid = smoothstep(0.08, 0.0, abs(fract(az * 18.0) - 0.5) - 0.44) + smoothstep(0.08, 0.0, abs(fract((mh - y) * 90.0) - 0.5) - 0.44);
    col = mix(col, vec3(0.08, 0.0, 0.14) + vec3(0.0, 0.5, 0.8) * clamp(grid, 0.0, 1.0) * 0.18 * smoothstep(-0.06, mh, y), mount);
    col += vec3(0.1, 0.95, 1.0) * exp(-abs(y - mh) / (0.0025 + px)) * 0.9 * step(-0.02, y);
    if (Toggles.x > 0.5) col += meteors(d, px, Anim.z, 1.0, vec3(1.0, 0.4, 0.85), 5.0, 0);
    if (Anim.w > 0.5) col += satellites(d, px, Anim.y);
    return col;
}

vec3 skyAurora(vec3 d, vec3 cd, float px, float t, int oct) {
    vec3 col = mix(vec3(0.03, 0.04, 0.1), vec3(0.006, 0.008, 0.03), smoothstep(0.0, 0.8, d.y));
    col += stars(cd, px, t, 1.0) * 0.9;
    if (d.y > 0.0) {
        vec3 acc = vec3(0.0);
        for (int j = 0; j < 3; j++) {
            float fj = float(j);
            float ca = fj * 2.1 + 0.4;
            vec2 bdir = vec2(cos(ca), sin(ca));
            float off = j == 0 ? 0.0 : 3.5;
            vec2 uvMid = d.xz / max(d.y, 0.03) * 1.6;
            float alongMid = dot(uvMid, vec2(-bdir.y, bdir.x));
            float warp = (fbm(vec3(alongMid * 0.125, fj * 4.0, t * 0.02), 3) - 0.5) * 4.5;
            for (int i = 0; i < 4; i++) {
                float fi = float(i);
                float h = 1.0 + fi * 0.4;
                vec2 uv = d.xz / max(d.y, 0.03) * h;
                float along = dot(uv, vec2(-bdir.y, bdir.x));
                float wave = sin(along * 0.3 + t * 0.07 + fi * 0.4 + fj * 2.0) * 1.6 + warp * (h / 1.6);
                float f = dot(uv, bdir) - off - wave;
                float band = exp(-f * f * 0.3);
                float rays = 0.55 + 0.45 * noise(vec3(along * 2.4, fi * 3.0 + fj * 7.0, t * 0.25));
                vec3 c = mix(vec3(0.1, 1.0, 0.55), vec3(0.75, 0.3, 1.0), fi / 3.0);
                if (j == 1) c = mix(vec3(0.2, 0.9, 1.0), vec3(0.9, 0.35, 0.9), fi / 3.0);
                acc += c * band * rays * (1.0 - fi * 0.18) * 0.28;
            }
        }
        col += acc * smoothstep(0.0, 0.12, d.y);
    }
    vec3 M = normalize(vec3(0.7, 0.45, 0.4));
    float ma = acos(clamp(dot(d, M), -1.0, 1.0));
    vec3 M2 = normalize(M + vec3(0.012, 0.008, -0.006));
    float moon = smoothstep(0.035 + px, 0.035 - px, ma) * (1.0 - smoothstep(0.034 + px, 0.034 - px, acos(clamp(dot(d, M2), -1.0, 1.0))));
    col += vec3(0.95, 0.95, 1.0) * moon * 1.6 + vec3(0.6, 0.7, 1.0) * exp(-ma / 0.06) * 0.12;
    if (Toggles.x > 0.5) col += meteors(d, px, Anim.z, 0.8, vec3(0.6, 1.0, 0.8), 4.0, 0);
    if (Anim.w > 0.5) col += satellites(d, px, Anim.y);
    col += horizonHaze(d, vec3(0.05, 0.12, 0.2));
    return col;
}

vec3 skyDreamy(vec3 d, vec3 cd, float px, float t, int oct) {
    float y = d.y;
    vec3 col = mix(vec3(1.0, 0.72, 0.64), vec3(0.96, 0.62, 0.86), smoothstep(-0.05, 0.18, y));
    col = mix(col, vec3(0.74, 0.6, 1.0), smoothstep(0.15, 0.45, y));
    col = mix(col, vec3(0.45, 0.5, 0.98), smoothstep(0.45, 1.0, y));
    vec3 S = normalize(vec3(0.6, 0.18, -0.6));
    float sa = acos(clamp(dot(d, S), -1.0, 1.0));
    col += vec3(1.0, 0.9, 0.75) * (exp(-sa / 0.08) * 0.8 + exp(-sa / 0.5) * 0.25);
    if (y > -0.02) {
        vec2 uv = d.xz / max(y + 0.06, 0.02) * 1.4 + vec2(t * 0.05, t * 0.02);
        float n = fbm(vec3(uv * 0.45, t * 0.01), oct);
        float n2 = fbm(vec3(uv * 0.45 + vec2(0.4, 0.3), t * 0.01), oct);
        float cloud = smoothstep(0.44, 0.62, n) * smoothstep(-0.02, 0.12, y);
        float shade = clamp((n - n2) * 4.0 + 0.6, 0.0, 1.0);
        vec3 cc = mix(vec3(0.7, 0.52, 0.85), vec3(1.0, 0.96, 0.98), shade);
        cc += vec3(1.0, 0.85, 0.7) * exp(-sa / 0.3) * 0.25 * shade;
        col = mix(col, cc, cloud);
    }
    vec3 acc = vec3(0.0);
    for (int i = 0; i < 24; i++) {
        float fi = float(i);
        vec3 h = hash31(fi * 13.7 + 2.0);
        float az = h.x * TAU + sin(t * 0.05 + fi) * 0.05;
        float el = -0.05 + fract(h.y + t * 0.004 * (0.6 + h.z)) * 0.95;
        vec3 lp = vec3(cos(az) * cos(el), sin(el), sin(az) * cos(el));
        vec3 o = d - lp;
        float sz = 0.005 + 0.005 * h.z;
        float r2 = dot(o, o);
        float flick = 0.8 + 0.2 * sin(t * 6.0 + fi * 3.0);
        float life = smoothstep(-0.05, 0.05, el) * smoothstep(0.9, 0.6, el);
        acc += (vec3(1.0, 0.62, 0.25) * exp(-r2 / (sz * sz + px * px)) * 2.0 + vec3(1.0, 0.5, 0.2) * exp(-r2 / (sz * sz * 16.0)) * 0.35) * flick * life;
    }
    col += acc;
    if (Toggles.x > 0.5) col += meteors(d, px, Anim.z, 0.6, vec3(1.0, 0.9, 1.0), 3.0, 1);
    return col;
}

float batShape(vec2 p, float flap) {
    vec2 q = vec2(abs(p.x), p.y);
    float body = length(p * vec2(1.6, 1.0)) - 0.16;
    float wing = sdTri(q, vec2(0.08, 0.05), vec2(0.95, 0.25 + flap), vec2(0.55, -0.12));
    float notch = length(q - vec2(0.6, -0.2)) - 0.14;
    return min(body, max(wing, -notch));
}

vec3 skyBloodMoon(vec3 d, vec3 cd, float px, float t, int oct) {
    vec3 col = mix(vec3(0.16, 0.02, 0.05), vec3(0.03, 0.005, 0.03), smoothstep(-0.05, 0.7, d.y));
    col += stars(cd, px, t, smoothstep(0.1, 0.5, d.y)) * 0.5;
    vec3 M = normalize(vec3(-0.3, 0.32, -0.9));
    float ma = acos(clamp(dot(d, M), -1.0, 1.0));
    col += vec3(1.0, 0.15, 0.08) * (exp(-max(ma - 0.15, 0.0) / 0.06) * 0.5 + exp(-ma / 0.6) * 0.18);
    drawPlanet(col, d, px, t * 0.2, M, 0.15, normalize(-M + vec3(0.12, 0.1, 0.0)),
               vec3(0.45, 0.06, 0.04), vec3(0.85, 0.22, 0.12), vec3(1.0, 0.5, 0.3), vec3(1.0, 0.2, 0.1), 0.5,
               0.0, 2.2, 1, 0.0, normalize(vec3(0.0, 1.0, 0.1)), vec3(0.0));
    float flash = pow(max(sin(t * 0.37) * sin(t * 1.13 + 1.0) * sin(t * 2.9), 0.0), 6.0) * 6.0;
    if (d.y > -0.02) {
        vec2 uv = d.xz / max(d.y + 0.08, 0.02) + vec2(t * 0.18, t * 0.05);
        float n = fbm(vec3(uv * 0.35, t * 0.03), oct);
        float cloud = smoothstep(0.44, 0.6, n) * smoothstep(-0.02, 0.2, d.y);
        vec3 cc = mix(vec3(0.03, 0.005, 0.02), vec3(0.18, 0.02, 0.06), smoothstep(0.5, 0.8, n));
        cc += vec3(1.0, 0.25, 0.15) * exp(-ma / 0.35) * 0.35 * (1.0 - smoothstep(0.55, 0.8, n));
        cc += vec3(0.9, 0.7, 1.0) * flash * smoothstep(0.5, 0.75, n) * 0.25;
        col = mix(col, cc, cloud * 0.95);
    }
    col += vec3(0.8, 0.6, 1.0) * flash * 0.04;
    for (int i = 0; i < 4; i++) {
        float fi = float(i);
        float bt = Anim.y * (0.9 + fi * 0.15) + fi * 9.0;
        float a = -0.55 + fract(bt * 0.025) * 1.1;
        vec3 bc = normalize(M + vec3(a * 0.9, sin(bt * 0.4 + fi) * 0.06 + (fi - 1.5) * 0.06, a * 0.2));
        vec3 bu = normalize(vec3(0.0, 1.0, 0.0) - bc * bc.y);
        vec3 br = normalize(cross(bc, bu));
        float bs = 0.014 + 0.004 * fi;
        if (dot(d, bc) < 0.995) continue;
        vec2 bp = vec2(dot(d, br), dot(d, bu)) / bs;
        float flap = sin(bt * 14.0) * 0.45;
        float cov = smoothstep(px / bs, -px / bs, batShape(bp, flap));
        col = mix(col, vec3(0.02, 0.0, 0.01), cov * smoothstep(0.0, 0.08, fract(bt * 0.025)) * smoothstep(1.0, 0.92, fract(bt * 0.025)));
    }
    if (Toggles.x > 0.5) col += meteors(d, px, Anim.z, 0.7, vec3(1.0, 0.3, 0.2), 4.0, 4);
    col += horizonHaze(d, vec3(0.3, 0.04, 0.06));
    return col;
}

// ------------------------------------------------------------------ main

void main() {
    vec4 farPoint = InvViewProj * vec4(ndcPos, 1.0, 1.0);
    vec3 dir = normalize(farPoint.xyz / farPoint.w);
    float px = length(fwidth(dir));
    gDx = dFdx(dir);
    gDy = dFdy(dir);

    float t = Params.x;
    int oct = int(Params.w + 0.5);
    vec3 cd = rotAxis(normalize(vec3(0.25, 1.0, 0.15)), Anim.x) * dir;

    // SKY is injected per pipeline so each sky compiles into its own small, fast shader.
#if SKY == 1
    vec3 col = skyAmethystFrost(dir, cd, px, t, oct);
#elif SKY == 2
    vec3 col = skyEventHorizon(dir, cd, px, t, oct);
#elif SKY == 3
    vec3 col = skyRoyalCore(dir, cd, px, t, oct);
#elif SKY == 4
    vec3 col = skyMagentaNova(dir, cd, px, t, oct);
#elif SKY == 5
    vec3 col = skySynthwave(dir, cd, px, t, oct);
#elif SKY == 6
    vec3 col = skyAurora(dir, cd, px, t, oct);
#elif SKY == 7
    vec3 col = skyDreamy(dir, cd, px, t, oct);
#elif SKY == 8
    vec3 col = skyBloodMoon(dir, cd, px, t, oct);
#else
    vec3 col = skyNebulaDrift(dir, cd, px, t, oct);
#endif
    // Never true; keeps both samplers alive in every SKY variant so the pipeline layout always matches.
    if (Params.w < -1.0) col += texelFetch(SkinAtlas, ivec2(0), 0).rgb + texture(NoiseTex, vec2(0.5)).rgb;
    col = max(col * Params.z, vec3(0.0));
    col = vec3(1.0) - exp(-col * 1.2);
    col += (hash13(vec3(gl_FragCoord.xy, 7.0)) - 0.5) / 255.0;
    fragColor = vec4(col, clamp(Params.y, 0.0, 1.0));
}
