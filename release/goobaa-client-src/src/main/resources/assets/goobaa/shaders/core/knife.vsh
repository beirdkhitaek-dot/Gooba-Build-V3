#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out vec3 viewPos;
out vec3 viewNormal;
out vec3 modelPos;
out vec3 modelNormal;
out vec2 texCoord;
out vec4 vertexColor;
out vec4 surface;

void main() {
    vec4 p = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * p;
    viewPos = p.xyz;
    viewNormal = mat3(ModelViewMat) * Normal;
    modelPos = Position;
    modelNormal = Normal;
    texCoord = UV0;
    vertexColor = Color;
    // UV1 = (metal, roughness), UV2 = (occlusion, flags), all 0..255
    surface = vec4(UV1, UV2) / 255.0;
}
