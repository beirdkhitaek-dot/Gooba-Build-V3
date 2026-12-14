package ru.avdeeeeeva.utils.render.shader;

import com.mojang.blaze3d.shaders.ShaderType;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;

@Environment(EnvType.CLIENT)
public final class ShaderStore {
   private static final String ESP_VERTEX = "#version 150\n\nout vec2 texCoord;\n\nvoid main() {\n    vec2 positions[6] = vec2[](vec2(0.0, 0.0), vec2(1.0, 0.0), vec2(1.0, 1.0), vec2(0.0, 0.0), vec2(1.0, 1.0), vec2(0.0, 1.0));\n    texCoord = positions[gl_VertexID];\n    gl_Position = vec4(texCoord * 2.0 - 1.0, 0.0, 1.0);\n}\n";
   private static final String ESP_SHADOW_FRAGMENT = "#version 150\n\nlayout(std140) uniform EspShadowData {\n    vec4 texelDirection;\n    vec4 blurData;\n    vec4 kernel[16];\n};\n\nuniform sampler2D Sampler0;\nuniform sampler2D Sampler1;\nin vec2 texCoord;\nout vec4 fragColor;\n\nfloat weight(int index) {\n    return kernel[index / 4][index % 4];\n}\n\nvoid main() {\n    if (texelDirection.z == 0.0 && texture(Sampler1, texCoord).a > 0.0) discard;\n    vec4 pixelColor = texture(Sampler0, texCoord);\n    pixelColor.rgb *= pixelColor.a;\n    pixelColor *= weight(0);\n    for (int i = 1; i <= int(blurData.x); i++) {\n        vec2 offset = float(i) * texelDirection.xy * texelDirection.zw;\n        vec4 left = texture(Sampler0, clamp(texCoord - offset, vec2(0.0), vec2(1.0)));\n        vec4 right = texture(Sampler0, clamp(texCoord + offset, vec2(0.0), vec2(1.0)));\n        left.rgb *= left.a;\n        right.rgb *= right.a;\n        pixelColor += (left + right) * weight(i);\n    }\n    fragColor = vec4(pixelColor.a > 0.0 ? pixelColor.rgb / pixelColor.a : vec3(0.0), pixelColor.a);\n}\n";
   private static final String ESP_GRADIENT_FRAGMENT = "#version 150\n\nlayout(std140) uniform EspGradientData {\n    vec4 baseColor;\n    vec4 darkColor;\n    vec4 screenSize;\n};\n\nuniform sampler2D Sampler0;\nin vec2 texCoord;\nout vec4 fragColor;\n\nvoid main() {\n    vec2 coords = gl_FragCoord.xy / screenSize.xy;\n    vec3 color = mix(baseColor.rgb, darkColor.rgb, coords.y);\n    float noise = fract(sin(dot(coords, vec2(12.9898, 78.233))) * 43758.5453);\n    color += mix(0.5 / 255.0, -0.5 / 255.0, noise);\n    fragColor = vec4(color, texture(Sampler0, texCoord).a);\n}\n";
   private static final String NAMESPACE = "client";
   private static final String LAYER_FRAGMENT = "#version 150\n\nin vec2 texCoord;\nin vec4 fragColors[4];\n\nuniform sampler2D Sampler0;\nuniform sampler2D Sampler1;\n\nout vec4 fragColor;\n\nvoid main() {\n    vec3 background = texture(Sampler0, texCoord).rgb;\n    vec3 foreground = texture(Sampler1, texCoord).rgb;\n    vec3 backgroundLinear = pow(max(background, vec3(0.0)), vec3(2.2));\n    vec3 foregroundLinear = pow(max(foreground, vec3(0.0)), vec3(2.2));\n    vec3 blended = mix(foregroundLinear, backgroundLinear, clamp(fragColors[0].a, 0.0, 1.0));\n    fragColor = vec4(pow(blended, vec3(1.0 / 2.2)), 1.0);\n}\n";
   private static final String BLUR_VERTEX = "#version 150\n\nlayout(std140) uniform BlurData {\n    vec4 rect;\n    vec4 screen;\n    vec4 framebufferSize;\n    vec4 radii;\n    vec4 color;\n    vec4 glassData;\n    vec4 lightSweepData;\n};\n\nout vec2 fragCoord;\nout vec2 pixelCoord;\nout vec2 texCoord;\nout vec2 rectSize;\nout vec4 cornerRadii;\nout float guiScale;\nout float blurRadius;\nout vec2 texelSize;\nout vec4 tintColor;\nout vec2 resolution;\nout vec4 glass;\nout vec4 lightSweep;\n\nvoid main() {\n    vec2 positions[6] = vec2[](\n        vec2(0.0, 0.0),\n        vec2(1.0, 0.0),\n        vec2(1.0, 1.0),\n        vec2(0.0, 0.0),\n        vec2(1.0, 1.0),\n        vec2(0.0, 1.0)\n    );\n\n    vec2 pos = positions[gl_VertexID];\n    float edge = 1.0 / screen.z;\n    vec2 localPos = mix(vec2(-edge), rect.zw + vec2(edge), pos);\n    vec2 screenPos = rect.xy + localPos;\n    vec2 ndcPos = (screenPos / screen.xy) * 2.0 - 1.0;\n    ndcPos.y = -ndcPos.y;\n\n    gl_Position = vec4(ndcPos, 0.0, 1.0);\n    fragCoord = pos;\n    pixelCoord = localPos;\n    rectSize = rect.zw;\n    cornerRadii = radii;\n    guiScale = screen.z;\n    blurRadius = screen.w;\n    resolution = framebufferSize.xy;\n    texelSize = 1.0 / resolution;\n    tintColor = color;\n    glass = glassData;\n    lightSweep = lightSweepData;\n\n    vec2 fbPos = screenPos * guiScale;\n    texCoord = vec2(fbPos.x / resolution.x, 1.0 - (fbPos.y / resolution.y));\n}\n";
   private static final String BLUR_FRAGMENT = "#version 150\n\nin vec2 fragCoord;\nin vec2 pixelCoord;\nin vec2 texCoord;\nin vec2 rectSize;\nin vec4 cornerRadii;\nin float guiScale;\nin float blurRadius;\nin vec2 texelSize;\nin vec4 tintColor;\nin vec2 resolution;\nin vec4 glass;\nin vec4 lightSweep;\n\nout vec4 fragColor;\n\nuniform sampler2D Sampler0;\n\nfloat roundedBoxSDF(vec2 p, vec2 b, vec4 r) {\n    r.xy = p.x > 0.0 ? r.yz : r.xw;\n    r.x = p.y > 0.0 ? r.y : r.x;\n    vec2 q = abs(p) - b + r.x;\n    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r.x;\n}\n\nfloat gradientBeam(vec2 uv, float sweep) {\n    if (sweep < 0.0) return 0.0;\n    float axis = uv.x + (uv.y - 0.5) * 0.30;\n    float head = sweep * 1.5 - 0.25;\n    float band = smoothstep(0.13, 0.0, abs(axis - head));\n    float env = smoothstep(0.0, 0.12, sweep) * smoothstep(1.0, 0.85, sweep);\n    return band * env;\n}\n\nvoid main() {\n    vec2 halfSize = rectSize * 0.5;\n    vec2 center = pixelCoord - halfSize;\n    float maxRadius = min(halfSize.x, halfSize.y);\n    vec4 rRadii = min(cornerRadii, vec4(maxRadius));\n    float dist = roundedBoxSDF(center, halfSize, rRadii);\n    float pixelWidth = fwidth(dist);\n    float smoothing = max(pixelWidth, 0.5 / guiScale);\n    float alpha = 1.0 - smoothstep(-smoothing, smoothing, dist);\n\n    if (alpha < 0.01) discard;\n\n    float beamAmount = gradientBeam(fragCoord, lightSweep.x);\n    float globalAlpha = clamp(blurRadius, 0.0, 1.0);\n    if (lightSweep.z > 0.5) {\n        float sweepAlpha = alpha * globalAlpha * clamp(beamAmount, 0.0, 1.0) * lightSweep.y;\n        if (sweepAlpha < 0.001) discard;\n        fragColor = vec4(1.0, 1.0, 1.0, sweepAlpha);\n        return;\n    }\n\n    vec2 glassCoord = texCoord;\n    if (glass.x > 0.0) {\n        float maxNorm = max(1.0, min(halfSize.x, halfSize.y));\n        float distToEdge = abs(dist);\n        float edgeGradient = 1.0 - clamp(distToEdge / maxNorm, 0.0, 1.0);\n        float fresnelPower = max(1.0, glass.y);\n        float fresnel = clamp(pow(edgeGradient, fresnelPower), 0.0, 1.0);\n        vec2 grad = vec2(dFdx(dist), dFdy(dist));\n        float gmag = length(grad);\n        vec2 normal = gmag > 1e-5 ? grad / gmag : vec2(0.0, 1.0);\n        glassCoord = texCoord - normal * fresnel * glass.x * texelSize;\n    }\n\n    vec4 blurred = texture(Sampler0, clamp(glassCoord, vec2(0.0), vec2(1.0)));\n    float tintMix = lightSweep.w >= 0.0 ? clamp(lightSweep.w, 0.0, 1.0) : tintColor.a;\n    vec3 finalColor = mix(blurred.rgb, tintColor.rgb, tintMix);\n    finalColor = mix(finalColor, vec3(1.0), clamp(beamAmount, 0.0, 1.0) * lightSweep.y);\n    float surfaceAlpha = lightSweep.w >= 0.0\n            ? mix(1.0, tintColor.a, tintMix) * tintColor.a : 1.0;\n    fragColor = vec4(finalColor, alpha * globalAlpha * surfaceAlpha);\n}\n";
   private static final String RECT_ONETAP_FRAGMENT = "#version 150\n\nin vec2 fragCoord;\nin vec2 pixelCoord;\nin vec2 rectSize;\nin vec4 cornerRadii;\nin vec4 fragColors[9];\nin float guiScale;\nin float innerBlur;\nin float glowSize;\nin float glowStrength;\nin float glowSoftness;\nin vec4 glow;\n\nout vec4 fragColor;\n\nfloat rdist(vec2 pos, vec2 size, vec4 radius) {\n    radius.xy = pos.x > 0.0 ? radius.xy : radius.wz;\n    radius.x = pos.y > 0.0 ? radius.x : radius.y;\n    vec2 value = abs(pos) - size + radius.x;\n    return min(max(value.x, value.y), 0.0) + length(max(value, 0.0)) - radius.x;\n}\n\nfloat ralpha(vec2 size, vec2 coord, vec4 radius) {\n    vec2 center = size * 0.5;\n    float dist = rdist(center - coord * size, center - 1.0, radius);\n    return 1.0 - smoothstep(0.0, 1.0, dist);\n}\n\nvec4 gradientColor(vec2 uv) {\n    float x = clamp(uv.x, 0.0, 1.0);\n    float y = clamp(uv.y, 0.0, 1.0);\n    if (x >= y) {\n        return fragColors[0] * (1.0 - x) + fragColors[2] * (x - y) + fragColors[8] * y;\n    }\n    return fragColors[0] * (1.0 - y) + fragColors[8] * x + fragColors[6] * (y - x);\n}\n\nvoid main() {\n    vec4 radius = vec4(cornerRadii.x, cornerRadii.w, cornerRadii.z, cornerRadii.y);\n    float alpha = ralpha(rectSize, fragCoord, radius);\n    vec4 color = gradientColor(fragCoord);\n    if (glowSize > 0.0 && glowStrength > 0.0) {\n        vec2 center = rectSize * 0.5;\n        float dist = rdist(center - fragCoord * rectSize, center - 1.0, radius);\n        float outside = max(dist, 0.0);\n        float fade = 1.0 - smoothstep(0.0, glowSize * max(glowSoftness, 0.05), outside);\n        float edge = smoothstep(0.0, 1.0, dist);\n        float glowAlpha = fade * edge * glow.a * glowStrength;\n        if (glowAlpha == 0.0) discard;\n        fragColor = vec4(glow.rgb, glowAlpha);\n        return;\n    }\n    color.a *= alpha;\n    if (color.a == 0.0) discard;\n    fragColor = color;\n}\n";
   private static final String TEXTURE_ONETAP_FRAGMENT = "#version 150\n\nin vec2 fragCoord;\nin vec2 pixelCoord;\nin vec2 texCoord;\nin vec2 rectSize;\nin vec4 cornerRadii;\nin vec4 fragColors[4];\nin float fragSmoothness;\nin float guiScale;\n\nout vec4 fragColor;\n\nuniform sampler2D Sampler0;\n\nfloat rdistTexture(vec2 pos, vec2 size, vec4 radius) {\n    radius.xy = pos.x > 0.0 ? radius.xy : radius.wz;\n    radius.x = pos.y > 0.0 ? radius.x : radius.y;\n    vec2 value = abs(pos) - size + radius.x;\n    return min(max(value.x, value.y), 0.0) + length(max(value, 0.0)) - radius.x;\n}\n\nfloat ralphaTexture(vec2 size, vec2 coord, vec4 radius, float smoothness) {\n    vec2 center = size * 0.5;\n    float dist = rdistTexture(center - coord * size, center - 1.0, radius);\n    return 1.0 - smoothstep(1.0 - smoothness, 1.0, dist);\n}\n\nvec4 textureTint(vec2 uv) {\n    float x = clamp(uv.x, 0.0, 1.0);\n    float y = clamp(uv.y, 0.0, 1.0);\n    if (x >= y) {\n        return fragColors[0] * (1.0 - x) + fragColors[3] * (x - y) + fragColors[2] * y;\n    }\n    return fragColors[0] * (1.0 - y) + fragColors[2] * x + fragColors[1] * (y - x);\n}\n\nvoid main() {\n    vec4 radius = vec4(cornerRadii.x, cornerRadii.w, cornerRadii.z, cornerRadii.y);\n    float alpha = ralphaTexture(rectSize, fragCoord, radius, fragSmoothness);\n    vec4 color = vec4(1.0, 1.0, 1.0, alpha) * texture(Sampler0, texCoord) * textureTint(fragCoord);\n    if (color.a == 0.0) discard;\n    fragColor = color;\n}\n";
   private static final String TEXTURE_ANTIALIASED_FRAGMENT = "#version 150\n\nin vec2 fragCoord;\nin vec2 pixelCoord;\nin vec2 texCoord;\nin vec2 rectSize;\nin vec4 cornerRadii;\nin vec4 fragColors[4];\nin float fragSmoothness;\nin float guiScale;\n\nout vec4 fragColor;\n\nuniform sampler2D Sampler0;\n\nfloat roundedDistance(vec2 position, vec2 halfSize, vec4 radius) {\n    radius.xy = position.x > 0.0 ? radius.xy : radius.wz;\n    radius.x = position.y > 0.0 ? radius.x : radius.y;\n    vec2 distance = abs(position) - halfSize + radius.x;\n    return min(max(distance.x, distance.y), 0.0) + length(max(distance, 0.0)) - radius.x;\n}\n\nvec4 textureTint(vec2 uv) {\n    float x = clamp(uv.x, 0.0, 1.0);\n    float y = clamp(uv.y, 0.0, 1.0);\n    if (x >= y) {\n        return fragColors[0] * (1.0 - x) + fragColors[3] * (x - y) + fragColors[2] * y;\n    }\n    return fragColors[0] * (1.0 - y) + fragColors[2] * x + fragColors[1] * (y - x);\n}\n\nvec4 sampleAntialiased(vec2 uv) {\n    vec2 dx = dFdx(uv);\n    vec2 dy = dFdy(uv);\n    vec4 sum = vec4(0.0);\n    for (int row = 0; row < 4; row++) {\n        for (int column = 0; column < 4; column++) {\n            float ox = (float(column) - 1.5) * 0.25;\n            float oy = (float(row) - 1.5) * 0.25;\n            vec4 tap = texture(Sampler0, uv + dx * ox + dy * oy);\n            sum.rgb += tap.rgb * tap.a;\n            sum.a += tap.a;\n        }\n    }\n    float alpha = sum.a * 0.0625;\n    vec3 rgb = sum.a > 0.0001 ? sum.rgb / sum.a : vec3(0.0);\n    return vec4(rgb, alpha);\n}\n\nvoid main() {\n    vec4 color = sampleAntialiased(texCoord) * textureTint(fragCoord);\n    if (any(greaterThan(cornerRadii, vec4(0.0)))) {\n        vec2 halfSize = rectSize * 0.5;\n        vec4 radius = min(vec4(cornerRadii.x, cornerRadii.w, cornerRadii.z, cornerRadii.y), vec4(min(halfSize.x, halfSize.y)));\n        float distance = roundedDistance(halfSize - pixelCoord, halfSize, radius);\n        float smoothing = max(fwidth(distance), 1.0 / max(guiScale, 1.0)) * max(fragSmoothness, 1.0);\n        color.a *= 1.0 - smoothstep(-smoothing * 0.5, smoothing * 0.5, distance);\n    }\n    if (color.a <= 0.001) discard;\n    fragColor = color;\n}\n";
   private static final String INCLUDE_DIR = "shaders/include/";
   private static final String COLOR_GRADE_FRAGMENT = "#version 150\n\nlayout(std140) uniform ColorGradeData {\n    vec4 grade;\n    vec4 extra;\n};\n\nuniform sampler2D Sampler0;\nin vec2 texCoord;\nout vec4 fragColor;\n\nfloat luma(vec3 c) {\n    return dot(c, vec3(0.2126, 0.7152, 0.0722));\n}\n\nvoid main() {\n    vec3 c = texture(Sampler0, texCoord).rgb;\n    // brightness\n    c *= 1.0 + grade.w * 0.6;\n    // contrast around mid grey\n    c = (c - 0.5) * max(0.0, 1.0 + grade.z) + 0.5;\n    // saturation\n    float l = luma(c);\n    c = mix(vec3(l), c, max(0.0, 1.0 + grade.x));\n    // vibrance: boosts dull colours more than already-saturated ones\n    float mx = max(c.r, max(c.g, c.b));\n    float mn = min(c.r, min(c.g, c.b));\n    float sat = mx - mn;\n    l = luma(c);\n    c = mix(vec3(l), c, max(0.0, 1.0 + grade.y * (1.0 - sat) * 1.5));\n    // warmth: warmer = more red/yellow, cooler = more blue\n    c += vec3(0.08, 0.02, -0.08) * extra.x;\n    // vignette\n    vec2 d = (texCoord - 0.5) * vec2(extra.z, 1.0);\n    float r = length(d) / length(vec2(extra.z, 1.0) * 0.5);\n    c *= 1.0 - extra.y * smoothstep(0.35, 1.05, r) * 0.85;\n    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);\n}\n";

