#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:fog.glsl>

// Rain and snow on the world (a pass over the finished world, its depth still there).
// Rain: what is open to the sky soaks darker (soil more than polished stone), puddles gather in the low spots and open
// water takes the rain too; both show soft, glossy reflections of the world, broken by the rings of landing drops. Leaves
// bead with droplets instead. Snow: lies on what is open to the sky, building up slowly, melting where you walk.
// Nothing under roofs, overhangs or trees (the shelter map), nothing on lava.
//   ModelViewMat   = inverse(projection * camera rotation)   screen -> camera-relative world
//   TextureMat     = projection * camera rotation            camera-relative world -> screen
//   ModelOffset    = camera position (x/z wrapped to keep precision)

uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform sampler2D MeltSampler;   // snow: how melted each spot is (r), world x/z, 2 cells a block
uniform sampler2D MapSampler;
uniform sampler2D AnimSampler;   // per column: how far the snow has formed on a new surface (r), the eased warmth (g)    // the shelter map: the top surface of each column (r, g) and what it is made of (b)

layout(std140) uniform RainData {
    vec4 RainA;   // seconds, reflection strength, puddle amount, rings (how hard it rains now)
    vec4 RainB;   // wetness 0..1, snow lying 0..1, shelter map origin x, z (wrapped like ModelOffset)
    vec4 RainC;   // melt map origin x, z, shelter map size, reflection march steps
    vec4 RainD;   // daylight 0..1, debug, your feet x, z
    vec4 RainE;   // the melt radius (blocks), how long it has rained (0..1 over a minute), Real Fire (+1) and Realistic Water (+2), leaf sway (wind, 0 off)
    vec4 RainF;   // camera under water (1), the biome's water colour (rgb)
    vec4 Drops[384]; // drops that just landed near you: world x, z (wrapped), age in seconds, ring size (0: none)
};

in vec2 texCoord;

out vec4 fragColor;

#moj_import <client:depth_surface.glsl>

const int M_ROUGH = 1, M_MEDIUM = 2, M_SMOOTH = 3, M_LEAVES = 4, M_WATER = 5, M_LAVA = 6, M_SNOW = 7;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
}

float fbm(vec2 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p = p * 2.03 + vec2(11.7, 5.3);
        a *= 0.5;
    }
    return v;
}

vec3 toScreen(vec3 rel) {
    vec4 c = TextureMat * vec4(rel, 1.0);
    return vec3(c.xy / c.w * 0.5 + 0.5, c.z / c.w * 0.5 + 0.5);
}

