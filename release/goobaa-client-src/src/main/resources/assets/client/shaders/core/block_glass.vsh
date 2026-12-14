#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

out vec4 vertexColor;
out vec2 faceUv;
out vec2 faceSize;
out vec3 viewPos;
out vec3 viewNormal;
out vec2 strength;
flat out vec2 style;
flat out float blurSurface;

void main() {
    vec4 view = ModelViewMat * vec4(Position, 1.0);
    viewPos = view.xyz;
    viewNormal = mat3(ModelViewMat) * Normal;
    vertexColor = Color;
    // UV0 = position on the face in blocks; UV2 = face size in thousandths of a block (low 12 bits) and the mirror /
    // glow strength levels 0-7 (bits 12-14)
    // whole multiples of 8 on UV0 carry the edge thickness (x, half steps) and animation speed (y, quarter steps)
    vec2 levels = floor(UV0 / 8.0 + 0.001);
    style = vec2(levels.x * 0.5, mod(levels.y, 16.0) * 0.25);
    blurSurface = levels.y >= 16.0 ? 1.0 : 0.0;
    faceUv = UV0 - levels * 8.0;
    faceSize = vec2(UV2 & 4095) / 1000.0;
    strength = vec2((UV2 >> 12) & 7) / 7.0;
    gl_Position = ProjMat * view;
}