   private ShaderStore() {
   }

   public static String getSource(Identifier id, ShaderType type) {
      if (id != null && "client".equals(id.getNamespace())) {
         String ext = type == ShaderType.VERTEX ? "vsh" : "fsh";
         String key = id.getPath() + "|" + ext;
         if ("core/shader_esp_glow|vsh".equals(key)) {
            return "#version 150\n\nout vec2 texCoord;\n\nvoid main() {\n    vec2 positions[6] = vec2[](vec2(0.0, 0.0), vec2(1.0, 0.0), vec2(1.0, 1.0), vec2(0.0, 0.0), vec2(1.0, 1.0), vec2(0.0, 1.0));\n    texCoord = positions[gl_VertexID];\n    gl_Position = vec4(texCoord * 2.0 - 1.0, 0.0, 1.0);\n}\n";
         } else if ("core/shader_esp_shadow|fsh".equals(key)) {
            return "#version 150\n\nlayout(std140) uniform EspShadowData {\n    vec4 texelDirection;\n    vec4 blurData;\n    vec4 kernel[16];\n};\n\nuniform sampler2D Sampler0;\nuniform sampler2D Sampler1;\nin vec2 texCoord;\nout vec4 fragColor;\n\nfloat weight(int index) {\n    return kernel[index / 4][index % 4];\n}\n\nvoid main() {\n    if (texelDirection.z == 0.0 && texture(Sampler1, texCoord).a > 0.0) discard;\n    vec4 pixelColor = texture(Sampler0, texCoord);\n    pixelColor.rgb *= pixelColor.a;\n    pixelColor *= weight(0);\n    for (int i = 1; i <= int(blurData.x); i++) {\n        vec2 offset = float(i) * texelDirection.xy * texelDirection.zw;\n        vec4 left = texture(Sampler0, clamp(texCoord - offset, vec2(0.0), vec2(1.0)));\n        vec4 right = texture(Sampler0, clamp(texCoord + offset, vec2(0.0), vec2(1.0)));\n        left.rgb *= left.a;\n        right.rgb *= right.a;\n        pixelColor += (left + right) * weight(i);\n    }\n    fragColor = vec4(pixelColor.a > 0.0 ? pixelColor.rgb / pixelColor.a : vec3(0.0), pixelColor.a);\n}\n";
         } else if ("core/shader_esp_gradient|fsh".equals(key)) {
            return "#version 150\n\nlayout(std140) uniform EspGradientData {\n    vec4 baseColor;\n    vec4 darkColor;\n    vec4 screenSize;\n};\n\nuniform sampler2D Sampler0;\nin vec2 texCoord;\nout vec4 fragColor;\n\nvoid main() {\n    vec2 coords = gl_FragCoord.xy / screenSize.xy;\n    vec3 color = mix(baseColor.rgb, darkColor.rgb, coords.y);\n    float noise = fract(sin(dot(coords, vec2(12.9898, 78.233))) * 43758.5453);\n    color += mix(0.5 / 255.0, -0.5 / 255.0, noise);\n    fragColor = vec4(color, texture(Sampler0, texCoord).a);\n}\n";
         } else if ("core/blur|vsh".equals(key)) {
            return "#version 150\n\nlayout(std140) uniform BlurData {\n    vec4 rect;\n    vec4 screen;\n    vec4 framebufferSize;\n    vec4 radii;\n    vec4 color;\n    vec4 glassData;\n    vec4 lightSweepData;\n};\n\nout vec2 fragCoord;\nout vec2 pixelCoord;\nout vec2 texCoord;\nout vec2 rectSize;\nout vec4 cornerRadii;\nout float guiScale;\nout float blurRadius;\nout vec2 texelSize;\nout vec4 tintColor;\nout vec2 resolution;\nout vec4 glass;\nout vec4 lightSweep;\n\nvoid main() {\n    vec2 positions[6] = vec2[](\n        vec2(0.0, 0.0),\n        vec2(1.0, 0.0),\n        vec2(1.0, 1.0),\n        vec2(0.0, 0.0),\n        vec2(1.0, 1.0),\n        vec2(0.0, 1.0)\n    );\n\n    vec2 pos = positions[gl_VertexID];\n    float edge = 1.0 / screen.z;\n    vec2 localPos = mix(vec2(-edge), rect.zw + vec2(edge), pos);\n    vec2 screenPos = rect.xy + localPos;\n    vec2 ndcPos = (screenPos / screen.xy) * 2.0 - 1.0;\n    ndcPos.y = -ndcPos.y;\n\n    gl_Position = vec4(ndcPos, 0.0, 1.0);\n    fragCoord = pos;\n    pixelCoord = localPos;\n    rectSize = rect.zw;\n    cornerRadii = radii;\n    guiScale = screen.z;\n    blurRadius = screen.w;\n    resolution = framebufferSize.xy;\n    texelSize = 1.0 / resolution;\n    tintColor = color;\n    glass = glassData;\n    lightSweep = lightSweepData;\n\n    vec2 fbPos = screenPos * guiScale;\n    texCoord = vec2(fbPos.x / resolution.x, 1.0 - (fbPos.y / resolution.y));\n}\n";
         } else if ("core/blur|fsh".equals(key)) {
            return "#version 150\n\nin vec2 fragCoord;\nin vec2 pixelCoord;\nin vec2 texCoord;\nin vec2 rectSize;\nin vec4 cornerRadii;\nin float guiScale;\nin float blurRadius;\nin vec2 texelSize;\nin vec4 tintColor;\nin vec2 resolution;\nin vec4 glass;\nin vec4 lightSweep;\n\nout vec4 fragColor;\n\nuniform sampler2D Sampler0;\n\nfloat roundedBoxSDF(vec2 p, vec2 b, vec4 r) {\n    r.xy = p.x > 0.0 ? r.yz : r.xw;\n    r.x = p.y > 0.0 ? r.y : r.x;\n    vec2 q = abs(p) - b + r.x;\n    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r.x;\n}\n\nfloat gradientBeam(vec2 uv, float sweep) {\n    if (sweep < 0.0) return 0.0;\n    float axis = uv.x + (uv.y - 0.5) * 0.30;\n    float head = sweep * 1.5 - 0.25;\n    float band = smoothstep(0.13, 0.0, abs(axis - head));\n    float env = smoothstep(0.0, 0.12, sweep) * smoothstep(1.0, 0.85, sweep);\n    return band * env;\n}\n\nvoid main() {\n    vec2 halfSize = rectSize * 0.5;\n    vec2 center = pixelCoord - halfSize;\n    float maxRadius = min(halfSize.x, halfSize.y);\n    vec4 rRadii = min(cornerRadii, vec4(maxRadius));\n    float dist = roundedBoxSDF(center, halfSize, rRadii);\n    float pixelWidth = fwidth(dist);\n    float smoothing = max(pixelWidth, 0.5 / guiScale);\n    float alpha = 1.0 - smoothstep(-smoothing, smoothing, dist);\n\n    if (alpha < 0.01) discard;\n\n    float beamAmount = gradientBeam(fragCoord, lightSweep.x);\n    float globalAlpha = clamp(blurRadius, 0.0, 1.0);\n    if (lightSweep.z > 0.5) {\n        float sweepAlpha = alpha * globalAlpha * clamp(beamAmount, 0.0, 1.0) * lightSweep.y;\n        if (sweepAlpha < 0.001) discard;\n        fragColor = vec4(1.0, 1.0, 1.0, sweepAlpha);\n        return;\n    }\n\n    vec2 glassCoord = texCoord;\n    if (glass.x > 0.0) {\n        float maxNorm = max(1.0, min(halfSize.x, halfSize.y));\n        float distToEdge = abs(dist);\n        float edgeGradient = 1.0 - clamp(distToEdge / maxNorm, 0.0, 1.0);\n        float fresnelPower = max(1.0, glass.y);\n        float fresnel = clamp(pow(edgeGradient, fresnelPower), 0.0, 1.0);\n        vec2 grad = vec2(dFdx(dist), dFdy(dist));\n        float gmag = length(grad);\n        vec2 normal = gmag > 1e-5 ? grad / gmag : vec2(0.0, 1.0);\n        glassCoord = texCoord - normal * fresnel * glass.x * texelSize;\n    }\n\n    vec4 blurred = texture(Sampler0, clamp(glassCoord, vec2(0.0), vec2(1.0)));\n    float tintMix = lightSweep.w >= 0.0 ? clamp(lightSweep.w, 0.0, 1.0) : tintColor.a;\n    vec3 finalColor = mix(blurred.rgb, tintColor.rgb, tintMix);\n    finalColor = mix(finalColor, vec3(1.0), clamp(beamAmount, 0.0, 1.0) * lightSweep.y);\n    float surfaceAlpha = lightSweep.w >= 0.0\n            ? mix(1.0, tintColor.a, tintMix) * tintColor.a : 1.0;\n    fragColor = vec4(finalColor, alpha * globalAlpha * surfaceAlpha);\n}\n";
         } else if ("core/rect_onetap|fsh".equals(key)) {
            return "#version 150\n\nin vec2 fragCoord;\nin vec2 pixelCoord;\nin vec2 rectSize;\nin vec4 cornerRadii;\nin vec4 fragColors[9];\nin float guiScale;\nin float innerBlur;\nin float glowSize;\nin float glowStrength;\nin float glowSoftness;\nin vec4 glow;\n\nout vec4 fragColor;\n\nfloat rdist(vec2 pos, vec2 size, vec4 radius) {\n    radius.xy = pos.x > 0.0 ? radius.xy : radius.wz;\n    radius.x = pos.y > 0.0 ? radius.x : radius.y;\n    vec2 value = abs(pos) - size + radius.x;\n    return min(max(value.x, value.y), 0.0) + length(max(value, 0.0)) - radius.x;\n}\n\nfloat ralpha(vec2 size, vec2 coord, vec4 radius) {\n    vec2 center = size * 0.5;\n    float dist = rdist(center - coord * size, center - 1.0, radius);\n    return 1.0 - smoothstep(0.0, 1.0, dist);\n}\n\nvec4 gradientColor(vec2 uv) {\n    float x = clamp(uv.x, 0.0, 1.0);\n    float y = clamp(uv.y, 0.0, 1.0);\n    if (x >= y) {\n        return fragColors[0] * (1.0 - x) + fragColors[2] * (x - y) + fragColors[8] * y;\n    }\n    return fragColors[0] * (1.0 - y) + fragColors[8] * x + fragColors[6] * (y - x);\n}\n\nvoid main() {\n    vec4 radius = vec4(cornerRadii.x, cornerRadii.w, cornerRadii.z, cornerRadii.y);\n    float alpha = ralpha(rectSize, fragCoord, radius);\n    vec4 color = gradientColor(fragCoord);\n    if (glowSize > 0.0 && glowStrength > 0.0) {\n        vec2 center = rectSize * 0.5;\n        float dist = rdist(center - fragCoord * rectSize, center - 1.0, radius);\n        float outside = max(dist, 0.0);\n        float fade = 1.0 - smoothstep(0.0, glowSize * max(glowSoftness, 0.05), outside);\n        float edge = smoothstep(0.0, 1.0, dist);\n        float glowAlpha = fade * edge * glow.a * glowStrength;\n        if (glowAlpha == 0.0) discard;\n        fragColor = vec4(glow.rgb, glowAlpha);\n        return;\n    }\n    color.a *= alpha;\n    if (color.a == 0.0) discard;\n    fragColor = color;\n}\n";
         } else if ("core/texture_onetap|fsh".equals(key)) {
            return "#version 150\n\nin vec2 fragCoord;\nin vec2 pixelCoord;\nin vec2 texCoord;\nin vec2 rectSize;\nin vec4 cornerRadii;\nin vec4 fragColors[4];\nin float fragSmoothness;\nin float guiScale;\n\nout vec4 fragColor;\n\nuniform sampler2D Sampler0;\n\nfloat rdistTexture(vec2 pos, vec2 size, vec4 radius) {\n    radius.xy = pos.x > 0.0 ? radius.xy : radius.wz;\n    radius.x = pos.y > 0.0 ? radius.x : radius.y;\n    vec2 value = abs(pos) - size + radius.x;\n    return min(max(value.x, value.y), 0.0) + length(max(value, 0.0)) - radius.x;\n}\n\nfloat ralphaTexture(vec2 size, vec2 coord, vec4 radius, float smoothness) {\n    vec2 center = size * 0.5;\n    float dist = rdistTexture(center - coord * size, center - 1.0, radius);\n    return 1.0 - smoothstep(1.0 - smoothness, 1.0, dist);\n}\n\nvec4 textureTint(vec2 uv) {\n    float x = clamp(uv.x, 0.0, 1.0);\n    float y = clamp(uv.y, 0.0, 1.0);\n    if (x >= y) {\n        return fragColors[0] * (1.0 - x) + fragColors[3] * (x - y) + fragColors[2] * y;\n    }\n    return fragColors[0] * (1.0 - y) + fragColors[2] * x + fragColors[1] * (y - x);\n}\n\nvoid main() {\n    vec4 radius = vec4(cornerRadii.x, cornerRadii.w, cornerRadii.z, cornerRadii.y);\n    float alpha = ralphaTexture(rectSize, fragCoord, radius, fragSmoothness);\n    vec4 color = vec4(1.0, 1.0, 1.0, alpha) * texture(Sampler0, texCoord) * textureTint(fragCoord);\n    if (color.a == 0.0) discard;\n    fragColor = color;\n}\n";
         } else if ("core/color_grade|vsh".equals(key)) {
            return "#version 150\n\nout vec2 texCoord;\n\nvoid main() {\n    vec2 positions[6] = vec2[](vec2(0.0, 0.0), vec2(1.0, 0.0), vec2(1.0, 1.0), vec2(0.0, 0.0), vec2(1.0, 1.0), vec2(0.0, 1.0));\n    texCoord = positions[gl_VertexID];\n    gl_Position = vec4(texCoord * 2.0 - 1.0, 0.0, 1.0);\n}\n";
         } else if ("core/color_grade|fsh".equals(key)) {
            return "#version 150\n\nlayout(std140) uniform ColorGradeData {\n    vec4 grade;\n    vec4 extra;\n};\n\nuniform sampler2D Sampler0;\nin vec2 texCoord;\nout vec4 fragColor;\n\nfloat luma(vec3 c) {\n    return dot(c, vec3(0.2126, 0.7152, 0.0722));\n}\n\nvoid main() {\n    vec3 c = texture(Sampler0, texCoord).rgb;\n    // brightness\n    c *= 1.0 + grade.w * 0.6;\n    // contrast around mid grey\n    c = (c - 0.5) * max(0.0, 1.0 + grade.z) + 0.5;\n    // saturation\n    float l = luma(c);\n    c = mix(vec3(l), c, max(0.0, 1.0 + grade.x));\n    // vibrance: boosts dull colours more than already-saturated ones\n    float mx = max(c.r, max(c.g, c.b));\n    float mn = min(c.r, min(c.g, c.b));\n    float sat = mx - mn;\n    l = luma(c);\n    c = mix(vec3(l), c, max(0.0, 1.0 + grade.y * (1.0 - sat) * 1.5));\n    // warmth: warmer = more red/yellow, cooler = more blue\n    c += vec3(0.08, 0.02, -0.08) * extra.x;\n    // vignette\n    vec2 d = (texCoord - 0.5) * vec2(extra.z, 1.0);\n    float r = length(d) / length(vec2(extra.z, 1.0) * 0.5);\n    c *= 1.0 - extra.y * smoothstep(0.35, 1.05, r) * 0.85;\n    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);\n}\n";
         } else if ("core/layer_blend|fsh".equals(key)) {
            return "#version 150\n\nin vec2 texCoord;\nin vec4 fragColors[4];\n\nuniform sampler2D Sampler0;\nuniform sampler2D Sampler1;\n\nout vec4 fragColor;\n\nvoid main() {\n    vec3 background = texture(Sampler0, texCoord).rgb;\n    vec3 foreground = texture(Sampler1, texCoord).rgb;\n    vec3 backgroundLinear = pow(max(background, vec3(0.0)), vec3(2.2));\n    vec3 foregroundLinear = pow(max(foreground, vec3(0.0)), vec3(2.2));\n    vec3 blended = mix(foregroundLinear, backgroundLinear, clamp(fragColors[0].a, 0.0, 1.0));\n    fragColor = vec4(pow(blended, vec3(1.0 / 2.2)), 1.0);\n}\n";
         } else if ("core/texture_antialiased|fsh".equals(key)) {
            return "#version 150\n\nin vec2 fragCoord;\nin vec2 pixelCoord;\nin vec2 texCoord;\nin vec2 rectSize;\nin vec4 cornerRadii;\nin vec4 fragColors[4];\nin float fragSmoothness;\nin float guiScale;\n\nout vec4 fragColor;\n\nuniform sampler2D Sampler0;\n\nfloat roundedDistance(vec2 position, vec2 halfSize, vec4 radius) {\n    radius.xy = position.x > 0.0 ? radius.xy : radius.wz;\n    radius.x = position.y > 0.0 ? radius.x : radius.y;\n    vec2 distance = abs(position) - halfSize + radius.x;\n    return min(max(distance.x, distance.y), 0.0) + length(max(distance, 0.0)) - radius.x;\n}\n\nvec4 textureTint(vec2 uv) {\n    float x = clamp(uv.x, 0.0, 1.0);\n    float y = clamp(uv.y, 0.0, 1.0);\n    if (x >= y) {\n        return fragColors[0] * (1.0 - x) + fragColors[3] * (x - y) + fragColors[2] * y;\n    }\n    return fragColors[0] * (1.0 - y) + fragColors[2] * x + fragColors[1] * (y - x);\n}\n\nvec4 sampleAntialiased(vec2 uv) {\n    vec2 dx = dFdx(uv);\n    vec2 dy = dFdy(uv);\n    vec4 sum = vec4(0.0);\n    for (int row = 0; row < 4; row++) {\n        for (int column = 0; column < 4; column++) {\n            float ox = (float(column) - 1.5) * 0.25;\n            float oy = (float(row) - 1.5) * 0.25;\n            vec4 tap = texture(Sampler0, uv + dx * ox + dy * oy);\n            sum.rgb += tap.rgb * tap.a;\n            sum.a += tap.a;\n        }\n    }\n    float alpha = sum.a * 0.0625;\n    vec3 rgb = sum.a > 0.0001 ? sum.rgb / sum.a : vec3(0.0);\n    return vec4(rgb, alpha);\n}\n\nvoid main() {\n    vec4 color = sampleAntialiased(texCoord) * textureTint(fragCoord);\n    if (any(greaterThan(cornerRadii, vec4(0.0)))) {\n        vec2 halfSize = rectSize * 0.5;\n        vec4 radius = min(vec4(cornerRadii.x, cornerRadii.w, cornerRadii.z, cornerRadii.y), vec4(min(halfSize.x, halfSize.y)));\n        float distance = roundedDistance(halfSize - pixelCoord, halfSize, radius);\n        float smoothing = max(fwidth(distance), 1.0 / max(guiScale, 1.0)) * max(fragSmoothness, 1.0);\n        color.a *= 1.0 - smoothstep(-smoothing * 0.5, smoothing * 0.5, distance);\n    }\n    if (color.a <= 0.001) discard;\n    fragColor = color;\n}\n";
         } else {
            String enc = ShaderData.SOURCES.get(key);
            if (enc == null) {
               return null;
            } else {
               String raw = enc;
               Identifier owner = Identifier.of(id.getNamespace(), "shaders/" + id.getPath() + "." + ext);
               String resolved = resolveImports(raw, owner, new HashSet<>());
               return dedupeVersion(resolved);
            }
         }
      } else {
         return null;
      }
   }