// how much of this point the world's fog hides (as the world was drawn with it)
float fogHides(vec3 rel) {
    return clamp(total_fog_value(fog_spherical_distance(rel), fog_cylindrical_distance(rel), FogEnvironmentalStart, FogEnvironmentalEnd,
        FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a, 0.0, 1.0);
}

// ---------------------------------------------------------------- the shelter map

struct Column {
    bool known;
    float surf;   // world y of the top surface rain lands on
    int mat;
    float plant;  // how tall the plants standing on it are (0: none)
};

Column column(ivec2 c) {
    Column col;
    col.known = false;
    col.surf = -9999.0;
    col.mat = M_MEDIUM;
    col.plant = 0.0;
    int size = int(RainC.z);
    if (c.x < 0 || c.y < 0 || c.x >= size || c.y >= size) return col;
    vec4 e = texelFetch(MapSampler, c, 0);
    float v = floor(e.r * 255.0 + 0.5) * 256.0 + floor(e.g * 255.0 + 0.5);
    if (v < 0.5) return col;
    col.known = true;
    col.surf = v / 16.0 - 1024.0;
    int bm = int(floor(e.b * 255.0 + 0.5));
    col.mat = bm & 15;
    col.plant = floor(e.a * 255.0 + 0.5) / 60.0;
    return col;
}

// How warm it is here (lava, fire, a lit campfire nearby): 0..1, smooth between columns.
float heatAt(vec2 xz) {
    vec2 m = xz - RainB.zw - 0.5;
    ivec2 c = ivec2(floor(m));
    vec2 f = fract(m);
    int size = int(RainC.z);
    float h[4];
    for (int k = 0; k < 4; k++) {
        ivec2 p = c + ivec2(k & 1, k >> 1);
        h[k] = (p.x < 0 || p.y < 0 || p.x >= size || p.y >= size) ? 0.0
            : texelFetch(AnimSampler, p, 0).g;
    }
    return mix(mix(h[0], h[1], f.x), mix(h[2], h[3], f.x), f.y);
}

// How deep the water is here (blocks), smooth between columns.
float waterDepthAt(vec2 xz) {
    vec2 m = xz - RainB.zw - 0.5;
    ivec2 c = ivec2(floor(m));
    vec2 f = fract(m);
    int size = int(RainC.z);
    float h[4];
    for (int k = 0; k < 4; k++) {
        ivec2 p = c + ivec2(k & 1, k >> 1);
        h[k] = (p.x < 0 || p.y < 0 || p.x >= size || p.y >= size) ? 1.0 : texelFetch(AnimSampler, p, 0).b * 255.0 / 16.0;
    }
    return mix(mix(h[0], h[1], f.x), mix(h[2], h[3], f.x), f.y);
}

// How far the snow (frost, wet) has formed here: 1 settled, rising from 0 where a block was just placed or broken.
float formAt(vec2 xz) {
    vec2 m = xz - RainB.zw - 0.5;
    ivec2 c = ivec2(floor(m));
    vec2 f = fract(m);
    int size = int(RainC.z);
    float h[4];
    for (int k = 0; k < 4; k++) {
        ivec2 p = c + ivec2(k & 1, k >> 1);
        h[k] = (p.x < 0 || p.y < 0 || p.x >= size || p.y >= size) ? 1.0 : texelFetch(AnimSampler, p, 0).r;
    }
    // eased, so it settles in softly
    float v = mix(mix(h[0], h[1], f.x), mix(h[2], h[3], f.x), f.y);
    return v * v * (3.0 - 2.0 * v);
}

// the rain falling down this column reaches height y (it is level with or above the top block)
float reaches(float y, Column c) {
    return c.known ? step(floor(c.surf - 0.01) - 0.03, y) : 1.0;
}

// How open to the sky an upward-facing point is: 0 under a roof or a tree, 1 in the open. A smooth field over the nine
// columns round the point (the distance to the nearest open and the nearest sheltered column, with a ragged wobble), so
// the edge of the wet or the snow is soft and rounded, never the steps of the blocks: in the open it thins towards the
// shelter, and it creeps in under the edge of a roof or a tree a little, fading out. Outside the map, everything facing up.
// shelterKind: 0 open, 1 under a roof (or anything solid above), 2 under a tree
int shelterKind = 0;
// how close the nearest open (sky-lit) column is: 1 right at it, 0 from about 1.7 blocks away
float openNear = 0.0;

float exposure(vec3 wp, out int mat) {
    shelterKind = 0;
    openNear = 1.0;
    vec2 m = wp.xz - RainB.zw;
    ivec2 c = ivec2(floor(m));
    Column own = column(c);
    mat = own.mat;
    if (!own.known) return 1.0;
    // standing on top of the column's top block (a mob, a plant): not the ground
    if (wp.y > own.surf + 0.08) return 0.0;
    bool ownOpen = wp.y >= floor(own.surf - 0.01) - 0.03;
    if (!ownOpen) {
        shelterKind = own.mat == M_LEAVES ? 2 : 1;
        mat = M_MEDIUM;
    }
    // a gentle, large wobble only (fine noise along the edge made it look blotchy)
    float wob = (noise(wp.xz * 1.3) - 0.5) * 0.4;
    float o = 0.0, s = 0.0;
    // the 25 columns round the point: the fade reaches 1.7 blocks, and every column that close must be counted, or the
    // field jumps where the next column comes into range (a straight cut along the block line)
    for (int dy = -2; dy <= 2; dy++) {
        for (int dx = -2; dx <= 2; dx++) {
            bool self = dx == 0 && dy == 0;
            ivec2 cc = c + ivec2(dx, dy);
            vec2 q = abs(m - (vec2(cc) + 0.5)) - 0.5;
            float d0 = length(max(q, 0.0));
            if (d0 > 1.75) continue;
            Column k = self ? own : column(cc);
            if (!k.known) continue;
            bool open = self ? ownOpen : wp.y >= floor(k.surf - 0.01) - 0.03;
            // a step up or a low wall beside you keeps nothing off: neither open nor shelter
            if (!open && !self && k.surf < wp.y + 1.5) continue;
            float d = d0 + (open ? wob : -wob);
            float w = 1.0 - smoothstep(0.0, 1.5, d);
            if (open) o = max(o, w); else s = max(s, w);
        }
    }
    openNear = o;
    return o / max(o + s, 1.0e-3);
}
// ---------------------------------------------------------------- rain

// The rings of raindrops, like real rain on water: each drop sends out a little train of concentric rings (three or four
// crests close together) that spreads, widens and fades; trains from neighbouring drops cross and add. In each cell a
// drop lands every so often (fewer in light rain). Returns the slope the rings give the surface.
vec2 ripples(vec2 p, float t, float rain) {
    vec2 slope = vec2(0.0);
    for (int layer = 0; layer < 2; layer++) {
        float scale = layer == 0 ? 0.95 : 1.35;
        vec2 q = p * scale + float(layer) * 17.0;
        vec2 cell = floor(q);
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                vec2 c = cell + vec2(float(x), float(y));
                vec2 cm = mod(c, 1024.0);
                float h = hash(cm);
                float phase = t * (0.45 + h * 0.35) + h * 13.0;
                float age = fract(phase);
                float cycle = floor(phase);
                if (hash(cm + mod(cycle, 97.0) * 0.731 + 4.1) > rain * 0.5) continue;
                vec2 at = c + vec2(hash(cm + 3.7 + mod(cycle, 61.0) * 0.31), hash(cm + 9.1 + mod(cycle, 53.0) * 0.53)) * 0.6 + 0.2;
                vec2 d = q - at;
                float r = length(d);
                // the front spreads fast at first, then slows (eased); the train behind it lengthens as it goes
                float grow = 1.0 - (1.0 - age) * (1.0 - age);
                float R = grow * (0.62 + 0.25 * hash(cm + 5.5));
                float behind = R - r;
                float width = 0.05 + 0.12 * grow;
                float wl = 0.055 + 0.02 * grow;
                float env = exp(-pow(max(behind, 0.0) / width, 2.0)) * smoothstep(-0.02, 0.0, behind);
                float wave = cos(behind / wl * 6.2832) * env;
                float amp = pow(1.0 - age, 1.6) * smoothstep(0.0, 0.03, age) * (0.6 + 0.4 * hash(cm + 8.8));
                if (r > 1.0e-4) slope += d / r * wave * amp;
            }
        }
    }
    slope *= 0.11;
    float len = length(slope);
    return len > 0.45 ? slope * (0.45 / len) : slope;
}
// The ripples of the drops that really landed near you, each where and when it fell: a train of fine concentric rings
// spreading from the spot, slowing as it widens and fading out, crossing the others cleanly. They bend the surface, so the
// reflection ripples with them, like rain on a still lake.
vec2 dropRipples(vec2 p, bool onWater) {
    vec2 slope = vec2(0.0);
    for (int i = 0; i < 384; i++) {
        vec4 d = Drops[i];
        if (d.w <= 0.0) continue;
        // water drops are sent as 1 + radius: a drop in the water ripples only the water, one on stone only the stone
        bool isWater = d.w > 1.0;
        if (onWater != isWater) continue;
        float size = isWater ? d.w - 1.0 : d.w;
        vec2 dd = p - d.xy;
        float r = length(dd);
        if (r > size * 1.25 + 0.03) continue;
        float life = isWater ? 0.9 : 0.6;        float k = d.z / life;
        if (k >= 1.0) continue;
        // each drop its own: a seed from where it fell gives its spacing, ring count, strength and shape
        float h1 = fract(sin(dot(d.xy, vec2(12.9898, 78.233))) * 43758.5453);
        float h2 = fract(h1 * 7.13 + 0.31), h3 = fract(h1 * 13.7 + 0.67), h4 = fract(h1 * 29.3 + 0.11), h5 = fract(h1 * 51.9 + 0.43);
        float grow = 1.0 - (1.0 - k) * (1.0 - k);
        // not a perfect circle: a gentle wobble round the ring (more as it spreads), and a slight stretch one way
        float th = atan(dd.y, dd.x);
        float wobble = 1.0 + (0.035 + 0.075 * grow) * (0.4 + 0.8 * h5)
            * (sin(3.0 * th + h1 * 40.0) * 0.55 + sin(5.0 * th + h2 * 40.0) * 0.3 + sin(2.0 * th + h3 * 40.0) * 0.35);
        wobble *= 1.0 + 0.08 * h4 * cos(2.0 * (th - h2 * 6.2832));
        float R = (0.006 + grow * size * (0.85 + 0.3 * h3)) * wobble;
        float behind = R - r;
        // small, fine rings: a short train of tight crests
        float width = (0.012 + 0.045 * grow * (size / 0.2)) * (0.7 + 0.6 * h2);
        float wl = (0.026 + 0.014 * grow) * (0.85 + 0.3 * h4);
        float env = exp(-pow(max(behind, 0.0) / width, 2.0)) * smoothstep(-0.012, 0.0, behind);
        float wave = cos(behind / wl * 6.2832 + h5 * 1.5) * env;
        float amp = pow(1.0 - k, 1.5) * smoothstep(0.0, 0.035, k) * (0.55 + 0.7 * h1);
        if (r > 1.0e-4) slope += dd / r * wave * amp;
    }
    slope *= 0.42;
    float len = length(slope);
    return len > 0.75 ? slope * (0.75 / len) : slope;
}
// the sky's colour, for reflections that leave the screen (the top of the screen, averaged)
vec3 skyColour() {
    return (texture(SceneSampler, vec2(0.2, 0.97)).rgb + texture(SceneSampler, vec2(0.5, 0.97)).rgb
        + texture(SceneSampler, vec2(0.8, 0.97)).rgb) / 3.0;
}

