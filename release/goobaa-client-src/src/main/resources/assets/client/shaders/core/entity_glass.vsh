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
flat out int kind;

void main() {
    vec4 view = ModelViewMat * vec4(Position, 1.0);
    viewPos = view.xyz;
    viewNormal = mat3(ModelViewMat) * Normal;
    // Color = tint (rgb) and how much the light sweep is on this spot (a)
    vertexColor = Color;
    // UV0 = position on the face in blocks; UV2 = face size in thousandths of a block (low 12 bits) and the frost /
    // edge strength levels 0-7 (bits 12-14)
    faceUv = UV0;
    faceSize = vec2(UV2 & 4095) / 1000.0;
    strength = vec2((UV2 >> 12) & 7) / 7.0;
    // bit 15 of each: what this face is (0 = a glass body, 1 = armour from outside, 2 = the inside of armour's far wall)
    kind = ((UV2.x >> 15) & 1) | (((UV2.y >> 15) & 1) << 1);
    gl_Position = ProjMat * view;
}
