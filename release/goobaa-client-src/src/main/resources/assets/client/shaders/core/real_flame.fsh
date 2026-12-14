#version 330

#moj_import <minecraft:globals.glsl>

// Real Fire: a flame drawn live on a quad. texCoord0.x is the flame's seed (whole part) plus its width (0..1 across),
// texCoord0.y runs 0 at the base to 1 at the top; vertexColor: rgb picks the colours (blue = soul fire), a its strength.
// Rising turbulence bends and tears the flame, a white-gold core at the base fades through orange to deep red tips; a few
// of these crossed through each other read as one solid, living fire from every side.

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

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
        p = p * 2.02 + vec2(7.1, 3.7);
        a *= 0.5;
    }
    return v;
}

void main() {
    float seed = floor(texCoord0.x);
    float x = fract(texCoord0.x) * 2.0 - 1.0;
    float y = clamp(texCoord0.y, 0.0, 1.0);
    float t = GameTime * 1200.0 + seed * 7.13;
    vec2 s = vec2(mod(seed * 3.17, 50.0), mod(seed * 1.91, 50.0));
    // turbulence rising through the flame
    float n1 = fbm(vec2(x * 1.7, y * 2.4 - t * 2.1) + s);
    float n2 = fbm(vec2(x * 3.6, y * 4.6 - t * 3.7) + s * 1.3 + n1 * 1.4);
    float sway = (n1 - 0.5) * 0.55 * y;
    // a body that narrows to tongues at the top
    float w = mix(0.66, 0.05, pow(y, 0.85));
    float d = abs(x - sway) / max(w, 0.02);
    float edge = d + (n2 - 0.5) * 0.95 * y;
    float body = 1.0 - smoothstep(0.5, 1.0, edge);
    float top = 1.0 - smoothstep(0.3, 0.95, y + (n2 - 0.5) * 0.4);
    float bottom = smoothstep(0.0, 0.12, y);
    float heat = clamp(body * top * bottom, 0.0, 1.0);
    float core = (1.0 - smoothstep(0.0, 0.6, edge)) * (1.0 - smoothstep(0.05, 0.55, y)) * bottom;
    bool soul = vertexColor.b > 0.5 && vertexColor.r < 0.5;
    vec3 outer = soul ? vec3(0.05, 0.35, 0.9) : vec3(0.85, 0.16, 0.03);
    vec3 mid = soul ? vec3(0.2, 0.85, 1.0) : vec3(1.0, 0.52, 0.09);
    vec3 hot = soul ? vec3(0.85, 1.0, 1.0) : vec3(1.0, 0.9, 0.62);
    vec3 col = mix(outer, mid, smoothstep(0.05, 0.6, heat));
    col = mix(col, hot, core * 0.85);
    float a = heat * vertexColor.a * (0.75 + 0.35 * core);
    if (a < 0.004) discard;
    fragColor = vec4(col, a);
}