// The reflection along r from rel, traced across the screen. Glossy like a real wet surface: soft, and smeared up and down
// the screen the longer the reflected ray and the rougher the surface (wet road look), never sharp enough to show the
// steps of the trace. found says how far the result can be believed.
vec3 reflection(vec3 rel, vec3 N, vec3 r, float rough, ivec2 px, out float found) {
    found = 0.0;
    float dist = length(rel);
    int steps = int(RainC.w);
    // a different start in each pixel of a fixed pattern: no bands where neighbouring rays step past an edge together
    float jitter = fract(52.9829189 * fract(dot(vec2(px), vec2(0.06711056, 0.00583715))));
    float stepLen = 0.1 + dist * 0.008;
    vec3 p = rel + N * 0.03 + r * stepLen * jitter;
    vec3 last = p;
    vec2 size = vec2(textureSize(DepthSampler, 0));
    vec2 pxs = 1.0 / size;
    for (int i = 0; i < 64; i++) {
        if (i >= steps) break;
        last = p;
        p += r * stepLen;
        stepLen *= 1.1;
        vec3 s = toScreen(p);
        if (s.x < 0.0 || s.x > 1.0 || s.y < 0.0 || s.y > 1.0 || s.z > 1.0) break;
        float sceneDepth = texture(DepthSampler, s.xy).r;
        if (s.z > sceneDepth) {
            vec3 a = last, b = p;
            for (int k = 0; k < 6; k++) {
                vec3 m = (a + b) * 0.5;
                vec3 sm = toScreen(m);
                if (sm.z > texture(DepthSampler, sm.xy).r) b = m; else a = m;
            }
            vec3 hit = toScreen(b);
            float behind = length(dsPos(hit.xy, texture(DepthSampler, hit.xy).r));
            float miss = abs(behind - length(b)) / (0.3 + length(b) * 0.02);
            // passed behind something (no real touch): nothing here
            if (miss > 1.5) break;
            float travel = length(b - rel);
            // the blur: wider with roughness and the length of the ray, stretched along the screen's vertical
            float blur = rough < 0.05 ? clamp(travel * 0.12, 0.6, 3.5) : clamp(rough * 10.0 + travel * 0.5, 1.0, 14.0);
            vec2 ax = vec2(blur * 0.45, blur * 1.15) * pxs;
            vec3 sum = texture(SceneSampler, hit.xy).rgb * 2.0;
            float wsum = 2.0;
            for (int j = 0; j < 12; j++) {
                float fj = float(j) + 0.5;
                float ang = fj * 2.39996 + jitter * 6.2832;
                float rad = sqrt(fj / 12.0);
                vec2 o = vec2(cos(ang), sin(ang)) * rad * ax;
                float wj = 1.0 - rad * 0.6;
                sum += texture(SceneSampler, clamp(hit.xy + o, vec2(0.001), vec2(0.999))).rgb * wj;
                wsum += wj;
            }
            vec2 edge = min(hit.xy, 1.0 - hit.xy);
            found = smoothstep(0.0, 0.12, min(edge.x, edge.y)) * (1.0 - smoothstep(0.6, 1.5, miss)) * exp(-travel / 14.0);
            return sum / wsum;
        }
    }
    // nothing in the way: the real sky that way (clouds and all), if it is on screen
    vec3 far = toScreen(rel + r * 600.0);
    if (far.x > 0.0 && far.x < 1.0 && far.y > 0.0 && far.y < 1.0 && texture(DepthSampler, far.xy).r >= 0.99999) {
        // a wide soft blur of the sky there (clouds drifting past it never make the floor flash), blended gently with the
        // sky's average colour
        vec3 skyHit = texture(SceneSampler, far.xy).rgb * 2.0;
        float sw = 2.0;
        for (int j = 0; j < 10; j++) {
            float a = float(j) * 0.6283;
            float rr = (j < 5 ? 6.0 : 13.0) * (1.0 + rough * 2.0);
            skyHit += texture(SceneSampler, clamp(far.xy + vec2(cos(a), sin(a)) * pxs * rr, vec2(0.001), vec2(0.999))).rgb;
            sw += 1.0;
        }
        skyHit = mix(skyHit / sw, skyColour(), 0.35);
        vec2 edge = min(far.xy, 1.0 - far.xy);
        found = smoothstep(0.0, 0.18, min(edge.x, edge.y)) * 0.85;
        return skyHit;
    }
    return vec3(0.0);
}

// Leaves in the rain: a little darker, beaded with droplets that catch the sky (no mirror).
vec3 wetLeaves(vec3 scene, vec3 wp, float pixel, float wet) {
    vec3 c = scene * (1.0 - 0.14 * wet);
    float detail = 1.0 - smoothstep(0.02, 0.07, pixel);
    if (detail <= 0.0) return c;
    vec2 uv = wp.xz * 9.0;
    vec2 cell = mod(floor(uv), 1024.0);
    vec2 f = fract(uv);
    float h = hash(cell);
    if (h > 0.22 * wet) return c;
    vec2 at = vec2(hash(cell + 3.1), hash(cell + 7.7)) * 0.5 + 0.25;
    float rad = 0.16 + 0.14 * hash(cell + 1.3);
    float d = length(f - at) / rad;
    float bead = 1.0 - smoothstep(0.75, 1.0, d);
    float glint = 1.0 - smoothstep(0.0, 0.4, length(f - at + vec2(0.28, 0.28) * rad) / rad);
    vec3 sky = skyColour();
    c = mix(c, c * 0.8 + sky * 0.2, bead * 0.55 * detail);
    c += sky * glint * bead * 0.55 * detail * (0.4 + 0.6 * RainD.x);
    return c;
}

