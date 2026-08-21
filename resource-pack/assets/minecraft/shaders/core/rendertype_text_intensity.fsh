#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:qchat_animation.glsl>

uniform sampler2D Sampler0;

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 texel = texture(Sampler0, texCoord0);
    vec2 qchat_pixel = qchat_visual_pixel(Sampler0, texCoord0);
    int qchat_mode = qchat_animation_mode(texel);
    vec4 sample_color = qchat_mode >= 0
        ? qchat_animate_text(Sampler0, texCoord0, texel, qchat_mode, qchat_pixel)
        : texel.rrrr;
    vec4 color = sample_color * vertexColor * ColorModulator;
    if (color.a < 0.1) {
        discard;
    }
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
