#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(std140) uniform CloudInfo {
    vec4 CloudColor;
    vec3 CloudOffset;
    vec3 CellSize;
};

uniform isamplerBuffer CloudFaces;

layout(location = 0) out float distanceToEye;
layout(location = 1) out vec4 tint;
layout(location = 2) out float solidness;

// Corners of a face: the axis it looks along, then a walk around its four corners.
vec3 corner(int face, int n) {
    float a = (n == 1 || n == 2) ? 1.0 : 0.0;
    float b = n >= 2 ? 1.0 : 0.0;
    if (face == 0) return vec3(1.0 - b, 0.0, a);
    if (face == 1) return vec3(b, 1.0, a);
    if (face == 2) return vec3(b, a, 0.0);
    if (face == 3) return vec3(1.0 - b, a, 1.0);
    if (face == 4) return vec3(0.0, a, 1.0 - b);
    return vec3(1.0, a, b);
}

void main() {
    int first = (gl_VertexIndex / 4) * 3;
    int n = gl_VertexIndex % 4;
    int flags = texelFetch(CloudFaces, first + 2).r;
    int face = flags & 7;
    bool inside = (flags & 16) != 0;
    vec3 cell = vec3((texelFetch(CloudFaces, first).r << 1) | ((flags >> 7) & 1), 0, (texelFetch(CloudFaces, first + 1).r << 1) | ((flags >> 6) & 1));
    vec3 at = corner(face, inside ? 3 - n : n);
    vec3 pos = (cell + at) * CellSize + CloudOffset;
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);
    distanceToEye = fog_spherical_distance(pos);

    // The flat side seen from here (bottom from below, top from above) is solid; walls melt away from it.
    float above = smoothstep(-4.0, 4.0, -(CloudOffset.y + 0.5 * CellSize.y));
    solidness = mix(1.0 - at.y, at.y, above);
    float shade = mix(0.84, 1.0, at.y);
    tint = vec4(CloudColor.rgb * mix(vec3(shade), vec3(1.0), 0.25), CloudColor.a);
    if (face < 2) solidness = 1.0;
    if (inside) tint.a *= 0.5;
}