vec3 wetSurface(vec3 scene, Surface s, vec3 wp, int mat, float wet, ivec2 px) {
    float dist = length(s.pos);
    if (mat == M_LEAVES) return wetLeaves(scene, wp, s.pixel, wet);
    bool water = mat == M_WATER;
    // how each material takes the rain: soil soaks dark and stays dull, polished stone darkens a little and shines
    float gloss = mat == M_ROUGH ? 0.4 : mat == M_SMOOTH ? 1.0 : 0.68;
    // how strongly the damp (not puddled) surface mirrors: a thin film of water on stone, little on soil and grass
    float film = mat == M_ROUGH ? 0.3 : mat == M_SMOOTH ? 0.9 : 0.76;
    float soak = mat == M_ROUGH ? 0.42 : mat == M_SMOOTH ? 0.26 : 0.34;
    float t = RainA.x;
    float rain = RainA.w;
    // detail finer than a pixel is left out (far rings would turn into moire lines)
    float detail = 1.0 - smoothstep(0.015, 0.05, s.pixel);
    float puddle = 1.0;
    float dryness = 0.0;   // (no random dry spots: wet everywhere open to the rain)
    if (!water) {
        float lay = fbm(wp.xz * 0.16) * 0.75 + fbm(wp.xz * 0.6) * 0.25;
        // soil drinks the water: fewer, smaller puddles on grass and dirt
        float amount = RainA.z * smoothstep(0.3, 1.0, wet) * (mat == M_ROUGH ? 0.55 : 1.0);
        float th = 0.67 - amount * 0.32;
        float base = mat == M_ROUGH ? 0.12 : 0.5;
        // rain never soaks everything evenly: random drier spots, random puddles
        // only a few small dry spots, and the rain soaks them away over the first minute (they shrink and fade out)
        float spot = fbm(wp.xz * 0.11 + vec2(41.0, 17.0));
        float dryTh = mix(0.6, 0.98, RainE.y);
        dryness = 0.0;
        base *= 1.0 - 0.85 * dryness;
        puddle = mix(base, 1.0, amount > 0.001 ? smoothstep(th, th + 0.1, lay) : 0.0) * smoothstep(0.0, 0.5, wet);
    }
    // near you: the ripples of the drops that really fell; beyond the falling rain round you, the same kind of rings
    float hd = length(s.pos.xz);
    float farOnly = smoothstep(13.0, 16.0, hd);
    vec2 slope = vec2(0.0);
    if (rain > 0.0) {
        // only where drops really land (no made-up rings)
        // the drops near you: strong on every wet surface (a film of water), strongest in puddles and open water
        if (hd < 12.0) slope += dropRipples(wp.xz, water) * mix(0.75, 1.0, puddle);
        slope *= detail;
    }
    // the damp ground is not a flat mirror: a fine, gentle unevenness fixed to the world
    if (!water) slope += (vec2(noise(wp.xz * 6.0), noise(wp.xz * 6.0 + 5.0)) - 0.5) * 0.07 * (1.0 - puddle) * detail;
    vec3 N = normalize(vec3(-slope.x, 1.0, -slope.y));
    vec3 v = normalize(s.pos);
    vec3 r = reflect(v, N);
    bool realWater = water && RainE.z > 1.5;
    if (realWater) {
        // fine gentle waves on open water, drifting: they bend the reflection a little, never hiding the shore
        vec2 wq = wp.xz * 1.3 + vec2(t * 0.22, t * 0.15);
        float e = 0.1;
        float w0 = fbm(wq), wx = fbm(wq + vec2(e, 0.0)), wz = fbm(wq + vec2(0.0, e));
        vec2 wq2 = wp.xz * 3.1 - vec2(t * 0.3, -t * 0.2);
        float v0 = noise(wq2), vx = noise(wq2 + vec2(e, 0.0)), vz = noise(wq2 + vec2(0.0, e));
        // smooth broad swells only (the fine grain made it look noisy)
        slope += vec2(wx - w0, wz - w0) / e * 0.032 * detail;
        N = normalize(vec3(-slope.x, 1.0, -slope.y));
        r = reflect(v, N);
    }
    float rough = water ? (realWater ? 0.02 : 0.03) : mix(0.12 + 0.3 * (1.0 - gloss), 0.04, puddle);
    float found;
    vec3 refl = reflection(s.pos, N, r, rough, px, found);
    vec3 sky = skyColour() * 0.85;
    refl = mix(sky, refl, found);
    float ndv = clamp(dot(N, -v), 0.0, 1.0);
    float fresnel = 0.02 + 0.98 * pow(1.0 - ndv, 5.0);
    // how much it mirrors: open water and puddles most, damp ground a soft sheen per material
    float mirror = (water ? 0.85 : mix(film, 0.95, puddle)) * (0.3 + 0.7 * fresnel) * RainA.y;
    mirror = clamp(mirror * 1.85, 0.0, water ? 0.8 : 0.92) * smoothstep(90.0, 30.0, dist);
    vec3 c = scene;
    if (realWater) {
        // clear shallows: the blocks under it show, tinted blue-green, deepening at a low angle; the reflection of the
        // shore and sky takes over at a low angle (like real water), and the surface stays clean
        float look = 1.0 - ndv;
        // the game's water is see-through here (the clear water textures), so this is the real bottom, seen through the
        // moving surface. Light is absorbed on its way through the water like in real water: red first, then green, so
        // the shallows stay clear and the bottom goes darker and bluer-green with depth (and at a low angle, where the
        // light travels further through it); what scatters back gives deep water its own dark blue-green
        float depthW = max(waterDepthAt(wp.xz) - 0.1, 0.05);
        float path = depthW / max(ndv, 0.18);
        vec2 refrUv = clamp(texCoord + vec2(slope.x, -slope.y) * 0.018 * min(depthW, 2.5), vec2(0.001), vec2(0.999));
        vec3 bottom = texture(SceneSampler, refrUv).rgb;
        // the biome's own water colour: what it lets through least goes first (plain blue in most places, greener in a
        // swamp, turquoise in warm seas), the shallows staying clear
        vec3 wcol = clamp(RainF.yzw, vec3(0.05), vec3(1.0));
        vec3 absorb = exp(-path * (vec3(1.0) - wcol) * 0.42);
        vec3 scatter = wcol * vec3(0.16, 0.2, 0.22) * (0.3 + 0.7 * RainD.x);
        // light rippling across the bottom (caustics): a moving net of bright lines, fading with depth
        vec2 cq = wp.xz * 1.6 + vec2(t * 0.25, t * 0.18);
        float cn = abs(noise(cq) - 0.5) + abs(noise(cq * 1.9 + vec2(4.3, -t * 0.3)) - 0.5) * 0.7;
        float caustic = pow(max(0.0, 1.0 - cn * 2.2), 4.0) * exp(-depthW * 0.35) * detail;
        bottom *= 1.0 + caustic * 0.35 * (0.3 + 0.7 * RainD.x);
        c = bottom * absorb + scatter * (1.0 - dot(absorb, vec3(0.333)));        // glassy: a strong mirror once you look across it, clear looking down
        mirror = clamp(0.06 + 0.94 * pow(look, 1.7), 0.0, 0.96) * max(RainA.y, 0.9) * smoothstep(240.0, 140.0, dist);
    } else if (water) {
        // open water: deep and clear, its blocky texture softened away (a lake, not tiles)
        vec2 pxw = 1.0 / vec2(textureSize(SceneSampler, 0));
        vec3 soft = (texture(SceneSampler, texCoord + pxw * vec2(5.0, 0.0)).rgb + texture(SceneSampler, texCoord - pxw * vec2(5.0, 0.0)).rgb
            + texture(SceneSampler, texCoord + pxw * vec2(0.0, 5.0)).rgb + texture(SceneSampler, texCoord - pxw * vec2(0.0, 5.0)).rgb + scene) * 0.2;
        vec3 deep = vec3(0.05, 0.14, 0.22) * (0.35 + 0.65 * RainD.x) + soft * vec3(0.25, 0.4, 0.5);
        // deep and darker, like a lake
        c = mix(soft, deep, 0.6);
    }
    if (!water) {
        c *= 1.0 - soak * smoothstep(0.0, 0.45, wet) * mix(1.0, 0.8, puddle);
        // wet things look deeper in colour
        float lw = dot(c, vec3(0.299, 0.587, 0.114));
        c = max(mix(vec3(lw), c, 1.0 + 0.25 * smoothstep(0.0, 0.45, wet)), vec3(0.0));
        // a puddle hides the texture under it a little
        vec3 avg = vec3(dot(c, vec3(0.333)));
        c = mix(c, mix(c, avg, 0.25) * 0.9, puddle * 0.6);
    }
    c = mix(c, refl, mirror * (water ? 1.0 : smoothstep(0.05, 0.6, wet)));
    // the rings catch the light of the sky: brighter on the slopes facing you, darker on the far ones
    vec2 toEye = normalize(-v.xz + vec2(1.0e-4));
    float catchLight = dot(slope, toEye) * (water ? 1.0 : mix(0.6, 1.0, puddle)) * detail;
    c += skyColour() * catchLight * (water ? 1.8 : 1.4) * (0.4 + 0.6 * RainD.x);
    // a dry spot is simply the dry ground (no soak, no shine, no rings)
    c = mix(c, scene, dryness * 0.92);
    if (RainD.y > 0.5) return vec3(found, mirror, puddle);
    return c;
}

