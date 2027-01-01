#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:projection.glsl>

layout(std140) uniform Look {
    mat4 View;
    vec4 Grid;       // grid corner relative to the eye, z range flag
    vec4 Light;      // strength, daylight, moving lights, unused
    vec4 SunDir;     // direction, strength
    vec4 SunColor;
    vec4 Lamps[32];  // place and reach, colour and power
};

layout(location = 0) out vec4 nearPoint;
layout(location = 1) out vec4 depthStep;
layout(location = 2) out vec2 texCoord;

void main() {
    texCoord = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2);
    gl_Position = vec4(texCoord * 2.0 - 1.0, 0.0, 1.0);
    mat4 back = inverse(ProjMat * View);
    nearPoint = back * vec4(gl_Position.xy, Grid.w > 0.5 ? 0.0 : -1.0, 1.0);
    depthStep = back[2] * (Grid.w > 0.5 ? 1.0 : 2.0);
}
