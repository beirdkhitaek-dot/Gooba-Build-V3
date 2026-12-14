#version 150

layout(std140) uniform TextureData {
    vec4 screen;
    vec4 rect;
    vec4 uv;
    vec4 radii;
    vec4 extra;
    vec4 tint[4];
};

out vec2 pixelCoord;
out vec2 texCoord;
out vec4 vertexColor;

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

    pixelCoord = pos * rect.zw;
    texCoord = mix(uv.xy, uv.zw, pos);

    int corner = pos.x < 0.5 ? (pos.y < 0.5 ? 0 : 3) : (pos.y < 0.5 ? 1 : 2);
    vertexColor = tint[corner];

    vec2 local = pos * rect.zw;
    float angle = extra.x;
    if (angle != 0.0) {
        vec2 center = rect.zw * 0.5;
        vec2 offset = local - center;
        float s = sin(angle);
        float c = cos(angle);
        local = center + vec2(offset.x * c - offset.y * s, offset.x * s + offset.y * c);
    }

    vec2 screenPos = rect.xy + local;
    vec2 ndcPos = (screenPos / max(screen.xy, vec2(1.0))) * 2.0 - 1.0;
    ndcPos.y = -ndcPos.y;
    gl_Position = vec4(ndcPos, 0.0, 1.0);
}
