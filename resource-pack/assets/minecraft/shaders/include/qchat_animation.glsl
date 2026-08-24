const float QCHAT_TAU = 6.28318530718;

// Marker alpha values remain part of the resource-pack ABI:
// 240..247 -> the eight continuous concepts, 232..238 -> glitch variants.
const int QCHAT_AQUA_FLOAT = 1;
const int QCHAT_RAINBOW_FLOW = 2;
const int QCHAT_SLIME_FLOW = 3;
const int QCHAT_LAVA_FLOW = 4;
const int QCHAT_VOID_DRIFT = 5;
const int QCHAT_ICE_SHIMMER = 6;
const int QCHAT_TOXIC_BUBBLES = 7;
const int QCHAT_NEON_SCAN = 8;
const int QCHAT_GLITCH = 20;
const int QCHAT_GLITCH_RED = 21;
const int QCHAT_GLITCH_BLUE = 22;
const int QCHAT_GLITCH_PURPLE = 23;

// Every period divides Minecraft's 24000-tick GameTime cycle. Together with
// integer temporal harmonics this keeps the day wrap perfectly continuous.
const float QCHAT_AQUA_PERIOD_TICKS = 80.0;
const float QCHAT_RAINBOW_PERIOD_TICKS = 150.0;
const float QCHAT_SLIME_PERIOD_TICKS = 160.0;
const float QCHAT_LAVA_PERIOD_TICKS = 120.0;
const float QCHAT_VOID_PERIOD_TICKS = 300.0;
const float QCHAT_ICE_PERIOD_TICKS = 100.0;
const float QCHAT_TOXIC_PERIOD_TICKS = 400.0;
const float QCHAT_NEON_PERIOD_TICKS = 120.0;

const float QCHAT_GLITCH_SLOT_TICKS = 80.0;
const float QCHAT_GLITCH_START_MIN = 0.76;
const float QCHAT_GLITCH_START_SPAN = 0.06;
const float QCHAT_GLITCH_LENGTH_MIN = 0.08;
const float QCHAT_GLITCH_LENGTH_SPAN = 0.035;
const float QCHAT_GLITCH_GATE = 0.22;

int qchat_animation_mode(vec4 texel) {
    ivec4 bytes = ivec4(floor(texel * 255.0 + 0.5));
    bool signature = bytes.r % 16 == 5
        && bytes.g % 16 == 10
        && bytes.b % 16 == 3;
    if (!signature) {
        return -1;
    }
    if (bytes.a >= 240 && bytes.a <= 247) {
        return bytes.a - 239;
    }
    if (bytes.a >= 232 && bytes.a <= 234) {
        return bytes.a - 211;
    }
    if (bytes.a == 235) {
        return QCHAT_GLITCH;
    }
    if (bytes.a >= 236 && bytes.a <= 238) {
        return bytes.a - 215;
    }
    return -1;
}

bool qchat_is_glitch_suffix(vec4 texel) {
    int marker_alpha = int(floor(texel.a * 255.0 + 0.5));
    return marker_alpha >= 235 && marker_alpha <= 238;
}

vec2 qchat_visual_pixel(sampler2D sampler, vec2 uv) {
    // fwidth is evaluated unconditionally by each core fragment shader. The
    // atlas dimensions cancel its normalized UV units, producing source-font
    // texels per framebuffer pixel. Multiplication turns gl_FragCoord into one
    // coherent logical-pixel canvas across every segmented badge glyph.
    vec2 atlas_size = vec2(textureSize(sampler, 0));
    vec2 source_texels_per_screen_pixel = max(fwidth(uv) * atlas_size, vec2(0.0001));
    return gl_FragCoord.xy * source_texels_per_screen_pixel;
}

vec3 qchat_hsv_to_rgb(vec3 hsv) {
    vec3 p = abs(fract(hsv.xxx + vec3(0.0, 0.6666667, 0.3333333)) * 6.0 - 3.0);
    return hsv.z * mix(vec3(1.0), clamp(p - 1.0, 0.0, 1.0), hsv.y);
}

float qchat_phase(float period_ticks) {
    return fract(GameTime * (24000.0 / period_ticks));
}

float qchat_cycle_distance(float value) {
    return abs(fract(value + 0.5) - 0.5);
}

vec2 qchat_torus_delta(vec2 value, vec2 center) {
    vec2 delta = abs(value - center);
    return min(delta, vec2(1.0) - delta);
}

