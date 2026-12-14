#version 150

in vec2 pixelCoord;
in vec2 rectSize;
in vec4 cornerRadii;
in vec4 edgeColors[8];
in vec4 thickness0;
in vec4 thickness1;
in float smoothness;
in float guiScale;

out vec4 fragColor;

float roundedDistance(vec2 position, vec2 size, vec4 radius) {
    radius.xy = position.x > 0.0 ? radius.xy : radius.wz;
    radius.x = position.y > 0.0 ? radius.x : radius.y;
    vec2 value = abs(position) - size + radius.x;
    return min(max(value.x, value.y), 0.0) + length(max(value, 0.0)) - radius.x;
}

vec4 radiusOrder() {
    return vec4(cornerRadii.x, cornerRadii.w, cornerRadii.z, cornerRadii.y);
}

float thicknessAt(float angle) {
    float slot = angle / 45.0;
    int low = int(floor(slot)) % 8;
    int high = (low + 1) % 8;
    float blend = fract(slot);

    float lowValue = 0.0;
    float highValue = 0.0;
    for (int i = 0; i < 8; i++) {
        float value = i < 4 ? thickness0[i] : thickness1[i - 4];
        if (i == low) lowValue = value;
        if (i == high) highValue = value;
    }
    return mix(lowValue, highValue, blend);
}

vec4 colorAt(float angle) {
    float slot = angle / 45.0;
    int low = int(floor(slot)) % 8;
    int high = (low + 1) % 8;
    float blend = fract(slot);

    vec4 lowColor = vec4(0.0);
    vec4 highColor = vec4(0.0);
    for (int i = 0; i < 8; i++) {
        if (i == low) lowColor = edgeColors[i];
        if (i == high) highColor = edgeColors[i];
    }
    return mix(lowColor, highColor, blend);
}

void main() {
    vec2 halfSize = rectSize * 0.5;
    float maxRadius = min(halfSize.x, halfSize.y);
    vec4 radius = min(radiusOrder(), vec4(maxRadius));

    vec2 centered = pixelCoord - halfSize;
    float distance = roundedDistance(halfSize - pixelCoord, halfSize, radius);

    float angle = degrees(atan(centered.y, centered.x));
    if (angle < 0.0) angle += 360.0;

    float width = max(thicknessAt(angle), 0.0);
    if (width <= 0.0) discard;

    vec4 color = colorAt(angle);
    if (color.a <= 0.001) discard;

    float band = abs(distance + width * 0.5) - width * 0.5;
    float aa = max(fwidth(band), 1.0e-5) * max(smoothness, 0.001);
    float coverage = clamp(0.5 - band / aa, 0.0, 1.0);
    if (coverage <= 0.001) discard;

    fragColor = vec4(color.rgb, color.a * coverage);
}
