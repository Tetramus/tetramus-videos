#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:oit.glsl>

layout(location = 0) in float distanceToEye;
layout(location = 1) in vec4 tint;
layout(location = 2) in float solidness;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

void main() {
    vec4 color = tint;
    color.a *= smoothstep(0.0, 1.0, solidness);
    #ifndef OIT_DEPTH_BOUNDS
    color.a *= 1.0 - smoothstep(0.35, 1.0, distanceToEye / FogCloudsEnd);
    #endif

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif
    fragColor = color;
    #endif
}