float qchat_pow8(float value) {
    value = max(value, 0.0);
    value *= value;
    value *= value;
    return value * value;
}

float qchat_hash11(float value) {
    return fract(sin(value * 12.9898 + 78.233) * 43758.5453);
}

float qchat_soft_pulse(float value, float start, float peak, float end) {
    return smoothstep(start, peak, value) * (1.0 - smoothstep(peak, end, value));
}

// Every continuous effect below now works as BASE (the authored pixel-art
// texel, already baked with border/highlight/blob/vein detail by the asset
// generator) + EFFECT (a small traveling tint, blended in only where the
// mask says the phenomenon is actually happening). This keeps the shipped
// artwork dominant and visible at all times instead of replacing it outright.

vec3 qchat_aqua_float(vec2 pixel, out float mask) {
    float angle = qchat_phase(QCHAT_AQUA_PERIOD_TICKS) * QCHAT_TAU;
    float wave_a = sin(pixel.x * 0.085 + pixel.y * 0.24 + angle);
    float wave_b = sin(pixel.x * 0.052 - pixel.y * 0.31 - angle * 2.0);
    float caustic = smoothstep(0.55, 0.92, abs(wave_a * 0.58 + wave_b * 0.42));
    // A faint constant refraction sheen plus brighter traveling caustic glints.
    mask = 0.16 + caustic * 0.30;
    return vec3(0.60, 1.0, 0.94);
}

// Rainbow, Slime and Toxic stayed as fully procedural fields (not BASE+EFFECT):
// their authored idle texture already bakes a fixed rainbow/blob/ring layout,
// so blending a second, independently-traveling pattern on top produced two
// mismatched patterns fighting each other instead of one coherent effect. A
// clean, fully analytic field reads better in-game for these three specifically.
vec3 qchat_rainbow_flow(vec2 pixel) {
    float phase = qchat_phase(QCHAT_RAINBOW_PERIOD_TICKS);
    float angle = phase * QCHAT_TAU;
    float hue = fract(
        pixel.x * 0.0105 - pixel.y * 0.012 + phase
        + sin(pixel.y * 0.15 + angle) * 0.022
    );
    return qchat_hsv_to_rgb(vec3(hue, 0.70, 0.96));
}

vec3 qchat_slime_flow(vec2 pixel) {
    float angle = qchat_phase(QCHAT_SLIME_PERIOD_TICKS) * QCHAT_TAU;
    vec2 cell = fract(pixel / vec2(54.0, 22.0));
    vec2 center_a = vec2(0.24 + sin(angle) * 0.10, 0.38 + cos(angle * 2.0) * 0.12);
    vec2 center_b = vec2(0.55 + cos(angle) * 0.13, 0.62 + sin(angle * 2.0) * 0.14);
    vec2 center_c = vec2(0.82 + sin(angle * 2.0) * 0.07, 0.31 + cos(angle) * 0.10);
    vec2 delta_a = qchat_torus_delta(cell, center_a);
    vec2 delta_b = qchat_torus_delta(cell, center_b);
    vec2 delta_c = qchat_torus_delta(cell, center_c);

    float field = 0.018 / (dot(delta_a, delta_a) + 0.018)
        + 0.022 / (dot(delta_b, delta_b) + 0.022)
        + 0.014 / (dot(delta_c, delta_c) + 0.014);
    float blob = smoothstep(0.42, 0.82, field);
    float rim = smoothstep(0.30, 0.55, field) * (1.0 - smoothstep(0.72, 1.02, field));

    vec3 slime = mix(vec3(0.035, 0.18, 0.018), vec3(0.32, 0.70, 0.055), blob);
    slime = mix(slime, vec3(0.72, 1.0, 0.18), rim * 0.52);
    return slime * 0.94;
}

vec3 qchat_lava_flow(vec2 pixel, out float mask) {
    float angle = qchat_phase(QCHAT_LAVA_PERIOD_TICKS) * QCHAT_TAU;
    float warp = sin(pixel.x * 0.055 + pixel.y * 0.19 + angle) * 0.65
        + sin(-pixel.x * 0.083 + pixel.y * 0.27 - angle * 2.0) * 0.35;
    float vein_distance = abs(sin(pixel.x * 0.075 - pixel.y * 0.23 + warp * 0.65));
    float vein = 1.0 - smoothstep(0.06, 0.30, vein_distance);
    float hot_core = 1.0 - smoothstep(0.025, 0.12, vein_distance);
    float pulse = 0.82 + sin(angle + pixel.x * 0.031 + pixel.y * 0.11) * 0.18;
    // Molten glow pulsing along the authored crack pattern.
    mask = vein * pulse * 0.45 + hot_core * pulse * 0.40;
    return vec3(1.0, 0.76, 0.10);
}

