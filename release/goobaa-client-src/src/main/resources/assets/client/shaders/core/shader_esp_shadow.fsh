#version 150

layout(std140) uniform EspShadowData {
    vec4 texelDirection;
    vec4 blurData;
    vec4 kernel[16];
};

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
in vec2 texCoord;
out vec4 fragColor;

float weight(int index) {
    return kernel[index / 4][index % 4];
}

void main() {
    if (texelDirection.z == 0.0 && texture(Sampler1, texCoord).a > 0.0) discard;
    vec4 pixelColor = texture(Sampler0, texCoord);
    pixelColor.rgb *= pixelColor.a;
    pixelColor *= weight(0);
    for (int i = 1; i <= int(blurData.x); i++) {
        vec2 offset = float(i) * texelDirection.xy * texelDirection.zw;
        vec4 left = texture(Sampler0, clamp(texCoord - offset, vec2(0.0), vec2(1.0)));
        vec4 right = texture(Sampler0, clamp(texCoord + offset, vec2(0.0), vec2(1.0)));
        left.rgb *= left.a;
        right.rgb *= right.a;
        pixelColor += (left + right) * weight(i);
    }
    fragColor = vec4(pixelColor.a > 0.0 ? pixelColor.rgb / pixelColor.a : vec3(0.0), pixelColor.a);
}
