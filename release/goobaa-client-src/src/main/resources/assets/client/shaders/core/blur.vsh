#version 150

layout(std140) uniform BlurData {
    vec4 rect;
    vec4 screen;
    vec4 frame;
    vec4 radii;
    vec4 tint;
    vec4 glass;
    vec4 sweep;
};

out vec2 pixelCoord;
out vec2 screenCoord;

void main() {
    int vertexIndex = gl_VertexID % 6;
    vec2 positions[6] = vec2[](
        vec2(0.0, 0.0),
        vec2(1.0, 0.0),
        vec2(1.0, 1.0),
        vec2(0.0, 0.0),
        vec2(1.0, 1.0),
        vec2(0.0, 1.0)
    );
    vec2 pos = positions[vertexIndex];
    vec2 screenPos = rect.xy + pos * rect.zw;

    pixelCoord = pos * rect.zw;
    screenCoord = screenPos / max(screen.xy, vec2(1.0));

    vec2 ndcPos = screenCoord * 2.0 - 1.0;
    ndcPos.y = -ndcPos.y;
    gl_Position = vec4(ndcPos, 0.0, 1.0);
}
