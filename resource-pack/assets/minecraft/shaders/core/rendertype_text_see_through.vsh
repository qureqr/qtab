#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:qchat_aqua_vertex.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;

out vec4 vertexColor;
out vec2 texCoord0;

void main() {
    vec3 text_position = Position;
    vertexColor = Color;
    qchat_apply_aqua_vertex(Color, text_position, vertexColor);
    gl_Position = ProjMat * ModelViewMat * vec4(text_position, 1.0);
    texCoord0 = UV0;
}
