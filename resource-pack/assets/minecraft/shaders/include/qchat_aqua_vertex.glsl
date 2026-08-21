const float QCHAT_AQUA_TAU = 6.28318530718;
const float QCHAT_AQUA_AMPLITUDE = 0.85;
const float QCHAT_AQUA_VERTEX_PERIOD_TICKS = 80.0;
const float QCHAT_AQUA_SHADOW_LEVEL = 63.0 / 255.0;

bool qchat_decode_aqua_vertex(vec4 color, out float character_phase, out bool shadow) {
    ivec4 bytes = ivec4(floor(color * 255.0 + 0.5));

    int main_delta = bytes.b - 192;
    if (bytes.r == 252
            && bytes.g == 248
            && main_delta >= 0
            && main_delta <= 60
            && main_delta % 4 == 0) {
        character_phase = float(main_delta / 4);
        shadow = false;
        return true;
    }

    // Font.PreparedTextBuilder derives an implicit shadow with
    // ARGB.scaleRGB(marker, 0.25), which truncates every RGB channel.
    if (bytes.r == 63
            && bytes.g == 62
            && bytes.b >= 48
            && bytes.b <= 63) {
        character_phase = float(bytes.b - 48);
        shadow = true;
        return true;
    }

    character_phase = 0.0;
    shadow = false;
    return false;
}

void qchat_apply_aqua_vertex(
        vec4 source_color,
        inout vec3 logical_position,
        inout vec4 visible_color
) {
    float character_phase;
    bool shadow;
    if (!qchat_decode_aqua_vertex(source_color, character_phase, shadow)) {
        return;
    }

    // 80 ticks divides the 24000-tick GameTime cycle exactly, so the sine
    // remains continuous when GameTime wraps from 1 back to 0.
    float time_phase = fract(
        GameTime * (24000.0 / QCHAT_AQUA_VERTEX_PERIOD_TICKS)
    ) * QCHAT_AQUA_TAU;
    float wave_phase = character_phase * 0.72 - time_phase;
    float offset = QCHAT_AQUA_AMPLITUDE * sin(wave_phase);

    // GUI text vertices and the orthographic projection use GUI-scaled logical
    // units. Moving before projection therefore keeps a stable visual amplitude
    // at every GUI scale; all four vertices receive the same rigid translation.
    logical_position.y += offset;
    visible_color = vec4(vec3(shadow ? QCHAT_AQUA_SHADOW_LEVEL : 1.0), source_color.a);
}
