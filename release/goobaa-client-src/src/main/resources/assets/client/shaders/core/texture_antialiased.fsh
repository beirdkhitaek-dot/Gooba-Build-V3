#version 150

layout(std140) uniform TextureData {
    vec4 screen;
    vec4 rect;
    vec4 uv;
    vec4 radii;
    vec4 extra;
    vec4 tint[4];
};

uniform sampler2D Sampler0;

in vec2 pixelCoord;
in vec2 texCoord;
in vec4 vertexColor;
out vec4 fragColor;

float roundedDistance(vec2 position, vec2 size, vec4 radius) {
    radius.xy = position.x > 0.0 ? radius.xy : radius.wz;
    radius.x = position.y > 0.0 ? radius.x : radius.y;
    vec2 value = abs(position) - size + radius.x;
    return min(max(value.x, value.y), 0.0) + length(max(value, 0.0)) - radius.x;
}

void main() {
    vec4 sampled = texture(Sampler0, texCoord) * vertexColor;
    if (sampled.a <= 0.001) discard;

    vec2 halfSize = rect.zw * 0.5;
    float maxRadius = min(halfSize.x, halfSize.y);
    vec4 radius = min(vec4(radii.x, radii.w, radii.z, radii.y), vec4(maxRadius));

    float distance = roundedDistance(halfSize - pixelCoord, halfSize, radius);
    float width = max(fwidth(distance), 1.0e-5) * max(extra.y > 0.0 ? extra.y : screen.z, 0.001);
    float coverage = clamp(0.5 - distance / width, 0.0, 1.0);
    if (coverage <= 0.001) discard;

    fragColor = vec4(sampled.rgb, sampled.a * coverage);
}
