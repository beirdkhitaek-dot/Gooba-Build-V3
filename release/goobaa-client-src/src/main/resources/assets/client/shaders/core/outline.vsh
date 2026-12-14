#version 150

layout(std140) uniform OutlineData {
    vec4 screen;
    vec4 outlines[832];
};

out vec2 pixelCoord;
out vec2 rectSize;
out vec4 cornerRadii;
out vec4 edgeColors[8];
out vec4 thickness0;
out vec4 thickness1;
out float smoothness;
out float guiScale;

void main() {
    int outlineIndex = gl_VertexID / 6;
    int vertexIndex = gl_VertexID % 6;
    int base = outlineIndex * 13;

    vec4 rect = outlines[base];
    vec4 radii = outlines[base + 1];

    vec4 thickA = outlines[base + 10];
    vec4 thickB = outlines[base + 11];
    float maxThickness = max(
        max(max(thickA.x, thickA.y), max(thickA.z, thickA.w)),
        max(max(thickB.x, thickB.y), max(thickB.z, thickB.w))
    );
    float pad = maxThickness + 2.0;

    vec2 positions[6] = vec2[](
        vec2(0.0, 0.0),
        vec2(1.0, 0.0),
        vec2(1.0, 1.0),
        vec2(0.0, 0.0),
        vec2(1.0, 1.0),
        vec2(0.0, 1.0)
    );
    vec2 pos = positions[vertexIndex];
    vec2 drawOrigin = rect.xy - vec2(pad);
    vec2 drawSize = rect.zw + vec2(pad * 2.0);
    vec2 screenPos = drawOrigin + pos * drawSize;

    pixelCoord = screenPos - rect.xy;
    rectSize = rect.zw;
    cornerRadii = radii;
    edgeColors[0] = outlines[base + 2];
    edgeColors[1] = outlines[base + 3];
    edgeColors[2] = outlines[base + 4];
    edgeColors[3] = outlines[base + 5];
    edgeColors[4] = outlines[base + 6];
    edgeColors[5] = outlines[base + 7];
    edgeColors[6] = outlines[base + 8];
    edgeColors[7] = outlines[base + 9];
    thickness0 = thickA;
    thickness1 = thickB;
    smoothness = outlines[base + 12].x;
    guiScale = screen.z;

    vec2 ndcPos = (screenPos / max(screen.xy, vec2(1.0))) * 2.0 - 1.0;
    ndcPos.y = -ndcPos.y;
    gl_Position = vec4(ndcPos, 0.0, 1.0);
}
