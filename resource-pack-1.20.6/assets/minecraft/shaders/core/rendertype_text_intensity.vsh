#version 150

#moj_import <fog.glsl>
uniform float GameTime;
#moj_import <qchat_aqua_vertex.glsl>

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform sampler2D Sampler2;

out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;

void main() {
    vec3 text_position = Position;
    vec4 text_color = Color;
    qchat_apply_aqua_vertex(Color, text_position, text_color);
    gl_Position = ProjMat * ModelViewMat * vec4(text_position, 1.0);

    vertexDistance = fog_distance(Position, FogShape);
    vertexColor = text_color * texelFetch(Sampler2, UV2 / 16, 0);
    texCoord0 = UV0;
}
