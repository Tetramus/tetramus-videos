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

uniform sampler2D DepthSampler;
uniform sampler2D GridSampler;

layout(location = 0) in vec4 nearPoint;
layout(location = 1) in vec4 depthStep;
layout(location = 2) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const vec3 SIZE = vec3(96.0, 64.0, 96.0);

vec3 place(float depth, vec4 base) {
    vec4 p = base + depthStep * depth;
    return p.xyz / p.w;
}

vec3 place(ivec2 offset, vec4 dx, vec4 dy) {
    ivec2 at = clamp(ivec2(gl_FragCoord.xy) + offset, ivec2(0), textureSize(DepthSampler, 0) - 1);
    return place(texelFetch(DepthSampler, at, 0).r, nearPoint + dx * float(offset.x) + dy * float(offset.y));
}

vec4 slice(vec2 xz, float y) {
    vec2 tile = vec2(mod(y, 8.0), floor(y / 8.0));
    return texture(GridSampler, (tile * SIZE.xz + clamp(xz, 0.5, SIZE.x - 0.5)) / (SIZE.xz * 8.0));
}

void main() {
    float depth = texelFetch(DepthSampler, ivec2(gl_FragCoord.xy), 0).r;
    if (depth <= 0.0) discard;
    vec3 p = place(depth, nearPoint);
    vec4 dx = dFdx(nearPoint), dy = dFdy(nearPoint);
    // Of both neighbours along each axis take the nearer one, so that normals stay right at edges.
    vec3 r = place(ivec2(1, 0), dx, dy) - p, l = p - place(ivec2(-1, 0), dx, dy);
    vec3 u = place(ivec2(0, 1), dx, dy) - p, d = p - place(ivec2(0, -1), dx, dy);
    vec3 normal = normalize(cross(dot(r, r) < dot(l, l) ? r : l, dot(u, u) < dot(d, d) ? u : d));
    if (dot(normal, p) > 0.0) normal = -normal;

    vec3 cell = p + normal * 0.5 - Grid.xyz;
    vec3 rim = min(cell, SIZE - cell);
    float inGrid = smoothstep(0.0, 7.0, min(rim.x, min(rim.y, rim.z)));
    vec4 here = vec4(0.0, 0.0, 0.0, 1.0);
    if (inGrid > 0.0) {
        float y = clamp(cell.y - 0.5, 0.0, SIZE.y - 1.001);
        here = mix(slice(cell.xz, floor(y)), slice(cell.xz, floor(y) + 1.0), fract(y));
        here.rgb *= inGrid;
    }

    vec3 lamps = vec3(0.0);
    for (int i = 0; i < int(Light.z); i++) {
        vec3 way = Lamps[2 * i].xyz - p;
        float far = length(way);
        float k = max(0.0, 1.0 - far / Lamps[2 * i].w);
        lamps += Lamps[2 * i + 1].rgb * (k * k * (0.35 + 0.65 * clamp(dot(normal, way / max(far, 0.01)), 0.0, 1.0)));
    }

    float sky = here.a * Light.y;
    vec3 light = here.rgb + lamps;
    float power = max(light.r, max(light.g, light.b));
    if (power < 0.01) discard;
    // Weak channels fade out first on the way; the root brings some of them back, so orange does not turn red.
    vec3 hue = pow(light / power, vec3(0.6));
    // Keep the brightness: a hue with little luminance is lifted.
    hue /= max(0.45, dot(hue, vec3(0.3, 0.5, 0.2)));
    float mixing = Light.x * 0.85 * smoothstep(0.0, 0.8, power) * (1.0 - 0.9 * sky);
    vec3 factor = mix(vec3(1.0), hue, clamp(mixing, 0.0, 1.0)) + lamps * Light.x * 1.2 * (1.0 - sky);
    // Blended as 2 * factor * scene.
    fragColor = vec4(clamp(factor * 0.5, 0.0, 1.0), 1.0);
}
