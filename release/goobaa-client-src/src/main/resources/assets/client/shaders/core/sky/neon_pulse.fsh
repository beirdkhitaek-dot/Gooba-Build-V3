#version 150

// Neon Pulse: on every beat a glowing ring blasts out from straight overhead down to the horizon (with bloom and a
// colour flash), while fast neon lines bend and whip round the sky.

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
float hash3(vec3 p) {
    p = fract(p * vec3(443.8975, 397.2973, 491.1871));
    p += dot(p, p.yxz + 19.19);
    return fract((p.x + p.y) * p.z);
}
float noise3D(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash3(i), hash3(i + vec3(1.0, 0.0, 0.0)), f.x),
                   mix(hash3(i + vec3(0.0, 1.0, 0.0)), hash3(i + vec3(1.0, 1.0, 0.0)), f.x), f.y),
               mix(mix(hash3(i + vec3(0.0, 0.0, 1.0)), hash3(i + vec3(1.0, 0.0, 1.0)), f.x),
                   mix(hash3(i + vec3(0.0, 1.0, 1.0)), hash3(i + vec3(1.0, 1.0, 1.0)), f.x), f.y), f.z);
}

vec3 hueShift(vec3 c, float a) {
    const vec3 k = vec3(0.57735);
    float ca = cos(a);
    return c * ca + cross(k, c) * sin(a) + k * dot(k, c) * (1.0 - ca);
}

vec3 tonemap(vec3 x) {
    return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
}

void main() {
    vec2 uv = gl_FragCoord.xy / uResolution;
    vec2 sp = uv * 2.0 - 1.0;
    float aspect = uResolution.x / uResolution.y;
    float tanV = tan(radians(uFov) * 0.5);
    vec3 rayV = normalize(vec3(sp.x * tanV * aspect, sp.y * tanV, 1.0));
    vec3 d = normalize(rotY(uCameraDir.x) * rotX(uCameraDir.y) * rayV);

    vec3 tint = max(uColor, vec3(0.05));
    float time = uTime * uSpeed;
    // beat clock
    float bt = time * 1.1;
    float beatIdx = floor(bt);
    float ph = fract(bt);
    float beat = exp(-ph * 5.0);

    // background: near black with the tint, flashing on each beat
    vec3 col = tint * (0.025 + 0.06 * beat) + vec3(0.002, 0.002, 0.006);
    col += tint * 0.05 * exp(-abs(d.y) * 5.0) * (1.0 + beat);

    // rings: angle from straight up; each beat starts a new ring that rushes down to the horizon and beyond
    float fromTop = acos(clamp(d.y, -1.0, 1.0));
    for (int i = 0; i < 3; i++) {
        float age = ph + float(i);
        float radius = age * 1.35;
        float dist = abs(fromTop - radius);
        float fade = exp(-age * 1.4);
        vec3 rc = max(hueShift(tint, (hash1(beatIdx - float(i)) - 0.5) * 1.2), vec3(0.03));
        // wobble the ring edge a little so it's not a perfect circle
        dist += (noise3D(d * 6.0 + vec3(0.0, time * 2.0, 0.0)) - 0.5) * 0.03;
        col += rc * (exp(-160.0 * dist) * 2.4 + exp(-14.0 * dist) * 0.55) * fade;
    }

    // fast neon lines (like Bloom, but quicker and brighter on the beat)
    float t = time * 0.9;
    vec3 p = d * (uScale * 0.4 + 0.8);
    vec3 warp = vec3(noise3D(p + vec3(0.0, t * 1.3, 0.0)), noise3D(p + vec3(t * 1.1, 12.4, t * 0.7)), noise3D(p + vec3(27.1, 0.0, t * 1.2))) * 1.2;
    vec3 dr = normalize(d + warp * 0.45);
    float core = 0.0, glow = 0.0;
    for (int i = 0; i < 4; i++) {
        float fi = float(i);
        float wave = sin(dr.x * 3.0 + t * 1.6 + fi * 1.8) * cos(dr.z * 3.0 - t * 1.1 + fi * 0.7) * 0.45;
        float bend = (noise3D(dr * 2.2 + vec3(t * 0.6, fi * 4.0, t * 0.4)) - 0.5) * 0.6;
        float targetY = (fi - 1.5) * 0.28 + wave + bend;
        float dist = abs(d.y - targetY);
        core += exp(-120.0 * dist);
        glow += exp(-10.0 * dist);
    }
    float boost = 1.0 + beat * 1.2;
    col += tint * (0.5 + uIntensity * 10.0) * glow * boost * 0.6;
    col += mix(tint, vec3(1.0), 0.35) * (1.6 + uIntensity * 20.0) * core * boost;

    col = tonemap(col * 1.2);
    col += (hash2(gl_FragCoord.xy + fract(time)) - 0.5) / 255.0;
    col = mix(vec3(0.002, 0.002, 0.005), col, uAlpha);
    fragColor = vec4(col, uAlpha);
}
