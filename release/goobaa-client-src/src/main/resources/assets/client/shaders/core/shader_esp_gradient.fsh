#version 150

layout(std140) uniform EspGradientData {
    vec4 baseColor;
    vec4 darkColor;
    vec4 screenSize;
};

uniform sampler2D Sampler0;
in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 coords = gl_FragCoord.xy / screenSize.xy;
    vec3 color = mix(baseColor.rgb, darkColor.rgb, coords.y);
    float noise = fract(sin(dot(coords, vec2(12.9898, 78.233))) * 43758.5453);
    color += mix(0.5 / 255.0, -0.5 / 255.0, noise);
    fragColor = vec4(color, texture(Sampler0, texCoord).a);
}
