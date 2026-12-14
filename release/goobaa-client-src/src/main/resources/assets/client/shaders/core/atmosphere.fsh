#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:fog.glsl>

// Atmosphere: one pass over the finished world (before the hand). Every pixel's place in the world comes back from the
// depth buffer, so the world can be greyed out where you have not been (Chroma), turned into a glowing block grid
// (Cyberspace), or lit by the aurora. The sky itself is drawn earlier, where the sky is drawn (atmosphere_sky).
//
//   ModelViewMat   = inverse(projection * camera rotation): screen -> world, relative to the camera
//   ModelOffset    = camera position relative to the Chroma map's corner
//   ColorModulator = (chroma: 0 off / 1 where you go / 2 around you, cyberspace front (blocks; < 0 off), seconds, sky grid 0..1)
//   TextureMat[0]  = (camera position mod 256 xyz, Chroma map size in blocks)
//   TextureMat[1]  = (tint rgb, colour radius (around you))
//   TextureMat[2]  = (line colour rgb, shooting stars 0..3)
//   TextureMat[3]  = (cyberspace dark sky 0/1, mark the sky in alpha 0/1, sky: 0 normal / 1 violet aurora, planet 0/1)
// The world's fog (the Fog block) is read too: what this pass paints on the land fades out where the fog hides the land,
// so a fogged distance stays the fog's colour (one fog, the sky owner's) instead of being repainted.

uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform sampler2D MapSampler;

in vec2 texCoord;

out vec4 fragColor;

#moj_import <client:depth_surface.glsl>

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
    return dsPos(uv, depth);
}

vec3 skyBand(vec3 tint) {
    return mix(vec3(0.5, 0.4, 0.82), tint, 0.2);
}

