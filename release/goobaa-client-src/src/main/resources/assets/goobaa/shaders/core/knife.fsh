#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// Goobaa knives: real-time metal per pixel.
//   TextureMat[0] = shine (at, gain, tail, blade start x)
//   TextureMat[1] = (blade length, halo, glint, time)
//   TextureMat[2] = (glow colour rgb, has occlusion/roughness/metal map)
//   TextureMat[3] = (has normal map, block light, sky light, mode: 0 model texture, 1 finish on the blade, 2 baked finish)

uniform sampler2D Sampler0; // base colour (or the baked finish)
uniform sampler2D Sampler1; // occlusion, roughness, metal
uniform sampler2D Sampler2; // lightmap
uniform sampler2D Sampler3; // normal map
uniform sampler2D Sampler4; // finish pattern
uniform sampler2D Sampler5; // enchantment glint

in vec3 viewPos;
in vec3 viewNormal;
in vec3 modelPos;
in vec3 modelNormal;
in vec2 texCoord;
in vec4 vertexColor;
in vec4 surface;

out vec4 fragColor;

const float PI = 3.14159265;
const float V_SCALE = 511.0 / 520.0;

float sweep(float x) {
    float d = x - (TextureMat[0].w + TextureMat[1].x * TextureMat[0].x);
    float tail = TextureMat[0].z;
    if (tail <= 0.0) { float k = d / 2.6; return exp(-k * k); }
    if (d > 0.0) { float k = d / 1.5; return exp(-k * k); }
    return exp(d / tail);
}

// A photo studio round the knife (in view space): dark floor, soft bright ceiling, a long strip light up and to the left,
// a cool fill from the right. Rough metal sees it blurred.
vec3 studio(vec3 r, float rough) {
    float up = r.y;
    vec3 c = mix(vec3(0.07, 0.07, 0.08), vec3(0.40, 0.42, 0.45), smoothstep(-0.65, 0.0, up));
    c = mix(c, vec3(0.85, 0.87, 0.90), smoothstep(0.05, 0.8, up));
    float w = mix(0.05, 0.45, rough);
    float strip = exp(-pow((r.x + 0.28) / w, 2.0)) * smoothstep(-0.1, 0.35, up);
    c += vec3(1.25, 1.22, 1.15) * strip * mix(1.0, 0.3, rough);
    float fill = exp(-pow((r.x - 0.78) / (w * 1.6), 2.0)) * smoothstep(-0.45, 0.15, up);
    c += vec3(0.30, 0.38, 0.52) * fill * 0.55;
    // a big soft light behind you (the photographer's fill): a blade turned flat to you catches it instead of going dark
    float front = smoothstep(-0.2, 0.9, r.z) * smoothstep(-0.7, 0.2, up);
    c += vec3(0.62, 0.63, 0.66) * front;
    return mix(c, vec3(0.38, 0.40, 0.43), rough * rough * 0.75);
}

// Chrome: what a mirror sees in the same studio, crisp: a bright sky going white overhead, a sharp dark horizon band,
// warm dim ground, and hard strip lights. Polished chrome shows these as clean light / dark bands that slide as it turns.
vec3 chromeEnv(vec3 r) {
    float up = r.y;
    vec3 sky = mix(vec3(0.42, 0.48, 0.58), vec3(0.95, 0.97, 1.0), smoothstep(0.2, 0.9, up));
    vec3 ground = mix(vec3(0.20, 0.19, 0.18), vec3(0.03, 0.03, 0.035), smoothstep(0.0, -0.45, up));
    vec3 c = mix(ground, sky, smoothstep(-0.015, 0.015, up));
    // the dark line where sky meets ground, the signature of chrome
    c *= 1.0 - 0.85 * exp(-pow((up + 0.03) / 0.035, 2.0));
    // hard strip lights up and to the left and right, and a bright window behind you
    c += vec3(1.6) * exp(-pow((r.x + 0.28) / 0.045, 2.0)) * smoothstep(-0.05, 0.25, up);
    c += vec3(0.9, 0.95, 1.1) * exp(-pow((r.x - 0.7) / 0.06, 2.0)) * smoothstep(-0.3, 0.1, up);
    c += vec3(0.3) * smoothstep(0.7, 0.98, r.z) * smoothstep(-0.2, 0.3, up);
    return c;
}