   private static String dedupeVersion(String source) {
      StringBuilder out = new StringBuilder(source.length());
      boolean versionSeen = false;

      for (String line : source.split("\n", -1)) {
         if (line.trim().startsWith("#version")) {
            if (versionSeen) {
               continue;
            }

            versionSeen = true;
         }

         out.append(line).append('\n');
      }

      return out.toString();
   }

   private static String resolveImports(String source, Identifier owner, Set<String> seen) {
      StringBuilder out = new StringBuilder(source.length() + 256);

      for (String line : source.split("\n", -1)) {
         String trimmed = line.trim();
         if (trimmed.startsWith("#moj_import")) {
            Identifier inc = parseImport(trimmed, owner);
            if (inc != null) {
               if (seen.add(inc.toString())) {
                  String incSrc = readResource(inc);
                  if (incSrc != null) {
                     out.append(resolveImports(incSrc, inc, seen));
                     if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') {
                        out.append('\n');
                     }
                  }
               }
               continue;
            }
         }

         out.append(line).append('\n');
      }

      return out.toString();
   }

   private static Identifier parseImport(String line, Identifier owner) {
      int lt = line.indexOf(60);
      int gt = line.indexOf(62);
      if (lt >= 0 && gt > lt) {
         String ref = line.substring(lt + 1, gt).trim();
         Identifier id = Identifier.of(ref);
         return Identifier.of(id.getNamespace(), "shaders/include/" + id.getPath());
      } else {
         int q1 = line.indexOf(34);
         int q2 = line.lastIndexOf(34);
         if (q1 >= 0 && q2 > q1) {
            String ref = line.substring(q1 + 1, q2).trim();
            String ownerPath = owner.getPath();
            int slash = ownerPath.lastIndexOf(47);
            String dir = slash >= 0 ? ownerPath.substring(0, slash + 1) : "";
            return Identifier.of(owner.getNamespace(), dir + ref);
         } else {
            return null;
         }
      }
   }

   private static String readResource(Identifier id) {
      try {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc == null) {
            return null;
         } else {
            ResourceManager rm = mc.getResourceManager();
            if (rm == null) {
               return null;
            } else {
               Optional<Resource> res = rm.getResource(id);
               if (res.isEmpty()) {
                  return null;
               } else {
                  String var5;
                  try (InputStream in = res.get().getInputStream()) {
                     var5 = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                  }

                  return var5;
               }
            }
         }
      } catch (Exception var91) {
         return null;
      }
   }
}
