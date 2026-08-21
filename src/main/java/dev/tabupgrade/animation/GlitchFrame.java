package dev.tabupgrade.animation;

import java.util.List;

/** Server-selected frame identifiers for rare glitch bursts. */
public enum GlitchFrame {
    IDLE("idle", AnimationType.BURST),
    TEAR("tear", AnimationType.BURST),
    ECHO("echo", AnimationType.BURST),
    FRAGMENT("fragment", AnimationType.BURST),
    RECOVERY("recovery", AnimationType.BURST);

    private final String id;
    private final AnimationType type;
    private static final List<GlitchFrame> BURST_FRAMES = List.of(IDLE, TEAR, ECHO, FRAGMENT, RECOVERY);

    GlitchFrame(String id, AnimationType type) {
        this.id = id;
        this.type = type;
    }

    public String id() {
        return id;
    }

    public AnimationType type() {
        return type;
    }

    public static List<GlitchFrame> burstFrames() {
        return BURST_FRAMES;
    }

}
