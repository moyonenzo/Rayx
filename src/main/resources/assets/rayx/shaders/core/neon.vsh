#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(location = 0) out vec3 tint;
layout(location = 1) out vec3 stroke;
layout(location = 2) out vec2 settings;

void main() {
    vec3 delta = vec3(0.0);
    delta[int(UV0.x)] = UV0.y;
    mat4 transform = ProjMat * ModelViewMat;
    vec4 a = transform * vec4(Position, 1.0);
    vec4 b = transform * vec4(Position + delta, 1.0);
    const float nearW = 0.05;
    if (max(a.w, b.w) <= nearW) {
        gl_Position = vec4(2.0, 2.0, 0.5, 1.0);
        return;
    }
    if (a.w < nearW) a = mix(a, b, (nearW - a.w) / (b.w - a.w));
    if (b.w < nearW) b = mix(b, a, (nearW - b.w) / (a.w - b.w));
    vec2 start = a.xy / a.w;
    vec2 finish = b.xy / b.w;
    vec2 pixels = (finish - start) * ScreenSize * 0.5;
    float len = length(pixels);
    vec2 tangent = len > 0.0001 ? pixels / len : vec2(1.0, 0.0);
    vec2 normal = vec2(-tangent.y, tangent.x);
    float radius = ColorModulator.x * 0.5;
    float reach = radius + (ColorModulator.y > 0.0 ? 6.0 : 0.65);
    int index = gl_VertexIndex % 4;
    float side = (index == 0 || index == 3) ? -reach : reach;
    float along = index < 2 ? -reach : len + reach;
    vec2 ndc = start + (tangent * along + normal * side) * 2.0 / ScreenSize;
    gl_Position = vec4(ndc, 0.5, 1.0);
    tint = Color.rgb;
    stroke = vec3(along, side, len);
    settings = vec2(radius, ColorModulator.y);
}
