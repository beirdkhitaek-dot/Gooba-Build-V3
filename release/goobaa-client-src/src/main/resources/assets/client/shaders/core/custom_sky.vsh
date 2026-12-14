#version 330

in vec3 Position;

out vec2 ndcPos;

void main() {
    ndcPos = Position.xy;
    gl_Position = vec4(Position.xy, 0.0, 1.0);
}