// ---------------------------------------------------------------- snow

// Snow: a smooth layer that hides the block under it completely. Its brightness comes from the daylight and, only a little,
// from the light around it (averaged wide, so no block pattern or tile lines come through); gentle drifts, a fine grain
// and tiny sparkles that only show close up.
vec3 snowColour(vec3 scene, vec3 wp, vec3 n, float trust, float cover, float t, float pixel) {
    // lit by the daylight only: nothing of the screen under it is read, so no block pattern, tile line or streak can show
    // through; the soft drifts below give it its gentle shading
    float day = RainD.x;
    float soft = fbm(wp.xz * 0.12 + 3.1) * 0.6 + fbm(wp.xz * 0.5 + 8.7) * 0.4;
    float light = (0.32 + 0.68 * day) * (0.9 + 0.14 * soft);
    // shade is a little blue, light a clean white
    vec3 snowCol = mix(vec3(0.66, 0.73, 0.86), vec3(0.95, 0.965, 0.985), clamp(light, 0.0, 1.0)) * clamp(light * 1.05, 0.25, 1.0);
    // soft drifts across the ground, and a very fine grain that fades out before it could flicker
    float drift = fbm(wp.xz * 0.35 + wp.y * 0.1);
    float detail = 1.0 - smoothstep(0.01, 0.04, pixel);
    float grain = (noise(wp.xz * 26.0 + n.xz * 3.0) - 0.5) * detail;
    snowCol *= 0.96 + 0.06 * drift + 0.025 * grain;
    // sparkles: a rare tiny round point catching the light, twinkling slowly
    vec2 faceUv = dsFaceUv(wp, n);
    vec2 sc = faceUv * 14.0;
    vec2 cell = mod(floor(sc), 1024.0);
    float sh = hash(cell + floor(mod(dsFaceLayer(wp, n), 64.0)) * 3.17);
    vec2 at = vec2(hash(cell + 1.7), hash(cell + 5.3)) * 0.6 + 0.2;
    float dot1 = 1.0 - smoothstep(0.05, 0.13, length(fract(sc) - at));
    float spark = step(0.982, sh) * dot1 * (0.4 + 0.6 * sin(t * 1.7 + sh * 300.0) * 0.5 + 0.3) * detail * smoothstep(0.6, 0.9, trust);
    snowCol += vec3(0.9, 0.95, 1.0) * spark * 0.55 * day * cover;
    // the edge of a patch is a little brighter, like the rounded top of a thin layer
    float rim = smoothstep(0.0, 0.25, cover) * (1.0 - smoothstep(0.25, 0.7, cover));
    snowCol += vec3(0.04) * rim;
    // a soft hint of the floor under it, blurred (no block pattern or tile lines), like a fresh layer you can just see
    // through; a little more of it where the snow is thinner
    vec2 px = 1.0 / vec2(textureSize(SceneSampler, 0));
    vec3 under = scene * 0.2;
    for (int i = 0; i < 8; i++) {
        float a = float(i) * 0.7854 + 0.39;
        under += texture(SceneSampler, texCoord + vec2(cos(a), sin(a)) * px * 12.0).rgb * 0.1;
    }
    float lu = max(dot(under, vec3(0.299, 0.587, 0.114)), 0.03);
    // keep its colour, lift it to the snow's brightness
    vec3 hint = under / lu * dot(snowCol, vec3(0.299, 0.587, 0.114));
    // mostly its light and shade, only a touch of its colour (grass must not turn the snow yellow)
    hint = mix(vec3(dot(hint, vec3(0.299, 0.587, 0.114))), hint, 0.25) * mix(1.0, lu / max(dot(snowCol, vec3(0.299, 0.587, 0.114)), 0.05), 0.35);
    float show = 0.22 + 0.3 * (1.0 - cover);
    return mix(snowCol, mix(snowCol, hint, 0.65), show);
}
// how melted the snow is here (the melt map, read through a wobble so the edge is ragged like real thawing snow)
float meltAt(vec3 wp) {
    vec2 wob = (vec2(fbm(wp.xz * 0.5), fbm(wp.xz * 0.5 + 7.3)) - 0.5) * 0.3;
    vec2 mapAt = (wp.xz - RainC.xy + wob) * 2.0 / vec2(textureSize(MeltSampler, 0));
    return (mapAt.x < 0.0 || mapAt.y < 0.0 || mapAt.x > 1.0 || mapAt.y > 1.0) ? 0.0 : texture(MeltSampler, mapAt).r;
}

// What sways in the wind here: 0 nothing, 1 leaves, 2 a plant (grass, flowers), 3 seagrass and the like under water.
float swayKind(vec3 wp, vec3 n, float trust) {
    Column c = column(ivec2(floor(wp.xz - n.xz * 0.02 - RainB.zw)));
    if (!c.known) return 0.0;
    if (c.mat == M_LEAVES && wp.y <= c.surf + 0.1 && wp.y > c.surf - 5.0) return 1.0;
    if (c.plant > 0.0 && wp.y > c.surf + 0.02 && wp.y < c.surf + c.plant + 0.05) return 2.0;
    // under water: anything not lying flat (the plants standing on the bottom)
    if (c.mat == M_WATER && wp.y < c.surf - 0.25 && (abs(n.y) < 0.85 || trust < 0.5)) return 3.0;
    return 0.0;
}

