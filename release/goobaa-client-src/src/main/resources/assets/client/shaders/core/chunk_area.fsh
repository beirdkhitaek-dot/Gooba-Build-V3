#version 150

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

in vec2 texCoord0;
in vec4 vertexColor;
flat in vec2 areaSize;

out vec4 fragColor;

void main() {
    vec2 p = texCoord0 * areaSize;
    vec2 half = areaSize * 0.5;
    float radius = min(1.75, min(half.x, half.y));
    vec2 q = abs(p - half) - half + radius;
    float dist = min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
    float aa = max(fwidth(dist) * 0.75, 0.004);
    float fill = 1.0 - smoothstep(-aa, aa, dist);
    float rim = (1.0 - smoothstep(0.45 - aa, 0.45 + aa, abs(dist))) * fill;
    float alpha = vertexColor.a * mix(0.55, 1.0, rim);
    vec3 rgb = mix(vertexColor.rgb, vec3(1.0), rim * 0.3);
    alpha *= fill;
    if (alpha < 0.003) discard;
    fragColor = vec4(rgb, alpha) * ColorModulator;
}
