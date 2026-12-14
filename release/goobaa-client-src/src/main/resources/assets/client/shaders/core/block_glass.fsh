#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:globals.glsl>

in vec4 vertexColor;
in vec2 faceUv;
in vec2 faceSize;
in vec3 viewPos;
in vec3 viewNormal;
in vec2 strength;
flat in vec2 style;
flat in float blurSurface;

uniform sampler2D Sampler0;

out vec4 fragColor;

// strength.x = mirror strength, strength.y = glow strength (packed in the vertex data)

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    float mirror = strength.x;
    float glowGain = strength.y;
    vec3 theme = vertexColor.rgb;
    // style.x = edge thickness (Block Outlines > Thickness), style.y = animation speed (0 = animation off)
    float thickness = style.x;
    float speed = style.y;
    float seconds = GameTime * 1200.0 * speed;

    // ---- neon edges and corners: distance to the face's border, in blocks
    float ex = min(faceUv.x, faceSize.x - faceUv.x);
    float ey = min(faceUv.y, faceSize.y - faceUv.y);
    float edge = max(min(ex, ey), 0.0);
    float aa = max(fwidth(edge), 1.0e-4);
    float coreWidth = 0.003 * thickness;
    float core = 1.0 - smoothstep(coreWidth, coreWidth + aa * 1.5, edge);
    float halo = exp(-edge * 68.0 / max(thickness, 0.5));
    float corner = exp(-length(vec2(ex, ey)) * 22.0 / max(thickness, 0.5));

    // ---- frosted mirror: the view reflected off the face into a soft studio (bright above, dark below, one
    // light strip), with a frosted grain so it reads blurry, plus a fresnel rim and a slow sheen sweeping across
    vec3 V = normalize(-viewPos);
    vec3 N = normalize(viewNormal);
    if (dot(N, V) < 0.0) N = -N;
    float ndv = clamp(dot(N, V), 0.0, 1.0);
    vec3 R = transpose(mat3(ModelViewMat)) * reflect(-V, N);
    float up = R.y;
    float across = R.x * 0.8 + R.z * 0.6;
    float env = mix(0.12, 1.0, smoothstep(-0.45, 0.65, up))
        + 0.7 * exp(-across * across * 9.0) * smoothstep(-0.1, 0.5, up);
    float fresnel = pow(1.0 - ndv, 3.0);
    float grain = hash(floor(faceUv * 96.0)) - 0.5;
    float sweep = fract((faceUv.x + faceUv.y) * 0.5 - seconds * 0.25);
    float sheen = speed > 0.0 ? exp(-pow(sweep - 0.5, 2.0) * 70.0) : 0.0;

    vec3 surface = mix(theme, vec3(1.0), 0.35) * env * 0.42 + vec3(1.0) * fresnel * 0.35 + theme * sheen * 0.25 + grain * 0.04;
    float surfaceAlpha = mirror * (0.10 + 0.22 * fresnel + 0.10 * env + 0.12 * sheen);
    if (blurSurface > 0.5) {
        // frosted glass: what's behind the box, blurred (12-tap golden spiral), lifted and lightly tinted, with the
        // fresnel rim and sheen on top
        vec2 screenUv = gl_FragCoord.xy / ScreenSize;
        vec2 px = (ScreenSize.y / 1080.0) * 9.0 / ScreenSize;
        // 18 taps on a golden spiral, turned by a different angle for every pixel (interleaved gradient noise) so no
        // stepped copies of the scene show through - a smooth, pure blur
        float spin = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) * 6.2831853;
        vec3 acc = vec3(0.0);
        float wsum = 0.0;
        for (int i = 0; i < 18; i++) {
            float r = sqrt((float(i) + 0.5) / 18.0);
            float a = float(i) * 2.3999632 + spin;
            float w = 1.0 - 0.5 * r;
            acc += texture(Sampler0, screenUv + vec2(cos(a), sin(a)) * r * px).rgb * w;
            wsum += w;
        }
        vec3 frosted = acc / wsum;
        // a grey blurred mirror: mostly desaturated, eased towards a mid grey so the middle isn't dark, barely tinted
        float lum = dot(frosted, vec3(0.299, 0.587, 0.114));
        frosted = mix(frosted, vec3(lum), 0.65);
        frosted = mix(frosted, vec3(0.5), 0.22) * 0.95 * mix(vec3(1.0), theme, 0.04);
        surface = frosted + vec3(1.0) * fresnel * 0.18 + vec3(1.0) * sheen * 0.08;
        surfaceAlpha = mirror * 0.95;
    }

    // ---- edges glow in the theme, corners flare towards white
    float pulse = speed > 0.0 ? 0.85 + 0.15 * sin(seconds * 2.4) : 1.0;
    vec3 glowColor = theme * (core * 1.3 + halo * 0.75) * pulse + mix(theme, vec3(1.0), 0.5) * corner * 0.9;
    float glowAlpha = clamp(core + halo * 0.55 + corner * 0.8, 0.0, 1.0) * glowGain;

    vec3 color = surface * (1.0 - glowAlpha) + glowColor;
    float alpha = clamp(surfaceAlpha + glowAlpha, 0.0, 1.0) * vertexColor.a;
    if (alpha <= 0.004) {
        discard;
    }
    fragColor = vec4(color, alpha);
}