void main() {
    vec3 scene = texture(SceneSampler, texCoord).rgb;
    ivec2 fragPx = ivec2(gl_FragCoord.xy);
    float depth = texelFetch(DepthSampler, fragPx, 0).r;
    bool sky = depth >= 0.99999;
    vec3 rel = toWorld(texCoord, sky ? 1.0 : depth);
    float t = ColorModulator.z;
    vec3 tint = TextureMat[1].rgb;
    vec3 lineColor = TextureMat[2].rgb;
    vec3 col = scene;
    float dist = length(rel);
    // which way the surface faces, rebuilt from the neighbouring depths (depth_surface: the side that continues this
    // pixel's plane, snapped to the block axis; screen slopes of 2x2 pixels flipped at every edge and speckled far
    // away), with how far it can be believed: the sheen and the tiles fade out where it cannot
    float front = ColorModulator.y;
    vec3 faceNormal = vec3(0.0, 1.0, 0.0);
    float faceTrust = 0.0, worldPixel = 1.0e-4;
    if (!sky && (ColorModulator.x > 0.5 || front >= 0.0)) {
        Surface surf = dsSurface(fragPx);
        rel = surf.pos;
        faceNormal = surf.normal;
        faceTrust = surf.trust;
        worldPixel = max(surf.pixel, 1.0e-4);
    }

    // ---- Chroma: the world waits in grey; colour comes back where you go (or round you)
    float chroma = ColorModulator.x;
    // how much colour Chroma has given back here (the aurora's light below leaves that colour, the point of Chroma, alone)
    float revealed = 0.0;
    if (chroma > 0.5 && !sky) {
        vec3 world = rel + ModelOffset;
        vec2 wob = vec2(noise(world.xz * 0.45), noise(world.xz * 0.45 + 31.7)) - 0.5;
        float reveal;
        if (chroma < 1.5) {
            float size = TextureMat[0].w;
            vec2 at = (world.xz + wob * 1.3) / size;
            reveal = (at.x < 0.0 || at.y < 0.0 || at.x > 1.0 || at.y > 1.0) ? 0.0 : texture(MapSampler, at).r;
            reveal = smoothstep(0.3, 0.7, reveal);
        } else {
            float r = TextureMat[1].w;
            reveal = 1.0 - smoothstep(r - 1.6, r + 1.6, length(rel.xz + wob * 2.2));
        }
        float lum = dot(scene, vec3(0.299, 0.587, 0.114));
        // pearl: the world's own texture in soft silver (its detail kept, a little more contrast), a breath of the tint
        float detail = clamp(0.5 + (lum - 0.42) * 1.35, 0.0, 1.0);
        vec3 grey = mix(vec3(0.24 + 0.78 * detail), tint * (0.38 + 0.8 * detail), 0.2);
        // a pearly sheen that shifts as you look across surfaces, and a slow shimmer drifting over them
        float glance = mix(0.28, pow(1.0 - abs(dot(faceNormal, normalize(rel))), 2.5), faceTrust);
        vec3 iris = 0.5 + 0.5 * cos(6.2831 * (glance * 0.8 + vec3(0.0, 0.33, 0.67)) + t * 0.2);
        float shimmer = smoothstep(0.62, 0.95, noise(world.xz * 0.35 + vec2(t * 0.12, -t * 0.08)));
        grey += mix(vec3(1.0), iris, 0.45) * (glance * 0.22 + shimmer * 0.1) * (0.6 + 0.4 * detail);
        col = mix(grey, scene, reveal);
        revealed = reveal;
        // where the colour is just coming back: a soft glowing seam that breathes
        float seam = reveal * (1.0 - reveal) * 4.0;
        col += tint * seam * (0.14 + 0.08 * sin(t * 2.2 + dot(world.xz, vec2(0.7, 0.5))));
    }

    // ---- Cyberspace: the world rebuilt as a living hologram. Every block face is a panel of glowing tiles that keep
    // the world's own texture as light (deep indigo -> theme -> cyan-white), drifting in hue across the land; data runs
    // down the walls in falling columns; every few seconds a pulse rolls out over the ground lighting it tile by tile;
    // stray tiles spark; the real edges of things glow; far away the world decompiles, its tiles blinking out into the
    // violet; a slow scan band passes over everything.
    if (front >= 0.0) {
        float inside = 1.0 - smoothstep(front - 4.0, front, dist);
        vec3 cyber = col;
        if (!sky) {
            vec3 world = rel + TextureMat[0].xyz;
            vec3 an = abs(faceNormal);
            vec3 band = skyBand(tint);
            float pixel = worldPixel;
            bool top = an.y > 0.9, wall = an.y < 0.5;
            // the face's own 2D coordinates, and which plane it lies in (steady to 1/16 of a block: a slab's top sits on
            // a half, where rounding to whole blocks flipped from pixel to pixel)
            vec2 uv = top ? world.xz : (an.x > 0.9 ? vec2(world.z, world.y) : world.xy);
            float layer = dsFaceLayer(world, top ? vec3(0.0, 1.0, 0.0) : (an.x > 0.9 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 0.0, 1.0)));
            float res = 4.0;
            vec2 cell = floor(uv * res);
            vec2 cf = fract(uv * res) - 0.5;
            float h = hash(cell + layer * 17.13);
            // a tile: a rounded square with a dark gap round it (the gap fades out far away where it would shimmer)
            float edgeD = max(abs(cf.x), abs(cf.y));
            float aa = pixel * res * 1.5;
            float gapFade = 1.0 - smoothstep(0.05, 0.16, pixel);
            float tile = mix(1.0, 1.0 - smoothstep(0.40 - aa, 0.40 + aa, edgeD), gapFade * smoothstep(0.25, 0.7, faceTrust));
            // the world's light, as a duotone with a hot top end
            float lum = dot(scene, vec3(0.299, 0.587, 0.114));
            float drift = 0.5 + 0.5 * sin(dot(world.xz, vec2(0.045, 0.031)) + t * 0.22);
            vec3 hueA = mix(tint, vec3(1.0, 0.42, 0.85), drift * 0.55);
            vec3 hueB = mix(vec3(0.35, 0.9, 1.0), vec3(1.0), 0.25);
            vec3 led = mix(vec3(0.09, 0.04, 0.19) + hueA * 0.06, hueA * 0.95, smoothstep(0.06, 0.5, lum));
            led = mix(led, hueB, smoothstep(0.55, 0.95, lum) * 0.8);
            // each tile breathes on its own, a few are off, a few spark; once tiles shrink to a pixel or less they would
            // only sparkle, so there they all go to their average
            float tiny = smoothstep(0.3, 0.8, pixel * res);
            float on = mix(step(0.12, h), 0.88, tiny);
            float breathe = mix(0.72 + 0.28 * sin(t * (0.8 + h * 2.6) + h * 40.0), 0.72, tiny);
            float spark = step(0.993, fract(h * 91.7 + floor(t * 5.0 + h * 3.0) * 0.137)) * on * (1.0 - tiny);
            // data falling down the walls: columns of tiles with a bright head and a fading tail
            float rain = 0.0;
            if (wall) {
                float colId = cell.x + layer * 7.0;
                float speed = 0.35 + hash(vec2(colId, 3.7)) * 0.55;
                // p runs up to 1 at the head, which moves down the wall; the tail (p a little under 1) trails above it,
                // so the column's one hard edge is the head's leading edge, not a cut line across the top of its tail
                float p = fract(-uv.y / 7.0 + t * speed * 0.6 + hash(vec2(colId, 9.1)));
                float headCell = 1.0 - smoothstep(0.0, 0.035, 1.0 - p);
                rain = pow(p, 7.0) * 0.9 + headCell * 1.5;
                rain *= step(0.45, hash(vec2(colId, 1.3))) * smoothstep(0.25, 0.7, faceTrust);
            }
            // the pulse over the ground, lighting whole tiles
            float period = 4.0, reach = 56.0;
            float ringR = fract(t / period) * reach;
            vec2 centre = (cell + 0.5) / res - TextureMat[0].xz;
            float ground = length(top ? centre : rel.xz);
            float ring = exp(-abs(ground - ringR) / 1.4) * (1.0 - ringR / reach);
            float wake = ground < ringR ? exp(-(ringR - ground) / 6.0) * (1.0 - ringR / reach) : 0.0;
            // real edges (steps, corners, outlines) from the depth buffer
            vec2 spx = 1.0 / vec2(textureSize(DepthSampler, 0));
            float dL = texture(DepthSampler, texCoord - vec2(spx.x, 0.0)).r, dR = texture(DepthSampler, texCoord + vec2(spx.x, 0.0)).r;
            float dD = texture(DepthSampler, texCoord - vec2(0.0, spx.y)).r, dU = texture(DepthSampler, texCoord + vec2(0.0, spx.y)).r;
            float cx = abs(dL + dR - 2.0 * depth) / (abs(dR - dL) + 1.0e-6);
            float cy = abs(dD + dU - 2.0 * depth) / (abs(dU - dD) + 1.0e-6);
            float crease = smoothstep(0.35, 1.2, max(cx, cy));
            // far away the world decompiles: tiles blink out at random
            float kept = 1.0 - smoothstep(28.0, 95.0, dist) * 0.85;
            float keep = mix(step(hash(cell * 1.37 + layer + floor(t * 1.5) * 0.11), kept), kept, tiny);
            float glow = on * keep * tile;
            vec3 base = vec3(0.012, 0.008, 0.03);
            cyber = base
                + led * glow * breathe * (0.85 + wake * 0.6)
                + hueB * glow * (rain * 0.9 + ring * 1.2 + spark * 1.6)
                + hueA * crease * 0.9 + vec3(1.0) * crease * crease * 0.2;
            // a slow scan band sweeping down the screen
            float scan = exp(-pow((texCoord.y - (1.0 - fract(t * 0.18))) * 18.0, 2.0));
            cyber += hueB * scan * 0.12 * glow;
            cyber *= 0.94 + 0.06 * sin(gl_FragCoord.y * 1.5);
            // the distance melts into the horizon's violet
            cyber = mix(cyber, band * 0.45, smoothstep(40.0, 170.0, dist) * 0.85);
            if (front < 400.0) cyber += hueB * exp(-abs(dist - front) / 0.8) * 0.6;
        }
        col = mix(col, cyber, clamp(inside, 0.0, 1.0));
    }

    // under the aurora the world takes its light: a little less colour, cool lavender, and a violet haze into the distance
    if (!sky && TextureMat[3].z > 1.5 && !(front >= 0.0 && TextureMat[3].x > 0.5)) {
        float lum = dot(col, vec3(0.299, 0.587, 0.114));
        vec3 night = mix(vec3(lum), col, 0.6 + 0.4 * revealed) * mix(vec3(0.8, 0.76, 1.0), vec3(0.92, 0.9, 1.0), revealed) * 0.86 + skyBand(tint) * 0.03;
        night = mix(night, skyBand(tint) * 0.72, smoothstep(35.0, 240.0, dist) * 0.7);
        // things that glow (effects, lights) keep their light
        float glowing = smoothstep(0.55, 0.9, max(col.r, max(col.g, col.b)));
        col = mix(night, col, glowing * 0.85);
    }

    // the world's fog stays in front of whatever was painted on the land
    if (!sky) {
        float hidden = clamp(total_fog_value(fog_spherical_distance(rel), fog_cylindrical_distance(rel), FogEnvironmentalStart,
            FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a, 0.0, 1.0);
        col = mix(col, scene, hidden);
    }

    // for the bloom later: the sky is marked (alpha 0) so it only glows a little, unless it is our own sky
    fragColor = vec4(col, TextureMat[3].y > 0.5 && sky && TextureMat[3].z < 0.5 ? 0.0 : 1.0);
}
