#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform Look {
    mat4 View;
    vec4 Grid;       // grid corner relative to the eye, z range flag
    vec4 Light;      // strength, daylight, moving lights, unused
    vec4 SunDir;     // direction, strength
    vec4 SunColor;
    vec4 Lamps[32];  // place and reach, colour and power
};

uniform sampler2D RaySampler;

layout(location = 0) in vec2 texCoord;
layout(location = 1) in vec2 sunCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 px = 1.0 / vec2(textureSize(RaySampler, 0));
    float ray = 0.0;
    for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) ray += texture(RaySampler, texCoord + vec2(x, y) * 1.5 * px).r;
    fragColor = vec4(SunColor.rgb * (ray / 9.0 * SunDir.w), 0.0);
}
