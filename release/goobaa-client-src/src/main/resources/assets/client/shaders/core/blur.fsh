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

uniform sampler2D Sampler0;

in vec2 pixelCoord;
in vec2 screenCoord;
out vec4 fragColor;

float roundedDistance(vec2 position, vec2 size, vec4 radius) {
    radius.xy = position.x > 0.0 ? radius.xy : radius.wz;
    radius.x = position.y > 0.0 ? radius.x : radius.y;
    vec2 value = abs(position) - size + radius.x;
    return min(max(value.x, value.y), 0.0) + length(max(value, 0.0)) - radius.x;
}

vec4 radiusOrder() {
    return vec4(radii.x, radii.w, radii.z, radii.y);
}

void main() {
    vec2 halfSize = rect.zw * 0.5;
    float maxRadius = min(halfSize.x, halfSize.y);
    vec4 radius = min(radiusOrder(), vec4(maxRadius));
    float distance = roundedDistance(halfSize - pixelCoord, halfSize, radius);

    float coverage = clamp(0.5 - distance / max(fwidth(distance), 1.0e-5), 0.0, 1.0);
    if (coverage <= 0.001) discard;

    vec2 sampleCoord = screenCoord;

    float distortion = glass.x;
    float waveSize = glass.y;
    if (distortion > 0.0 && waveSize > 0.0) {
        vec2 wave = vec2(
            sin(pixelCoord.y / waveSize),
            cos(pixelCoord.x / waveSize)
        );
        sampleCoord += wave * distortion / max(screen.xy, vec2(1.0));
    }

    sampleCoord.y = 1.0 - sampleCoord.y;
    vec4 blurred = texture(Sampler0, clamp(sampleCoord, vec2(0.0), vec2(1.0)));

    float alpha = clamp(screen.w, 0.0, 1.0);
    float mixAmount = sweep.w < 0.0 ? tint.a : clamp(sweep.w, 0.0, 1.0) * tint.a;
    vec3 color = mix(blurred.rgb, tint.rgb, mixAmount);

    float edgeLight = glass.z;
    if (edgeLight > 0.0) {
        float edge = 1.0 - clamp(-distance / max(edgeLight, 0.001), 0.0, 1.0);
        color += vec3(edge * glass.w);
    }

    float sweepPosition = sweep.x;
    if (sweepPosition >= 0.0) {
        float band = 1.0 - clamp(abs(pixelCoord.x / max(rect.z, 1.0) - sweepPosition) / max(sweep.y, 0.001), 0.0, 1.0);
        color += vec3(band * band * 0.35);
    }

    if (sweep.z > 0.5) {
        float band = 1.0 - clamp(abs(pixelCoord.x / max(rect.z, 1.0) - sweepPosition) / max(sweep.y, 0.001), 0.0, 1.0);
        fragColor = vec4(vec3(1.0), band * band * alpha * coverage);
        return;
    }

    fragColor = vec4(color, alpha * coverage);
}
