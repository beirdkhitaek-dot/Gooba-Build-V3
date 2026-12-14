#version 150

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

in vec2 texCoord0;
in vec4 vertexColor;
flat in vec2 cellData;

out vec4 fragColor;

// One chunk cell of a merged area. The rim is only drawn on edges that border empty space,
// so neighbouring cells join into a single shape.
// mask bits: 1 = -X open, 2 = +X open, 4 = -Z open, 8 = +Z open,
//            16/32/64/128 = diagonal (-X-Z, +X-Z, -X+Z, +X+Z) empty (concave inner corners).
void main() {
    float size = cellData.x;
    int mask = int(cellData.y + 0.5);
    vec2 p = texCoord0 * size;
    float r = 1.75;
    bool L = (mask & 1) != 0;
    bool R = (mask & 2) != 0;
    bool N = (mask & 4) != 0;
    bool S = (mask & 8) != 0;

    float d = 10000.0;
    if (L) d = min(d, p.x);
    if (R) d = min(d, size - p.x);
    if (N) d = min(d, p.y);
    if (S) d = min(d, size - p.y);

    // Rounded outer corners.
    if (L && N && p.x < r && p.y < r) d = r - length(p - vec2(r, r));
    if (R && N && p.x > size - r && p.y < r) d = r - length(p - vec2(size - r, r));
    if (L && S && p.x < r && p.y > size - r) d = r - length(p - vec2(r, size - r));
    if (R && S && p.x > size - r && p.y > size - r) d = r - length(p - vec2(size - r, size - r));

    // Inner (concave) corners where two neighbours meet but the diagonal is empty.
    if (!L && !N && (mask & 16) != 0) d = min(d, length(p));
    if (!R && !N && (mask & 32) != 0) d = min(d, length(p - vec2(size, 0.0)));
    if (!L && !S && (mask & 64) != 0) d = min(d, length(p - vec2(0.0, size)));
    if (!R && !S && (mask & 128) != 0) d = min(d, length(p - vec2(size, size)));

    float aa = max(fwidth(d) * 0.75, 0.004);
    float fill = smoothstep(-aa, aa, d);
    float rim = (1.0 - smoothstep(0.45 - aa, 0.45 + aa, d)) * fill;
    float alpha = vertexColor.a * mix(0.55, 1.0, rim) * fill;
    vec3 rgb = mix(vertexColor.rgb, vec3(1.0), rim * 0.3);
    if (alpha < 0.003) discard;
    fragColor = vec4(rgb, alpha) * ColorModulator;
}
