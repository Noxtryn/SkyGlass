#version 330
#extension GL_ARB_separate_shader_objects : enable

// Only the first matrix of each block is needed, and it is the first one in every Minecraft version.
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

layout(location = 0) in vec3 Position;
layout(location = 0) out vec3 look;

void main() {
    look = Position;
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
