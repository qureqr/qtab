package dev.tabupgrade.animation;

/** Visual states shared by every animated glitch cosmetic. */
public enum GlitchFrame {
    IDLE("idle"),
    TEAR("tear"),
    ECHO("echo"),
    FRAGMENT("fragment"),
    RECOVERY("recovery");

    private final String id;

    GlitchFrame(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }
}
