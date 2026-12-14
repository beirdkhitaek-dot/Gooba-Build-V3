#version 150

layout(std140) uniform KawaseData {
    vec4 kawase;
};

uniform sampler2D Sampler0;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 texelSize = 1.0 / max(kawase.xy, vec2(1.0));
    vec2 halfPixel = texelSize * 0.5;
    vec2 offset = texelSize * max(kawase.z, 0.0);

    vec4 sum = texture(Sampler0, texCoord) * 4.0;
    sum += texture(Sampler0, texCoord - halfPixel - offset);
    sum += texture(Sampler0, texCoord + halfPixel + offset);
    sum += texture(Sampler0, texCoord + vec2(halfPixel.x + offset.x, -halfPixel.y - offset.y));
    sum += texture(Sampler0, texCoord - vec2(halfPixel.x + offset.x, -halfPixel.y - offset.y));

    fragColor = sum / 8.0;
}
