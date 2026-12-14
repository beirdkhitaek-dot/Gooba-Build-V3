#version 150

in vec2 texCoord;
in vec4 fragColors[4];

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

out vec4 fragColor;

void main() {
    vec3 background = texture(Sampler0, texCoord).rgb;
    vec3 foreground = texture(Sampler1, texCoord).rgb;
    vec3 backgroundLinear = pow(max(background, vec3(0.0)), vec3(2.2));
    vec3 foregroundLinear = pow(max(foreground, vec3(0.0)), vec3(2.2));
    vec3 blended = mix(foregroundLinear, backgroundLinear, clamp(fragColors[0].a, 0.0, 1.0));
    fragColor = vec4(pow(blended, vec3(1.0 / 2.2)), 1.0);
}
