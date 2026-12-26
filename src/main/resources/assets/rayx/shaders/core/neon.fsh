#version 330
#extension GL_ARB_separate_shader_objects : require

layout(location = 0) in vec3 tint;
layout(location = 1) in vec3 stroke;
layout(location = 2) in vec2 settings;
layout(location = 0) out vec4 fragColor;

void main() {
    float cap = max(max(-stroke.x, stroke.x - stroke.z), 0.0);
    float d = length(vec2(cap, stroke.y)) - settings.x;
    float core = 1.0 - smoothstep(-0.55, 0.55, d);
    float halo = settings.y * 0.52 * exp(-0.18 * max(0.0, d) * max(0.0, d));
    float coverage = core + halo * (1.0 - core);
    // Private Rayx attachment only. The strongest stroke wins even when
    // several end caps or different colors land on the same pixel.
    gl_FragDepth = coverage;
    fragColor = vec4(tint, coverage);
}