vec3 qchat_void_drift(vec2 pixel, out float mask) {
    float angle = qchat_phase(QCHAT_VOID_PERIOD_TICKS) * QCHAT_TAU;
    vec2 offset_a = vec2(sin(angle) * 1.45, cos(angle) * 0.48);
    vec2 offset_b = vec2(cos(angle) * 0.68, -sin(angle) * 1.02);
    vec2 point_a = pixel + offset_a;
    vec2 point_b = pixel + offset_b;
    float stars_a = qchat_pow8(
        sin(dot(point_a, vec2(0.29, 0.17))) * sin(dot(point_a, vec2(-0.13, 0.37)))
    );
    float stars_b = qchat_pow8(
        sin(dot(point_b, vec2(0.19, -0.31))) * sin(dot(point_b, vec2(0.41, 0.11)))
    );
    // Sparse drifting sparks over the authored dark/violet base; no full-field tint.
    mask = stars_a * 0.42 + stars_b * 0.30;
    return vec3(0.62, 0.16, 0.88);
}

vec3 qchat_ice_shimmer(vec2 pixel, out float mask) {
    float phase = qchat_phase(QCHAT_ICE_PERIOD_TICKS);
    float sweep_distance = qchat_cycle_distance((pixel.x - pixel.y * 1.60) / 96.0 - phase);
    float core = 1.0 - smoothstep(0.006, 0.022, sweep_distance);
    float halo = 1.0 - smoothstep(0.022, 0.075, sweep_distance);
    // One diagonal highlight band sweeping over the authored crystalline base.
    mask = core * 0.85 + halo * 0.30;
    return vec3(0.94, 1.0, 1.0);
}

float qchat_toxic_bubble(
    vec2 pixel,
    float phase,
    float cycles,
    float offset,
    float seed
) {
    vec2 tile_size = vec2(32.0, 18.0);
    vec2 tile = floor(pixel / tile_size);
    vec2 local = fract(pixel / tile_size);
    float travel = phase * cycles + offset;
    float life = fract(travel);
    float cycle = mod(floor(travel), cycles);
    float center_x = 0.18 + qchat_hash11(tile.x * 7.13 + cycle * 11.71 + seed) * 0.64;
    float center_y = 0.05 + life * 0.90;
    float radius = 0.045 + life * 0.038;
    vec2 delta = local - vec2(center_x, center_y);
    float distance_squared = dot(delta, delta);
    float outer_radius = radius + 0.018;
    float inner_radius = max(radius - 0.016, 0.010);
    float outer = 1.0 - smoothstep(radius * radius, outer_radius * outer_radius, distance_squared);
    float inner = 1.0 - smoothstep(inner_radius * inner_radius, radius * radius, distance_squared);
    float ring = max(outer - inner, 0.0);
    float lifetime = smoothstep(0.0, 0.10, life) * (1.0 - smoothstep(0.82, 1.0, life));
    return ring * lifetime;
}

vec3 qchat_toxic_bubbles(vec2 pixel) {
    float phase = qchat_phase(QCHAT_TOXIC_PERIOD_TICKS);
    float bubbles = max(
        qchat_toxic_bubble(pixel, phase, 4.0, 0.00, 3.10),
        qchat_toxic_bubble(pixel + vec2(13.0, 0.0), phase, 5.0, 0.43, 19.70)
    );
    vec3 toxic = vec3(0.065, 0.17, 0.012) * 0.94;
    toxic = mix(toxic, vec3(0.42, 0.74, 0.055), bubbles * 0.62);
    toxic = mix(toxic, vec3(0.83, 1.0, 0.18), bubbles * bubbles * 0.68);
    return toxic;
}

vec3 qchat_neon_scan(vec2 pixel, out float mask) {
    float phase = qchat_phase(QCHAT_NEON_PERIOD_TICKS);
    float scan_distance = qchat_cycle_distance((pixel.x + pixel.y * 0.45) / 100.0 - phase);
    float core = 1.0 - smoothstep(0.004, 0.018, scan_distance);
    float halo = 1.0 - smoothstep(0.018, 0.070, scan_distance);
    // One scan line traveling over the authored neon base; nothing else moves.
    mask = core * 0.85 + halo * 0.35;
    return vec3(0.52, 1.0, 1.0);
}

