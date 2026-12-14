#version 330
layout(std140) uniform AreaData { mat4 ViewProj; };
in vec3 Position;
in vec2 UV0;
in vec4 Color;
out vec2 texCoord;
out vec4 vertexColor;
void main() { gl_Position=ViewProj*vec4(Position,1.0);texCoord=UV0;vertexColor=Color; }