vec3 normalMapped(vec3 n) {
    vec3 dp1 = dFdx(viewPos), dp2 = dFdy(viewPos);
    vec2 du1 = dFdx(texCoord), du2 = dFdy(texCoord);
    vec3 p2 = cross(dp2, n), p1 = cross(n, dp1);
    vec3 t = p2 * du1.x + p1 * du2.x;
    vec3 b = p2 * du1.y + p1 * du2.y;
    float s = inversesqrt(max(max(dot(t, t), dot(b, b)), 1e-12));
    vec3 m = texture(Sampler3, texCoord).xyz * 2.0 - 1.0;
    return normalize(mat3(t * s, b * s, n) * m);
}

float hash3(vec3 p) {
    p = fract(p * vec3(443.897, 441.423, 437.195));
    p += dot(p, p.yzx + 19.19);
    return fract((p.x + p.y) * p.z);
}

// The Karambit's handle relief (in handle widths): ribs by the guard, a raised middle panel, grooves by the ring
float karRibZone(float run) { return smoothstep(0.02, 0.05, run) * (1.0 - smoothstep(0.2, 0.26, run)); }
float karRibs(float run, float ac) { return 0.5 + 0.5 * cos(2.0 * PI * (run * 32.0 + ac * 0.7)); }
float karBackZone(float run) { return smoothstep(0.84, 0.86, run) * (1.0 - smoothstep(0.94, 0.96, run)); }
float karBack(float run) { return 0.5 + 0.5 * cos(2.0 * PI * run * 55.0); }
float karPanel(float run, float ac) {
    return smoothstep(0.34, 0.39, run) * (1.0 - smoothstep(0.79, 0.84, run)) * (1.0 - smoothstep(0.32, 0.4, abs(ac)));
}
// The Huntsman's handle relief: grip ribs over the finger area, a slightly raised panel by the pommel
float huntRibZone(float run) { return smoothstep(0.1, 0.14, run) * (1.0 - smoothstep(0.6, 0.66, run)); }
float huntRibs(float run, float ac) { return 0.5 + 0.5 * cos(2.0 * PI * (run * 26.0 - ac * 0.35)); }
float huntPanel(float run) { return smoothstep(0.7, 0.74, run) * (1.0 - smoothstep(0.92, 0.96, run)); }
float huntHeight(float run, float ac) {
    return 0.05 * huntRibs(run, ac) * huntRibZone(run) + 0.04 * huntPanel(run) * (1.0 - smoothstep(0.55, 0.7, abs(ac)))
        - 0.06 * smoothstep(0.78, 1.0, abs(ac));
}

float karHeight(float run, float ac) {
    return 0.1 * karPanel(run, ac) + 0.05 * karRibs(run, ac) * karRibZone(run) + 0.07 * karBack(run) * karBackZone(run)
        - 0.06 * smoothstep(0.78, 1.0, abs(ac));
}

// how far up the butterfly's strip stands at a point of the handle face (0 off it, 1 on top), with a rounded shoulder
float stripRaise(float p, float wv, float a0, float a1, float halfW) {
    float centre = ModelOffset.y + ModelOffset.z * p + ColorModulator.g * p * p;
    float across = abs(wv - centre) / halfW;
    float alongA = max(max(a0 + 0.36 * halfW - p, p - (a1 - 0.36 * halfW)), 0.0) / halfW;
    float d = length(vec2(alongA, across));
    return 1.0 - smoothstep(0.24, 0.38, d);
}