int qchat_glitch_style(int mode) {
    if (mode == QCHAT_GLITCH_RED) return 0;
    if (mode == QCHAT_GLITCH_BLUE) return 1;
    if (mode == QCHAT_GLITCH_PURPLE) return 2;
    return 3; // generic RGB suffix
}

vec4 qchat_glitch_burst(
    sampler2D sampler,
    vec2 uv,
    vec4 texel,
    int mode,
    vec2 pixel
) {
    int style = qchat_glitch_style(mode);
    bool suffix = qchat_is_glitch_suffix(texel);
    // The sampled texel is the authored pixel-art asset itself. Every branch
    // below must keep it as the dominant signal instead of inventing a fresh
    // procedural color, or the corruption effect erases the artwork it is
    // supposed to be corrupting.
    vec3 base = texel.rgb;

    float ticks = GameTime * 24000.0;
    float slot = floor(ticks / QCHAT_GLITCH_SLOT_TICKS);
    float slot_phase = fract(ticks / QCHAT_GLITCH_SLOT_TICKS);
    float seed = qchat_hash11(slot + float(style) * 131.17);
    float enabled = step(QCHAT_GLITCH_GATE, qchat_hash11(slot * 1.73 + float(style) * 47.31));
    float start = QCHAT_GLITCH_START_MIN + qchat_hash11(seed * 31.70 + 2.10) * QCHAT_GLITCH_START_SPAN;
    float event_length = QCHAT_GLITCH_LENGTH_MIN
        + qchat_hash11(seed * 17.30 + 5.90) * QCHAT_GLITCH_LENGTH_SPAN;
    float event_phase = (slot_phase - start) / event_length;
    float tear = qchat_soft_pulse(event_phase, 0.02, 0.18, 0.50) * enabled;
    float echo = qchat_soft_pulse(event_phase, 0.24, 0.48, 0.76) * enabled;
    float fragment = qchat_soft_pulse(event_phase, 0.54, 0.69, 0.91) * enabled;
    float recovery = qchat_soft_pulse(event_phase, 0.78, 0.88, 1.0) * enabled;
    float activity = max(max(tear, echo), max(fragment, recovery));
    if (activity <= 0.0) {
        // Idle 90%+ of the time: return the authored pixel exactly as drawn.
        return vec4(clamp(base, 0.0, 1.0), 1.0);
    }

    float strength = suffix ? 1.0 : 0.72;
    float direction = qchat_hash11(seed * 23.90 + 1.70) < 0.5 ? -1.0 : 1.0;

    // A suffix glyph is one self-contained atlas region, so borrowing its own
    // neighboring texel is safe. A background segment sits next to unrelated
    // glyphs in the shared atlas, so it must never leave its own texel.
    vec3 left = base;
    vec3 right = base;
    if (suffix) {
        vec2 atlas_pixel = 1.0 / vec2(textureSize(sampler, 0));
        float offset = direction * 2.0 * atlas_pixel.x;
        vec4 sample_left = texture(sampler, uv - vec2(offset, 0.0));
        vec4 sample_right = texture(sampler, uv + vec2(offset, 0.0));
        if (qchat_animation_mode(sample_left) == mode) {
            left = sample_left.rgb;
        }
        if (qchat_animation_mode(sample_right) == mode) {
            right = sample_right.rgb;
        }
    }
    // A background cannot borrow a neighbor, so its "torn" pixel instead
    // rotates its own RGB channels: a real digital-corruption look that
    // still carries every bit of the authored per-pixel detail.
    vec3 rotated_forward = base.gbr;
    vec3 rotated_back = base.brg;

    float band_center = 0.12 + seed * 0.76;
    float band_distance = qchat_cycle_distance(pixel.y / 10.0 - band_center);
    float band = 1.0 - smoothstep(0.045, 0.16, band_distance);
    float scan_distance = qchat_cycle_distance(pixel.y / 4.0 - seed);
    float scanline = 1.0 - smoothstep(0.04, 0.15, scan_distance);
    float fragment_hash = qchat_hash11(
        floor(pixel.x * 0.50) + floor(pixel.y) * 17.0 + slot * 5.31 + float(style) * 91.70
    );
    float fragment_mask = step(0.79, fragment_hash);
    vec3 animated = base;

    if (style == 0) {
        // Red: one torn band swaps in a real shifted/rotated pixel, a hard red echo tints it, hot fragments flash.
        vec3 torn = suffix ? right : rotated_forward;
        animated = mix(animated, torn, band * tear * strength);
        animated += vec3(0.90, 0.015, 0.045) * band * echo * strength * 0.42;
        animated = mix(animated, vec3(1.0, 0.12, 0.17), fragment * fragment_mask * strength * 0.55);
    } else if (style == 1) {
        // Blue: narrow scanline desynchronization borrows a real shifted/rotated pixel, then a cyan echo.
        vec3 delayed = suffix ? left : rotated_back;
        animated = mix(animated, delayed, scanline * tear * strength);
        animated += vec3(0.02, 0.64, 1.0) * scanline * echo * strength * 0.38;
        animated = mix(animated, vec3(0.12, 0.90, 1.0), fragment * fragment_mask * strength * 0.40);
    } else if (style == 2) {
        // Purple: the softest variant, a faint ghost from a real shifted/rotated pixel and sparse fragments.
        float ghost_mask = max(band * 0.58, scanline * 0.32);
        vec3 ghost = suffix ? mix(left, right, 0.5) : mix(base, rotated_forward, 0.5);
        animated = mix(animated, ghost, ghost_mask * max(tear, echo) * strength * 0.45);
        animated = mix(animated, vec3(0.48, 0.01, 0.72), fragment * fragment_mask * strength * 0.30);
    } else {
        // Generic: restrained RGB channel separation sampled from the real neighboring pixels.
        vec3 separated = vec3(right.r, base.g, left.b);
        animated = mix(animated, separated, band * max(tear, echo) * strength * 0.55);
        animated = mix(animated, vec3(0.92, 0.92, 1.0), fragment * fragment_mask * strength * 0.35);
    }

    // Recovery only lowers the final echo; outside the short event every term
    // above is exactly zero and the cosmetic is completely time-independent.
    animated = mix(animated, base, recovery * 0.72);
    return vec4(clamp(animated, 0.0, 1.0), 1.0);
}

