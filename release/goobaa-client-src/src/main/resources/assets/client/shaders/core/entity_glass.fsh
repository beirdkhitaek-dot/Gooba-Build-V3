#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:globals.glsl>

in vec4 vertexColor;
in vec2 faceUv;
in vec2 faceSize;
in vec3 viewPos;
in vec3 viewNormal;
in vec2 strength;
flat in int kind;

uniform sampler2D Sampler0;

out vec4 fragColor;

// Glass: one face of a glass box. What is behind it (a copy of the screen) is bent like a thick glass block -
// magnified a little towards the middle and pulled along a bevel by each edge, with a light frosted blur and faint
// rainbow fringes - then lightly tinted, with a soft fresnel, a specular highlight, the light sweep, and a fine bright
// line on the edges.
//
// The face is a plain rectangle, not a rounded one: every edge of the box is shared by two faces, and both measure
// their rim and bevel from that same straight edge, so the faces meet cleanly along it and at the corners, like one
// solid slab (rounded corners per face left notches and doubled rims where the faces meet).
void main() {
    vec3 tint = vertexColor.rgb;
    float sweep = vertexColor.a;
    float frost = strength.x;
    float edgeGain = strength.y * 2.0;

    vec2 halfSize = max(faceSize * 0.5, vec2(1.0e-4));
    vec2 d = faceUv - halfSize;
    // distance (blocks) to the nearer edge along each axis of the face, and to the nearest edge
    vec2 e2 = max(halfSize - abs(d), vec2(0.0));
    float edge = min(e2.x, e2.y);
    // the same distances in screen pixels (faceUv changes this much per pixel along each axis)
    vec2 perPx = vec2(length(vec2(dFdx(faceUv.x), dFdy(faceUv.x))), length(vec2(dFdx(faceUv.y), dFdy(faceUv.y))));
    vec2 e2px = e2 / max(perPx, vec2(1.0e-6));
    float edgePx = min(e2px.x, e2px.y);

    // ---- refraction: an offset on the face (in blocks), turned into pixels with the screen-space derivatives
    vec2 screenUv = gl_FragCoord.xy / ScreenSize;
    mat2 J = mat2(dFdx(faceUv), dFdy(faceUv));
    vec2 offPx = vec2(0.0);
    if (abs(determinant(J)) > 1.0e-10) {
        // a gentle lens, and a bevel along each edge: the two edges' pulls simply add up near a corner, so the bevel
        // runs smoothly round it and matches the neighbouring face's bevel along the shared edge
        vec2 lens = -d * 0.1;
        float bw = min(0.045, min(halfSize.x, halfSize.y) * 0.7);
        vec2 prof = clamp(1.0 - e2 / bw, 0.0, 1.0);
        vec2 bevel = -sign(d) * prof * prof * 0.028;
        offPx = inverse(J) * (lens + bevel);
    }
    float cap = ScreenSize.y * 0.05;
    float ol = length(offPx);
    if (ol > cap) offPx *= cap / ol;
    vec2 off = offPx / ScreenSize;

    // ---- a light frosted blur (wider with more Frost) on a turned golden spiral, and faint rainbow fringes
    float spin = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) * 6.2831853;
    vec2 px = (ScreenSize.y / 1080.0) * (2.0 + 11.0 * frost) / ScreenSize;
    vec3 acc = vec3(0.0);
    for (int i = 0; i < 16; i++) {
        float r = sqrt((float(i) + 0.5) / 16.0);
        float a = float(i) * 2.3999632 + spin;
        vec2 o = vec2(cos(a), sin(a)) * r * px;
        acc.r += texture(Sampler0, screenUv + off * 0.96 + o).r;
        acc.g += texture(Sampler0, screenUv + off + o).g;
        acc.b += texture(Sampler0, screenUv + off * 1.04 + o).b;
    }
    vec3 scene = acc / 16.0;

    // ---- the glass itself: clear and lightly tinted, a soft fresnel sheen where it is seen edge-on
    vec3 V = normalize(-viewPos);
    vec3 N = normalize(viewNormal);
    if (dot(N, V) < 0.0) N = -N;
    float ndv = clamp(dot(N, V), 0.0, 1.0);
    float fresnel = pow(1.0 - ndv, 4.0);
    vec3 glass = scene * mix(vec3(1.0), tint, 0.8) + tint * 0.025;
    glass = mix(glass, mix(tint, vec3(1.0), 0.6), clamp(fresnel * 0.22 + frost * 0.08, 0.0, 0.4));
    // the faces turned up catch a little of the sky, so the box's sides read apart
    vec3 R = reflect(-V, N);
    glass = mix(glass, mix(tint, vec3(1.0), 0.75), smoothstep(-0.3, 1.0, R.y) * 0.07);
    // the bevel: lighter towards each edge (the glass is thicker there and catches more light); the faces on both
    // sides of an edge do the same, so the edge reads as one rounded, polished ridge...
    float bevelLight = exp(-edge / 0.007);
    glass = mix(glass, mix(tint, vec3(1.0), 0.6), bevelLight * 0.26);
    // ...and a fine dark line just inside the bright one, where the bevel turns away (a cut-glass edge)
    float cutLine = smoothstep(1.4, 2.4, edgePx) * (1.0 - smoothstep(2.6, 4.5, edgePx));
    glass *= 1.0 - 0.12 * cutLine;
    glass += vec3(1.0) * sweep * 0.3;
    // a specular highlight, like light catching polished glass
    vec3 L = normalize(vec3(-0.35, 0.75, 0.55));
    float spec = pow(max(dot(R, L), 0.0), 40.0);
    glass += vec3(1.0) * spec * 0.28;

    // ---- the edge: a fine bright line (about a pixel and a half on each face) and a faint tinted glow just inside
    float line = 1.0 - smoothstep(0.5, 1.6, edgePx);
    float inner = exp(-edgePx / 5.0);
    vec3 edgeCol = mix(tint, vec3(1.0), 0.7);
    vec3 color = mix(glass, edgeCol, clamp(line * 0.8 * edgeGain, 0.0, 0.9));
    color += mix(tint, vec3(1.0), 0.5) * inner * 0.07 * edgeGain;
    float alpha = clamp(0.9 + line * 0.1, 0.0, 1.0);
    // what the armour below calls the edge's glow
    vec3 glow = mix(tint, vec3(1.0), 0.6) * (line * 0.6 + inner * 0.07);

    // ---- armour: a thick glass shell round the body
    const float WALL = 0.04;
    if (kind == 1) {
        // the outside of a plate. Its cut edge runs all round it, a wall's thickness wide: bright where the light
        // catches the cut, a dark line where the cut meets the inside face, and the plate clearer in the middle so the
        // inside of the shell and the body in it show through
        float cut = 1.0 - smoothstep(WALL * 0.8, WALL, edge);
        float facet = smoothstep(0.0, WALL, edge);
        vec3 cutLight = scene * mix(vec3(1.0), tint, 0.7) * 0.95 + mix(tint, vec3(1.0), 0.5) * (0.1 + 0.18 * (1.0 - facet));
        color = mix(color, cutLight + glow * edgeGain, cut * 0.6);
        float seam = exp(-pow((edge - WALL) / 0.0035, 2.0));
        color *= 1.0 - 0.45 * seam;
        color += mix(tint, vec3(1.0), 0.7) * exp(-pow((edge - WALL - 0.006) / 0.003, 2.0)) * 0.35;
        alpha = mix(0.55 + 0.25 * fresnel, 0.92, cut) + line * 0.08;
    } else if (kind == 2) {
        // the inside of the far wall, seen through the shell: the glass a little deeper in colour, no sweep, a soft rim
        vec3 wall = scene * mix(vec3(1.0), tint, 0.95) * 0.86 + tint * 0.05;
        wall = mix(wall, mix(tint, vec3(1.0), 0.4), exp(-edge / 0.012) * 0.35);
        color = wall;
        alpha = 0.8;
    }
    fragColor = vec4(color, alpha);
}