void main() {
    vec4 base = texture(Sampler0, texCoord) * vertexColor;
    if (base.a < 0.1) discard;
    float metal = surface.x, rough = max(surface.y, 0.04), ao = surface.z;
    int partFlags = int(surface.w * 255.0 + 0.5);
    bool blade = (partFlags & 1) != 0;
    // the knife fire's first pass: everything but the blade (glint slot + 10)
    if (TextureMat[1].z > 5.0 && blade) discard;

    float mode = TextureMat[3].w;
    float inlay = 0.0;
    float designOnly = 0.0;
    // a height on the surface (model units): the raised strips and the sunk screw holes, lit as real relief
    vec3 bumpGrad = vec3(0.0);
    // the pivot screws and the groove round each strip, kept for Chrome (which repaints the handle afterwards)
    float screwHole = 0.0, screwBevel = 0.0, screwFacing = 0.0, stripRim = 0.0;
    // a brass screw head (the Huntsman's): keeps its own colour where the metal would otherwise tint it grey
    float brassScrew = 0.0;

    if (TextureMat[2].w > 0.5) {
        vec3 orm = texture(Sampler1, texCoord).rgb;
        ao *= orm.r;
        rough = max(orm.g, 0.04);
        metal = orm.b;
    }
    if (ColorModulator.a > 0.5 && !blade) {
        // a painted grip (black / graphite): smooth matte, keeping the model's own detail as light and shade (no fine
        // pattern on it: at hand distance that only flickers into pixels)
        float lum = dot(base.rgb, vec3(0.299, 0.587, 0.114));
        vec3 gripColour = ModelOffset.x > 0.5 ? vec3(fract(ColorModulator.r)) : ColorModulator.rgb;
        base.rgb = gripColour * (0.55 + 0.9 * lum);
        metal = min(metal, 0.1);
        rough = max(rough, 0.6);
        if (ModelOffset.x > 0.5) {
            // the CS butterfly look: a strip in the design colour set into each flat side of the handle, between its holes,
            // round-ended, with a thin dark groove round them
            // a one-piece knife's handle carries its grip style in the thousands
            int gripStyle = int(floor(ModelOffset.x / 1000.0));
            float restX = ModelOffset.x - float(gripStyle) * 1000.0;
            // a one-piece handle in its grip style also carries its across axis (in the two hundreds)
            int gW = gripStyle > 0 ? int(floor(restX / 200.0)) : 0;
            float codeX = gripStyle > 0 ? restX - float(gW) * 200.0 : restX;
            int code = int(floor(codeX / 10.0)) - 1;
            float b1 = codeX - float(code + 1) * 10.0 - 2.0;
            if (code >= 12 && gripStyle > 0) {
                // a one-piece knife's handle in its CS look (run: 0 at the guard, 1 at the pommel; across: -1..1 over the
                // handle's width, following its curve)
                int RL = code - 12;
                int W = gW;
                int T = 3 - RL - W;
                float gFrom = ModelOffset.y, gTo = ModelOffset.z;
                float len = max(abs(gTo - gFrom), 1e-4);
                float run = (modelPos[RL] - gFrom) / (gTo - gFrom);
                if (b1 < 0.5) run = 1.0 - run;
                float dRun = (b1 < 0.5 ? -1.0 : 1.0) / (gTo - gFrom);
                float grey = fract(ColorModulator.r);
                float halfW = max(floor(ColorModulator.r) / 2000.0, 1e-4);
                float pL = modelPos[RL];
                float centre = ColorModulator.g + ColorModulator.b * pL + (ColorModulator.a - 1000.0) * pL * pL;
                float across = (modelPos[W] - centre) / halfW;
                vec3 nmA = abs(normalize(modelNormal));
                float side = smoothstep(0.5, 0.8, nmA[T]);
                if (gripStyle == 1) {
                    // Karambit (the CS one): black moulded rubber. Raised ribs by the guard, a raised panel in the middle
                    // with two silver screws, deep grooves by the ring, machined lines along the edges, a fine texture and
                    // light scratches. All of it real relief: the slopes tilt the surface, so the light picks them out
                    float er = 0.004, ea = 0.02;
                    float h0 = karHeight(run, across);
                    float dHr = (karHeight(run + er, across) - karHeight(run - er, across)) / (2.0 * er);
                    float dHa = (karHeight(run, across + ea) - karHeight(run, across - ea)) / (2.0 * ea);
                    float amp = halfW * side;
                    bumpGrad[RL] += dHr * amp * dRun;
                    bumpGrad[W] += dHa * amp / halfW;
                    float g0 = max(grey, 0.05) + 0.03;
                    vec3 c = vec3(g0);
                    // grooves darker, tops a touch lighter
                    float ribs = karRibs(run, across), back = karBack(run);
                    c *= mix(1.0, 0.7 + 0.45 * ribs, step(0.001, karRibZone(run)));
                    c *= mix(1.0, 0.65 + 0.5 * back, step(0.001, karBackZone(run)));
                    // the panel: smoother and a little glossier, a dark seam round it
                    float panel = karPanel(run, across);
                    float seam = clamp(abs(dHa) * 0.02 + abs(dHr) * 0.0015, 0.0, 1.0) * (1.0 - step(0.999, panel));
                    c *= 1.0 - 0.45 * seam * side;
                    // fine moulded texture on the plain rubber (fades out where it would be smaller than a pixel)
                    vec2 kp = vec2(run * 120.0, across * 9.0);
                    float kf = clamp(1.6 - max(fwidth(kp.x), fwidth(kp.y)) * 3.0, 0.0, 1.0) * (1.0 - panel) * (1.0 - karRibZone(run)) * (1.0 - karBackZone(run));
                    float kd = abs(fract(kp.x + kp.y) - 0.5) + abs(fract(kp.x - kp.y) - 0.5);
                    c *= 1.0 + 0.16 * (smoothstep(0.3, 0.7, kd) - 0.5) * kf * side;
                    // machined lines along both long edges
                    float aa = max(fwidth(across), 0.004) * 1.5;
                    float edgeLine = (smoothstep(0.80 - aa, 0.80 + aa, abs(across)) - smoothstep(0.85 - aa, 0.85 + aa, abs(across))) * side;
                    c += vec3(0.07) * edgeLine;
                    // light scratches
                    float sc = 0.0;
                    for (int i = 0; i < 6; i++) {
                        float fi = float(i);
                        float s0 = 0.05 + 0.85 * fract(sin(fi * 12.9 + 7.7) * 15731.7);
                        float sl = 0.04 + 0.1 * fract(sin(fi * 37.1) * 9431.3);
                        float at = fract(sin(fi * 91.7 + 3.1) * 43758.5) * 1.4 - 0.7;
                        float tilt = (fract(sin(fi * 5.3) * 2741.9) - 0.5) * 6.0;
                        float off = abs(across - at - tilt * (run - s0));
                        float w = max(fwidth(off), 0.01) * 1.2;
                        sc = max(sc, (1.0 - smoothstep(0.0, w, off)) * step(s0, run) * step(run, s0 + sl));
                    }
                    c += vec3(0.05) * sc * side;
                    // the panel a touch darker than the rubber round it, satin, not shiny
                    base.rgb = c * mix(1.0, 0.72, panel);
                    metal = 0.0;
                    rough = mix(0.82, 0.66, panel);
                    // the panel's two screws: domed silver heads with a hex socket, a dark seat round each
                    for (int s = 0; s < 2; s++) {
                        vec2 q = vec2((run - (s == 0 ? 0.46 : 0.72)) * len, across * halfW);
                        float d = length(q);
                        float r = 0.2 * halfW;
                        float sa = max(fwidth(d), 1e-5) * 1.2;
                        float head = (1.0 - smoothstep(r - sa, r + sa, d)) * step(0.6, nmA[T]);
                        float seat = (smoothstep(r - sa, r + sa, d) - smoothstep(r * 1.25 - sa, r * 1.25 + sa, d)) * step(0.6, nmA[T]);
                        base.rgb *= 1.0 - 0.6 * seat;
                        if (head > 0.0) {
                            // hex socket
                            vec2 hq = abs(q) / (r * 0.42);
                            float hex = max(hq.x * 0.866 + hq.y * 0.5, hq.y);
                            float sock = 1.0 - smoothstep(0.9, 1.05, hex);
                            vec3 silver = vec3(0.78, 0.8, 0.83) * (0.75 + 0.35 * (1.0 - d / r));
                            base.rgb = mix(base.rgb, mix(silver, vec3(0.06), sock), head);
                            metal = mix(metal, 1.0 - 0.8 * sock, head);
                            rough = mix(rough, 0.28, head);
                            // domed
                            vec2 dq = q / max(d, 1e-6) * (d / r);
                            bumpGrad[RL] += -dq.x * 0.6 * head * (b1 < 0.5 ? -1.0 : 1.0) * sign(gTo - gFrom);
                            bumpGrad[W] += -dq.y * 0.6 * head;
                        }
                    }
                } else if (gripStyle == 3) {
                    // M9: clean smooth black handle with rounded ring grooves
                    float rr = clamp((run - 0.08) / 0.84, 0.0, 1.0);
                    float rings = 6.0;
                    float f = fract(rr * rings);
                    float inside = step(0.02, rr) * step(rr, 0.98);
                    float gw = 0.09;
                    float gd = min(f, 1.0 - f);
                    float groove = (1.0 - smoothstep(0.0, gw, gd)) * inside;
                    float amp = 0.004 * len;
                    float sgn = f < 0.5 ? 1.0 : -1.0;
                    float dg = gd < gw ? -amp * sgn * PI / gw * sin(gd / gw * PI) * 0.5 : 0.0;
                    bumpGrad[RL] += dg * inside * rings / 0.84 * dRun;
                    base.rgb = vec3(max(grey, 0.05) + 0.03) * (1.0 - 0.45 * groove);
                    metal = 0.0;
                    rough = 0.78;
                } else if (gripStyle == 5) {
                    // Skeleton: no grip, the bare steel frame: polished metal like the blade, a faint brushed grain along it
                    float brush = 0.97 + 0.06 * hash3(vec3(floor(run * 400.0), floor(across * 6.0), 2.0));
                    base.rgb = vec3(0.78, 0.8, 0.83) * brush;
                    metal = 1.0;
                    rough = 0.22;
                } else if (gripStyle == 4) {
                    // Huntsman: dark rubber grip, real relief: raised grip ribs over the finger area, a fine textured
                    // panel by the pommel, machined lines along both edges and a few light scratches
                    float er = 0.004, ea = 0.02;
                    float dHr = (huntHeight(run + er, across) - huntHeight(run - er, across)) / (2.0 * er);
                    float dHa = (huntHeight(run, across + ea) - huntHeight(run, across - ea)) / (2.0 * ea);
                    float amp = halfW * side;
                    bumpGrad[RL] += dHr * amp * dRun;
                    bumpGrad[W] += dHa * amp / halfW;
                    vec3 c = vec3(max(grey, 0.05) + 0.03);
                    float rz = huntRibZone(run);
                    c *= mix(1.0, 0.72 + 0.4 * huntRibs(run, across), step(0.001, rz));
                    // the textured panel by the pommel: a fine crosshatch, fading out where it would be smaller than a pixel
                    vec2 kp = vec2(run * 120.0, across * 9.0);
                    float kf = clamp(1.6 - max(fwidth(kp.x), fwidth(kp.y)) * 3.0, 0.0, 1.0) * huntPanel(run);
                    float kd = abs(fract(kp.x + kp.y) - 0.5) + abs(fract(kp.x - kp.y) - 0.5);
                    c *= 1.0 + 0.18 * (smoothstep(0.3, 0.7, kd) - 0.5) * kf * side;
                    float aa = max(fwidth(across), 0.004) * 1.5;
                    float edgeLine = (smoothstep(0.80 - aa, 0.80 + aa, abs(across)) - smoothstep(0.85 - aa, 0.85 + aa, abs(across))) * side;
                    c += vec3(0.07) * edgeLine;
                    float sc = 0.0;
                    for (int i = 0; i < 5; i++) {
                        float fi = float(i);
                        float s0 = 0.05 + 0.85 * fract(sin(fi * 17.3 + 2.1) * 15731.7);
                        float sl = 0.04 + 0.1 * fract(sin(fi * 41.9) * 9431.3);
                        float at = fract(sin(fi * 73.1 + 5.3) * 43758.5) * 1.4 - 0.7;
                        float tilt = (fract(sin(fi * 7.7) * 2741.9) - 0.5) * 6.0;
                        float off = abs(across - at - tilt * (run - s0));
                        float w = max(fwidth(off), 0.01) * 1.2;
                        sc = max(sc, (1.0 - smoothstep(0.0, w, off)) * step(s0, run) * step(run, s0 + sl));
                    }
                    c += vec3(0.05) * sc * side;
                    base.rgb = c;
                    metal = 0.0;
                    rough = 0.8;
                }
            } else if (code >= 12) {
                // a one-piece knife's handle: grip bands from the guard to the pommel, and a ring in the design colour
                int RL = code - 12;
                float run = (modelPos[RL] - ModelOffset.y) / max(ModelOffset.z - ModelOffset.y, 1e-4);
                if (b1 < 0.5) run = 1.0 - run;
                float ribs = smoothstep(0.20, 0.24, run) * (1.0 - smoothstep(0.78, 0.82, run));
                float f = fract((run - 0.22) / 0.58 * 7.0);
                float g = min(f, 1.0 - f);
                float ga = max(fwidth(g), 0.01) * 1.5;
                float groove = (1.0 - smoothstep(0.06 - ga, 0.06 + ga, g)) * ribs;
                float swell = (0.5 - g) * 2.0;
                base.rgb *= mix(1.0, 0.85 + 0.25 * swell, ribs);
                base.rgb *= 1.0 - 0.55 * groove;
                rough = mix(rough, 0.8, ribs);
                float ra = max(fwidth(run), 0.002) * 1.5;
                float ring = (smoothstep(0.86 - ra, 0.86 + ra, run) - smoothstep(0.92 - ra, 0.92 + ra, run));
                float lip = (smoothstep(0.84 - ra, 0.84 + ra, run) - smoothstep(0.86 - ra, 0.86 + ra, run))
                    + (smoothstep(0.92 - ra, 0.92 + ra, run) - smoothstep(0.94 - ra, 0.94 + ra, run));
                base.rgb = mix(base.rgb, vec3(0.5, 0.52, 0.55), lip);
                metal = mix(metal, 1.0, lip);
                inlay = ring;
                base.rgb = mix(base.rgb, TextureMat[2].rgb, ring);
                metal = mix(metal, 0.2, ring);
                rough = mix(rough, 0.3, ring);
            } else {
            int L = code % 4, W = code / 4, T = 3 - L - W;
            float halfW = ColorModulator.b;
            float p = modelPos[L];
            // the face's middle follows the handle's curve
            float centre = ModelOffset.y + ModelOffset.z * p + ColorModulator.g * p * p;
            float across = abs(modelPos[W] - centre) / halfW;
            float r = 0.36;
            float a0 = TextureMat[0].x, a1 = TextureMat[0].z;
            float outer = b1 > 3.0 ? -1.0 : 1.0;
            float screwL = TextureMat[1].y, screwW = b1 > 3.0 ? b1 - 4.0 : b1;
            float hLen = max(a1 - a0, 1e-4) * 1.6;
            float hFrom = a0 - 0.45 * hLen;
            // the thin latch wire at the tail sticks out past the handle's outline: trimmed off there
            if (across > 1.1 && p < a0) discard;
            float alongA = max(max(a0 + r * halfW - p, p - (a1 - r * halfW)), 0.0) / halfW;
            float d = length(vec2(alongA, across));
            float side = smoothstep(0.5, 0.8, abs(normalize(modelNormal)[T]));
            float aa = max(fwidth(d), 0.004) * 1.5;
            float band = (1.0 - smoothstep(r - aa, r + aa, d)) * side;
            float rim = (smoothstep(r - aa, r + aa, d) - smoothstep(r + 0.08 - aa, r + 0.08 + aa, d)) * side;

            // machined edge: a thin lighter line just inside each long edge of the face
            float ea = max(fwidth(across), 0.004) * 1.5;
            float edge = (smoothstep(0.80 - ea, 0.80 + ea, across) - smoothstep(0.86 - ea, 0.86 + ea, across)) * side;
            base.rgb += vec3(0.10) * edge;

            // fine scratches along the handle: faint, a few pixels wide, never sharper than the screen can show
            float sc = 0.0;
            for (int i = 0; i < 7; i++) {
                float fi = float(i);
                float at = fract(sin(fi * 91.7 + 3.1) * 43758.5) * 1.6 - 0.8;
                float s0 = hFrom + hLen * fract(sin(fi * 12.9 + 7.7) * 15731.7);
                float sl = hLen * (0.08 + 0.18 * fract(sin(fi * 37.1) * 9431.3));
                float tilt = (fract(sin(fi * 5.3) * 2741.9) - 0.5) * 0.6;
                float off = abs(across * sign(modelPos[W] - centre) - at - tilt * (p - s0) / halfW);
                float w = max(fwidth(off), 0.01) * 1.2;
                float on = step(s0, p) * step(p, s0 + sl);
                sc = max(sc, (1.0 - smoothstep(0.0, w, off)) * on);
            }
            base.rgb += vec3(0.045) * sc * side * (1.0 - band);

            // the pivot: a small square hole sunk into the middle of the round boss, a lit bevel on one side and a
            // shadowed one on the other, so it reads as 3D
            vec2 q = vec2(p - screwL, modelPos[W] - screwW) / halfW;
            vec2 qr = vec2(q.x + q.y, q.y - q.x) * 0.7071;
            float box = max(abs(qr.x), abs(qr.y));
            float sa = max(fwidth(box), 0.002) * 1.2;
            // the pin goes through: its hole shows on the outside of each wall of the handle's channel (the face looking
            // away from the channel's middle), never on the inside walls
            float outerFace = step(0.0, normalize(modelNormal)[T] * (modelPos[T] - TextureMat[1].x));
            float hole = (1.0 - smoothstep(0.2 - sa, 0.2 + sa, box)) * side * outerFace;
            float bevel = (1.0 - smoothstep(0.31 - sa, 0.31 + sa, box)) * side * outerFace - hole;
            vec2 lightDir2 = normalize(vec2(-0.6, 0.8));
            float facing = dot(normalize(qr + 1e-4), vec2(lightDir2.x + lightDir2.y, lightDir2.y - lightDir2.x) * 0.7071);
            // the bevel is bare steel where the coating is cut away: grey, brighter on the lit side, darker on the other
            vec3 steelRim = vec3(0.30, 0.31, 0.33) * (0.6 + 0.9 * max(facing, 0.0)) + vec3(0.18) * pow(max(facing, 0.0), 4.0);
            steelRim *= 1.0 - 0.5 * max(-facing, 0.0);
            base.rgb = mix(base.rgb, steelRim, bevel);
            metal = mix(metal, 0.9, bevel);
            rough = mix(rough, 0.35, bevel);
            base.rgb = mix(base.rgb, vec3(0.02, 0.02, 0.025), hole);
            rough = mix(rough, 0.9, hole);
            metal = mix(metal, 0.0, hole);
            screwHole = hole; screwBevel = bevel; screwFacing = facing; stripRim = rim;
            inlay = band;
            // the strip stands up out of the handle with a rounded shoulder; the hole sinks in
            // its slope worked out exactly at this point (not from neighbouring pixels), so the shoulder is smooth
            float e = halfW * 0.015, hgt = 0.14 * halfW * side;
            float wv = modelPos[W];
            float gL = (stripRaise(p + e, wv, a0, a1, halfW) - stripRaise(p - e, wv, a0, a1, halfW)) / (2.0 * e);
            float gW = (stripRaise(p, wv + e, a0, a1, halfW) - stripRaise(p, wv - e, a0, a1, halfW)) / (2.0 * e);
            bumpGrad[L] = gL * hgt;
            bumpGrad[W] = gW * hgt;
            // a soft shade on the handle right round the raised strip, as if it stood up off it
            float sd = smoothstep(r, r + 0.04, d) * (1.0 - smoothstep(r + 0.04, r + 0.22, d)) * side;
            base.rgb *= 1.0 - 0.35 * sd;
            base.rgb *= 1.0 - 0.6 * rim;
            base.rgb = mix(base.rgb, TextureMat[2].rgb, band);
            metal = mix(metal, 0.0, band);
            rough = mix(rough, 0.3, band);
            }
        }
    }
    // mode 3: Chrome, the whole knife a polished mirror (blade, handle and all)
    bool chrome = mode > 2.5;
    if (chrome) {
        base.rgb = blade ? vec3(0.95, 0.96, 0.98) : vec3(0.88, 0.90, 0.93);
        metal = 1.0;
        rough = blade ? 0.05 : 0.09;
        inlay = 0.0;
        // the screws stay: a polished bevel lit on one side, the sunk hole dark, and a thin groove round each strip
        vec3 bevelC = vec3(0.62, 0.64, 0.68) * (0.55 + 0.9 * max(screwFacing, 0.0)) * (1.0 - 0.5 * max(-screwFacing, 0.0));
        base.rgb = mix(base.rgb, bevelC, screwBevel);
        rough = mix(rough, 0.18, screwBevel);
        base.rgb *= 1.0 - 0.75 * stripRim;
        rough = mix(rough, 0.5, stripRim);
        base.rgb = mix(base.rgb, vec3(0.02, 0.02, 0.025), screwHole);
        metal = mix(metal, 0.0, screwHole);
        rough = mix(rough, 0.9, screwHole);
    }
    if (mode > 0.5 && mode < 1.5 && blade) {
        // the picked finish, laid along the blade: the pure design, none of the model's own blade art
        float len = TextureMat[1].x;
        vec2 puv = vec2(0.06 + 0.88 * clamp(abs(modelPos.x - TextureMat[0].w) / len, 0.0, 1.0),
                        (0.06 + 0.88 * clamp(0.5 + modelPos.y / len, 0.0, 1.0)) * V_SCALE);
        base.rgb = texture(Sampler4, puv).rgb;
        designOnly = 1.0;
        metal = 0.55;
        rough = 0.45;
    }

    vec3 n = normalize(viewNormal);
    if (!gl_FrontFacing) n = -n;
    if (TextureMat[3].x > 0.5) n = normalMapped(n);
    if (dot(bumpGrad, bumpGrad) > 0.0) {
        // the raised strip: tilt the model's normal by the slope of the strip, then into view
        vec3 nm = normalize(modelNormal);
        nm = normalize(nm - (bumpGrad - dot(bumpGrad, nm) * nm));
        n = normalize(mat3(ModelViewMat) * nm);
        if (!gl_FrontFacing) n = -n;
    }
    vec3 v = normalize(-viewPos);
    vec3 l = normalize(vec3(0.35, 0.85, 0.40));
    vec3 h = normalize(l + v);
    float ndv = max(dot(n, v), 1e-3);
    float ndl = max(dot(n, l), 0.0);
    float ndh = max(dot(n, h), 0.0);

    // real steel reflects ~55-65% straight on: a near-white metal colour must not turn into a perfect mirror
    vec3 f0 = mix(vec3(0.04), base.rgb * (chrome ? 0.97 : 0.66), metal);
    // brass reflects in its own colour, strongly
    f0 = mix(f0, base.rgb, brassScrew);
    vec3 fres = f0 + (max(vec3(1.0 - rough), f0) - f0) * pow(1.0 - ndv, 5.0);
    float a = rough * rough, a2 = a * a;
    float dd = ndh * ndh * (a2 - 1.0) + 1.0;
    float D = a2 / (PI * dd * dd);
    float k = (rough + 1.0) * (rough + 1.0) / 8.0;
    float G = ndl / (ndl * (1.0 - k) + k) * ndv / (ndv * (1.0 - k) + k);
    vec3 spec = D * G * fres / max(4.0 * ndv * max(ndl, 1e-3), 1e-4) * ndl * 1.6;

    vec3 env = studio(reflect(-v, n), rough);
    if (chrome) env = mix(env, chromeEnv(reflect(-v, n)), 0.92);
    vec3 diffuse = base.rgb * (1.0 - metal) * (0.38 + 0.72 * ndl);
    vec3 col = (diffuse + env * fres) * ao + spec * ao * (chrome ? 2.6 : 1.0);
    if (chrome) {
        // a polished mirror: deeper darks, brighter brights
        col = mix(col, col * col * 1.35, 0.45);
        // a glint of light that sweeps down the whole knife every couple of seconds, brightest where the surface faces
        // the light, plus a sharp sparkle along the edges as they turn into it
        float t = TextureMat[1].w;
        // (the knife models are a few tenths of a block long: this spans one in a little under half the cycle)
        float along = modelPos.x * 12.0 + modelPos.y * 5.0;
        float sweepAt = fract(t * 0.38) * 7.0 - 3.5;
        float glint = exp(-pow((along - sweepAt) / 0.35, 2.0));
        float lit = ao * (1.0 - screwHole);
        col += vec3(1.0, 1.0, 1.02) * glint * (0.55 + 0.9 * pow(1.0 - ndv, 1.5)) * lit;
        col += vec3(1.2) * pow(ndh, 220.0) * lit;
    }

    // the world's light (day / night, torches) like any item in the hand
    vec3 world = texelFetch(Sampler2, ivec2(TextureMat[3].yz), 0).rgb;
    col *= world;

    // a design blade shows its design, not the room's reflections: mostly its own colour, softly lit
    if (designOnly > 0.0) col = mix(col, base.rgb * (0.72 + 0.28 * ndl) * world, 0.7);

    // the inlay glows: its own light, seen in the dark too
    if (inlay > 0.0) col += TextureMat[2].rgb * inlay * 0.15;

    // light running along the blade (inspect), and the glow of a wipe
    float gain = TextureMat[0].y;
    if (gain > 0.004 && (blade || (TextureMat[0].z <= 0.0 && metal > 0.5))) {
        float s = sweep(modelPos.x);
        col += vec3(1.0) * gain * 0.8 * s * (0.35 + 0.65 * metal);
        if (TextureMat[0].z > 0.0) col += TextureMat[2].rgb * gain * 0.85 * s;
    }
    // motion halo: a soft rim of light round the blade while it moves
    float halo = TextureMat[1].y;
    if (halo > 0.01 && blade) col += TextureMat[2].rgb * halo * 0.9 * pow(1.0 - ndv, 2.2);
    // enchantment glint
    if (mod(TextureMat[1].z, 10.0) > 0.5) {
        float t = TextureMat[1].w;
        vec3 g = texture(Sampler5, modelPos.xy * 0.035 + vec2(t * 0.06, -t * 0.045)).rgb;
        g += texture(Sampler5, modelPos.yx * 0.03 + vec2(-t * 0.05, t * 0.07)).rgb;
        col += g * 0.42;
    }
    // a soft shoulder instead of a hard clip: highlights keep their shape instead of burning out to flat white
    vec3 over = max(col - 0.78, 0.0);
    col = min(col, vec3(0.78)) + 0.22 * (1.0 - exp(-over / 0.22));
    fragColor = vec4(col, 1.0);
}