vec4 qchat_animate_text(
    sampler2D sampler,
    vec2 uv,
    vec4 texel,
    int mode,
    vec2 pixel
) {
    // The authored pixel-art texel is the base for every continuous effect
    // below; each one only blends a small traveling tint on top of it
    // through its own mask instead of replacing the artwork outright.
    vec3 base = texel.rgb;
    vec3 animated;
    float mask;

    // Each effect writes `mask` as a completed statement before it is read by
    // the following mix(): GLSL does not guarantee argument evaluation order,
    // so folding the out-parameter call and its use into one expression would
    // risk reading `mask` before the effect function ever wrote it.
    vec3 effect;
    if (mode == QCHAT_AQUA_FLOAT) {
        effect = qchat_aqua_float(pixel, mask);
        animated = mix(base, effect, clamp(mask, 0.0, 1.0));
    } else if (mode == QCHAT_RAINBOW_FLOW) {
        animated = qchat_rainbow_flow(pixel);
    } else if (mode == QCHAT_SLIME_FLOW) {
        animated = qchat_slime_flow(pixel);
    } else if (mode == QCHAT_LAVA_FLOW) {
        effect = qchat_lava_flow(pixel, mask);
        animated = mix(base, effect, clamp(mask, 0.0, 1.0));
    } else if (mode == QCHAT_VOID_DRIFT) {
        effect = qchat_void_drift(pixel, mask);
        animated = mix(base, effect, clamp(mask, 0.0, 1.0));
    } else if (mode == QCHAT_ICE_SHIMMER) {
        effect = qchat_ice_shimmer(pixel, mask);
        animated = mix(base, effect, clamp(mask, 0.0, 1.0));
    } else if (mode == QCHAT_TOXIC_BUBBLES) {
        animated = qchat_toxic_bubbles(pixel);
    } else if (mode == QCHAT_NEON_SCAN) {
        effect = qchat_neon_scan(pixel, mask);
        animated = mix(base, effect, clamp(mask, 0.0, 1.0));
    } else {
        return qchat_glitch_burst(sampler, uv, texel, mode, pixel);
    }

    return vec4(clamp(animated, 0.0, 1.0), 1.0);
}
