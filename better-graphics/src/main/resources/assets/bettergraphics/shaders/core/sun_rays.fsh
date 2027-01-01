#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D DepthSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 1) in vec2 sunCoord;
layout(location = 0) out vec4 fragColor;

const int STEPS = 36;

void main() {
    vec2 size = vec2(textureSize(DepthSampler, 0));
    float aspect = size.x / size.y;
    vec2 way = (sunCoord - texCoord) * 0.96;
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float sum = 0.0, all = 0.0;
    for (int i = 0; i < STEPS; i++) {
        float t = (float(i) + jitter) / float(STEPS);
        vec2 at = texCoord + way * t;
        vec2 off = (at - sunCoord) * vec2(aspect, 1.0);
        float open = texture(DepthSampler, clamp(at, vec2(0.001), vec2(0.999))).r <= 0.0 ? 1.0 : 0.0;
        float weight = 0.35 + t;
        // Only sky close to the sun shines.
        sum += open * weight * exp(-dot(off, off) * 5.0);
        all += weight;
    }
    vec2 off = (texCoord - sunCoord) * vec2(aspect, 1.0);
    float ray = 1.5 * sum / all * exp(-length(off) * 0.8);
    if (texture(DepthSampler, texCoord).r <= 0.0) ray *= 0.24;
    fragColor = vec4(ray, 0.0, 0.0, 1.0);
}