// The melt spread out over about 1.5 blocks (a ring of samples round the point): the frost band between the snow and the
// bare middle is that wide, a smooth gradient.
float meltSoft(vec3 wp) {
    float m = meltAt(wp) * 2.0;
    float w = 2.0;
    for (int i = 0; i < 8; i++) {
        float a = float(i) * 0.7854;
        for (int r = 1; r <= 2; r++) {
            // the band grows with the melt radius you chose (about 0.6 of it)
            float rad = float(r) * clamp(RainE.x * 0.15, 0.15, 1.2);
            m += meltAt(wp + vec3(cos(a) * rad, 0.0, sin(a) * rad));
            w += 1.0;
        }
    }
    return m / w;
}

void main() {
    vec4 sceneTex = texture(SceneSampler, texCoord);
    vec3 scene = sceneTex.rgb;
    ivec2 fragPx = ivec2(gl_FragCoord.xy);
    float depth = texelFetch(DepthSampler, fragPx, 0).r;
    if (depth >= 0.99999) {
        fragColor = vec4(scene, 1.0);
        return;
    }
    // which way the surface faces (depth_surface: snapped to the block axis), and how far that can be believed
    Surface surf = dsSurface(fragPx);
    // leaves, plants and seagrass sway: the picture of each is shifted a little along the wind, anchored at the bottom
    // for plants (their tips move most), each cluster on its own rhythm, gusts building and fading; seagrass slower, as
    // in water (cosmetic only: nothing moves in the world)
    if (RainE.w > 0.0 && RainF.x < 0.5) {
        vec3 wpL = surf.pos + ModelOffset;
        float kind = swayKind(wpL, surf.normal, surf.trust);
        if (kind > 0.0) {
            float tl = RainA.x;
            vec2 cl = floor(wpL.xz / (kind == 1.0 ? 2.0 : 1.0));
            float ph = hash(mod(cl, 1024.0)) * 6.2832;
            float gust = 0.65 + 0.35 * sin(tl * 0.35 + cl.x * 0.3) * sin(tl * 0.23 + cl.y * 0.4);
            float speed = kind == 3.0 ? 0.55 : 1.0;
            float wave = sin(tl * 1.6 * speed + ph) * 0.7 + sin(tl * 2.9 * speed + ph * 1.7) * 0.3;
            float amp;
            if (kind == 1.0) amp = 0.015 + 0.07 * RainE.w;
            else {
                // plants bend from their base: none at the ground, most at the tip
                Column pc = column(ivec2(floor(wpL.xz - RainB.zw)));
                float base = kind == 2.0 ? pc.surf : floor(wpL.y);
                float height = kind == 2.0 ? max(pc.plant, 0.3) : 1.0;
                float frac = clamp((wpL.y - base) / height, 0.0, 1.0);
                amp = (kind == 3.0 ? 0.09 : 0.04 + 0.1 * RainE.w) * frac * frac;
            }
            vec3 off = vec3(1.0, 0.0, 0.25) * wave * amp * gust + vec3(0.0, sin(tl * 2.2 + ph) * 0.005, 0.0);
            vec3 sp = toScreen(surf.pos + off);
            vec2 src = texCoord - (sp.xy - texCoord);
            float dSrc = texture(DepthSampler, src).r;
            if (dSrc < 0.99999) {
                vec3 wS = dsPos(src, dSrc) + ModelOffset;
                if (swayKind(wS, surf.normal, 0.0) == kind) {
                    sceneTex = texture(SceneSampler, src);
                    scene = sceneTex.rgb;
                }
            }
        }
    }    vec3 rel = surf.pos;
    vec3 n = surf.normal;
    float trust = surf.trust;
    vec3 wp = rel + ModelOffset;
    float dist = length(rel);
    float wet = RainB.x, snowAmt = RainB.y;
    float t = RainA.x;
    float topW = smoothstep(0.9, 0.97, n.y) * smoothstep(0.2, 0.6, trust);
    float seen = 1.0 - fogHides(rel);
    int mat = M_MEDIUM;
    float expo = topW > 0.0 ? exposure(wp, mat) : 0.0;
    vec3 col = scene;
    if (RainF.x > 0.5) {
        // under water: no rain, snow or sway; light fades into the biome's water colour with distance, the far side
        // going dark blue-green, nearer things tinted but clear
        vec3 wcolU = clamp(RainF.yzw, vec3(0.05), vec3(1.0));
        vec3 through = exp(-dist * (vec3(1.0) - wcolU) * 0.09);
        vec3 haze = wcolU * vec3(0.18, 0.24, 0.3) * (0.35 + 0.65 * RainD.x);
        float murkU = 1.0 - exp(-dist * 0.045);
        fragColor = vec4(mix(scene * through, haze, murkU * 0.85), sceneTex.a);
        return;
    }
    if (mod(RainE.z, 2.0) > 0.5) {
        if (mat != M_LAVA || topW <= 0.0) {
            // a warm light on everything round lava and fire (soft, never a glare)
            float hh = heatAt(wp.xz);
            col += vec3(1.0, 0.42, 0.12) * hh * hh * 0.15 * seen;
        }
    }

    bool waterOn = mat == M_WATER && (wet > 0.002 || snowAmt > 0.002 || RainA.w > 0.0 || RainE.z > 1.5);
    // the rain floor: everywhere but under trees and roofs
    float wetExpo = expo;
    if ((wet > 0.002 || waterOn) && topW * wetExpo > 0.0 && mat != M_LAVA) {
        vec3 w = wetSurface(scene, surf, wp, mat, mat == M_WATER ? 1.0 : wet, fragPx);
        float dryHeat = mat == M_WATER ? 0.0 : smoothstep(0.0, 0.85, heatAt(wp.xz));
        col = mix(scene, w, topW * wetExpo * seen * (mat == M_WATER ? 1.0 : smoothstep(150.0, 90.0, dist)) * (1.0 - dryHeat) * formAt(wp.xz));
    }

    // rain on walls open to it, like the tops: soaked as dark as the top of the same block (so the edge matches), a wet
    // sheen of the sky, small splashes of drops striking the face, and streaks of water running down it; dry under an
    // overhang or where nothing reaches it
    if (wet > 0.002 && mat != M_LAVA) {
        float wallR = (1.0 - smoothstep(0.15, 0.4, abs(n.y))) * smoothstep(0.4, 0.8, trust);
        if (wallR > 0.0) {
            Column own = column(ivec2(floor(wp.xz - n.xz * 0.02 - RainB.zw)));
            Column fr = column(ivec2(floor(wp.xz + n.xz * 0.5 - RainB.zw)));
            float openR = fr.known ? step(fr.surf - 0.05, wp.y) : 1.0;
            if (openR > 0.0 && own.mat != M_LEAVES) {
                float along = dot(wp.xz, vec2(abs(n.z), abs(n.x)));
                float detailW = 1.0 - smoothstep(0.02, 0.06, surf.pixel);
                float soakW = own.mat == M_ROUGH ? 0.42 : own.mat == M_SMOOTH ? 0.26 : 0.34;
                // streaks: thin lines of water running down, each its own pace
                float lane = floor(along * 7.0);
                float h1 = hash(vec2(lane, 3.1));
                float streak = (1.0 - smoothstep(0.0, 0.32, abs(fract(along * 7.0) - 0.5) * 2.0 - 0.5))
                    * smoothstep(0.55, 0.85, noise(vec2(lane * 1.7, wp.y * 1.3 + t * (1.2 + h1))));
                // splashes: a drop strikes a spot on the face and a tiny bright ring spreads and fades
                vec2 fc = vec2(along, wp.y) * 5.0;
                vec2 cell = floor(fc);
                float ph = t * (0.9 + hash(cell + 1.1) * 0.8) + hash(cell + 7.7) * 9.0;
                float age = fract(ph);
                vec2 at = vec2(hash(cell + floor(ph) * 0.37), hash(cell + floor(ph) * 0.71 + 3.3)) * 0.7 + 0.15;
                float rr = length(fract(fc) - at);
                float ring = exp(-pow((rr - age * 0.35) / 0.04, 2.0)) * (1.0 - age) * step(hash(cell + floor(ph) * 0.13), 0.55 * RainA.w);
                float kW = wallR * openR * smoothstep(0.0, 0.5, wet) * seen * smoothstep(80.0, 40.0, dist) * (1.0 - smoothstep(0.0, 0.85, heatAt(wp.xz)));
                vec3 sky = skyColour();
                vec3 wc = col * (1.0 - soakW);
                wc = mix(wc, sky, 0.12 * (0.4 + 0.6 * RainD.x));
                wc += sky * streak * 0.14 * detailW;
                col = mix(col, wc, kW);
            }
        }
    }
    if (snowAmt > 0.002) {
        float fadeFar = smoothstep(170.0, 100.0, dist) * seen;
        // builds up in patches first (the low spots), soon covering most of the ground; the edges of a patch thin out into a
        // light dusting (and melting away, the patches shrink the same way)
        float patchy = fbm(wp.xz * 0.45) * 0.7 + fbm(wp.xz * 2.3) * 0.3;
        bool leaves = mat == M_LEAVES;
        float amt = clamp(snowAmt * 1.5, 0.0, 1.0);
        // one even layer (no patches)
        float build = smoothstep(0.0, 0.25, snowAmt);
        // leaves: snow sitting in clumps on the tops of the leaves, never a flat sheet
        if (leaves) build *= smoothstep(0.12, 0.32, fbm(wp.xz * 3.2 + 2.0));
        float grain = fbm(wp.xz * 3.1) - 0.5;
        float melt = meltAt(wp);
        // melting: the layer thins out gradually (a little unevenly), never a ragged cut
        float thin = clamp(melt * 1.1, 0.0, 1.0);
        // where you walk the snow only thins (the floor shows a little more), it never opens a hole: gaps are only under
        // roofs, trees and anything above
        // where you walked: the snow goes to a thin frost round the edge (the block clearly showing through), and the
        // middle of the trail is bare
        float soft = meltSoft(wp);
        // one continuous fade: snow, frost, then the block's own colour
        // from the spread-out melt only, so the bare middle is one smooth connected area (no ragged holes)
        float sm = smoothstep(0.02, 0.9, soft);
        float meltCover = 1.0 - sm * (2.0 - sm) * 0.7 - sm * sm * 0.3;
        float cover = meltCover * build;
        float top = (mat == M_WATER || mat == M_LAVA || mat == M_SNOW) ? 0.0 : topW * expo;
        // walls and the sides of leaves open to the sky get a frost (the winter look), never under roofs
        float frost = 0.0;
        float wallW = (1.0 - smoothstep(0.15, 0.4, abs(n.y))) * smoothstep(0.4, 0.8, trust);
        float lip = 0.0, drift = 0.0;
        if (wallW > 0.0) {
            ivec2 c = ivec2(floor(wp.xz - n.xz * 0.02 - RainB.zw));
            Column wc = column(c);
            // the column in front of the wall: open to the sky above this spot?
            Column front = column(ivec2(floor(wp.xz + n.xz * 0.5 - RainB.zw)));
            float open = front.known ? step(front.surf - 0.05, wp.y) : 1.0;
            if (wc.known && wc.mat != M_WATER && wc.mat != M_LAVA && wc.mat != M_SNOW) {
                float along = dot(wp.xz, vec2(abs(n.z), abs(n.x)));
                float depthLip = (0.06 + 0.05 * noise(vec2(along * 1.5, wc.surf))) * clamp(snowAmt * 1.4 - 0.2, 0.0, 1.0);
                if (wc.mat == M_LEAVES) depthLip *= 2.6;
                // the lip fades out softly down the side (no hard edge), a gentle wave along it
                lip = wallW * smoothstep(wc.surf - depthLip - 0.09, wc.surf - depthLip + 0.03, wp.y) * step(wp.y, wc.surf + 0.01);
                // only the block's own wall (below its top): never a player, mob or armour standing there
                // it gathers at the bottom by the snow and fades out about a block up, and thins to nothing at the block's
                // corners, so two faces of a pillar never meet in a hard line (one frosted, one not)
                float above = front.known ? wp.y - front.surf : 0.5;
                // only round the edges of the face (by the snow at the bottom, the corners, under the lip at the top): the
                // middle of the side stays its own colour; both faces frost the same way at a shared corner, so they match
                float rise = 1.0 - smoothstep(0.03, 0.3, above);
                float across = fract(along);
                float side = 1.0 - smoothstep(0.0, 0.22, min(across, 1.0 - across));
                float edge = max(rise, side * 0.7);
                frost = wallW * open * step(wp.y, wc.surf + 0.01) * (wc.mat == M_LEAVES ? 0.28 : 0.38) * edge * smoothstep(0.0, 0.6, snowAmt);
                // a little drift of snow banked against the foot of the wall, so the ground snow runs into the frost
                drift = wallW * open * step(wp.y, wc.surf + 0.01) * (1.0 - smoothstep(0.04, 0.22 + 0.08 * noise(vec2(along * 2.0, 3.1)), above)) * step(-0.02, above);
                // and just under the snow lip on a top edge (a roof's side): a frost hanging from it, fading out down the side
                float hang = wc.surf - wp.y;
                float underLip = smoothstep(depthLip, depthLip + 0.04, hang) * (1.0 - smoothstep(depthLip + 0.04, depthLip + 0.3, hang));
                if (wc.mat != M_LEAVES) frost = max(frost, wallW * underLip * 0.34 * smoothstep(0.0, 0.6, snowAmt));
                // the drift at the foot is frost, not a band of snow: the block shows through it
                frost = max(frost, drift * 0.5);
                drift = 0.0;
                // walking past thaws them like the ground, and where the floor in front has melted the wall loses it too
                float thaw = 1.0 - smoothstep(0.3, 0.8, max(melt, meltAt(wp + vec3(n.x, 0.0, n.z) * 0.4)));
                lip *= thaw;
                frost *= thaw;
                drift *= thaw;
            }
        }        // leaves: one connected blanket of snow over the top of the canopy, like the snow on the ground. Leaves are full of
        // holes, and through them you see leaves further in: anything inside the canopy's top leaf block seen from above
        // (or whose facing is unknown, as in the holes) is under the same blanket; the sides only a hanging edge.
        float cap = 0.0;
        {
            Column lc = column(ivec2(floor(wp.xz - n.xz * 0.02 - RainB.zw)));
            if (lc.known && lc.mat == M_LEAVES && wp.y <= lc.surf + 0.03) {
                vec3 view = normalize(rel);
                float fromAbove = smoothstep(-0.05, -0.3, view.y);
                bool sideFace = abs(n.y) < 0.4 && trust > 0.55;
                float depthIn = lc.surf - wp.y;
                float blanket = sideFace ? 1.0 - smoothstep(0.06, 0.5, depthIn + (noise(wp.xz * 2.0 + wp.y) - 0.5) * 0.1)
                                         : max(fromAbove * step(lc.surf, ModelOffset.y), step(0.4, n.y)) * (1.0 - smoothstep(2.0, 2.4, depthIn));
                cap = blanket * smoothstep(0.0, 0.5, snowAmt) * (1.0 - smoothstep(0.0, 0.9, melt));
            }
        }
        // under a roof (anything solid above, not a tree): no snow, a clean frost on the block with its own colour
        // showing; the snow at the roof's edge fades into it. Under trees the ground stays clear.
        // frost only near the open edge, fading out towards the middle of what is covered (the middle stays its own colour)
        float roofFrost = (shelterKind > 0 ? 1.0 : 0.0) * topW * (1.0 - expo) * smoothstep(0.05, 0.6, openNear) * smoothstep(0.0, 0.5, snowAmt) * fadeFar;
        if (roofFrost > 0.0) {
            // frost: the block's own colour, paler and a little cold, a faint fine sparkle of rime
            float rime = noise(wp.xz * 30.0) * (1.0 - smoothstep(0.01, 0.04, surf.pixel));
            vec3 frosted = col * 0.84 + vec3(0.13, 0.15, 0.18) * (0.45 + 0.55 * RainD.x) + rime * 0.03;
            col = mix(col, frosted, roofFrost * 0.7 * formAt(wp.xz));
        }
        // plants (grass, flowers, anything standing on an open block that is not part of it): buried in a soft lump of snow
        // at the bottom, a light dusting above; never you (a clear circle round your own feet)
        float plant = 0.0;
        {
            Column pc = column(ivec2(floor(wp.xz - n.xz * 0.02 - RainB.zw)));
            if (pc.known && pc.mat != M_WATER && pc.mat != M_LAVA && pc.mat != M_LEAVES && pc.mat != M_SNOW
                // from just below the ground (the pixels round the foot of a plant, whose facing is unknown, would otherwise
                // stay bare and show as a thin dark line) up to the top of the plant
                && pc.plant > 0.0 && wp.y > pc.surf - 0.08 && wp.y < pc.surf + pc.plant + 0.05) {
                float h = wp.y - pc.surf;
                // like snow on a bush: soft clumps sitting on the upper parts, green showing underneath and peeking out
                // between them, and only a thin layer round the stems at the ground
                float lumpH = 0.08 + 0.06 * noise(wp.xz * 2.2);
                float lump = 1.0 - smoothstep(lumpH - 0.06, lumpH + 0.12, h);
                float clumps = smoothstep(0.28, 0.58, fbm(wp.xz * 5.0 + vec2(wp.y * 3.0, -wp.y * 2.0)) + (h - 0.45) * 0.35);
                // the upper part of the plant, whatever its height (a flower, tall grass, cane)
                float upper = smoothstep(0.1, 0.6, h / max(pc.plant, 0.5));
                float dust = max(clumps * upper, 0.5 * smoothstep(0.3, 0.9, n.y) * smoothstep(0.4, 0.8, trust));
                float away = smoothstep(0.38, 0.6, length(wp.xz - RainD.zw));
                plant = max(lump, dust) * away * smoothstep(0.0, 0.5, snowAmt) * meltCover;
            }
        }
        // warmth round lava, fire and lit campfires thins the snow like walking does (the blocks show faintly through it)
        // right next to the heat it is gone (bare blocks), a little further it thins, then the full snow again
        float heat = heatAt(wp.xz);
        float warm = (1.0 - 0.45 * smoothstep(0.12, 0.5, heat)) * (1.0 - smoothstep(0.6, 0.82, heat));
        // leaves open to the sky: frosted, and the trunk under them too, fading out down the log
        {
            Column fc = column(ivec2(floor(wp.xz - n.xz * 0.02 - RainB.zw)));
            if (fc.known && fc.mat == M_LEAVES && wp.y <= fc.surf + 0.03) {
                float dIn = fc.surf - wp.y;
                float leafFrost = (1.0 - smoothstep(3.0, 6.8, dIn)) * (1.0 - topW * step(2.8, dIn));
                leafFrost *= smoothstep(0.0, 0.5, snowAmt) * fadeFar * warm * formAt(wp.xz - n.xz * 0.02);
                vec3 rimed = mix(col, col * 0.6 + vec3(0.38, 0.43, 0.49) * (0.45 + 0.55 * RainD.x), 0.65);
                col = mix(col, rimed, leafFrost);
            }
        }
        float form = formAt(wp.xz - n.xz * 0.02);
        float amount = max(max(max(max(max(top * cover, lip * build), frost * (0.6 + 0.4 * build)), cap), plant), drift * build) * fadeFar * warm * form;
        if (amount > 0.0) {
            // no wet or damp look in the snow (that is rain's)
            vec3 ground = col;
            vec3 snowCol = snowColour(scene, wp, n, trust, cover, t, surf.pixel) * (lip > top ? 0.93 : 1.0);
            // the edges of blocks show through the snow: a soft shade along a top's edge where the ground drops away, and
            // a faint bright rim right on it, so steps and terraces read as blocks
            if (top > 0.0) {
                vec2 m2 = wp.xz - RainB.zw;
                ivec2 cc = ivec2(floor(m2));
                vec2 f2 = fract(m2);
                Column own2 = column(cc);
                if (own2.known) {
                    float e = 0.0;
                    e = max(e, step(column(cc + ivec2(-1, 0)).surf, own2.surf - 0.4) * (1.0 - smoothstep(0.0, 0.14, f2.x)));
                    e = max(e, step(column(cc + ivec2(1, 0)).surf, own2.surf - 0.4) * (1.0 - smoothstep(0.0, 0.14, 1.0 - f2.x)));
                    e = max(e, step(column(cc + ivec2(0, -1)).surf, own2.surf - 0.4) * (1.0 - smoothstep(0.0, 0.14, f2.y)));
                    e = max(e, step(column(cc + ivec2(0, 1)).surf, own2.surf - 0.4) * (1.0 - smoothstep(0.0, 0.14, 1.0 - f2.y)));
                    float rim = e * e * e;
                    snowCol *= 1.0 - 0.12 * e * (1.0 - rim);
                    snowCol += vec3(0.05) * rim;
                }
            }
            col = mix(ground, snowCol, amount);
        }
    }
    fragColor = vec4(col, sceneTex.a);
}
