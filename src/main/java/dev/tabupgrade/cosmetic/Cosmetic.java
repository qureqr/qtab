package dev.tabupgrade.cosmetic;

/** Common, Bukkit-free view of a cosmetic definition. */
public interface Cosmetic {
    String NONE_ID = "none";

    String id();

    CosmeticType type();

    String displayName();

    /** Empty when this cosmetic can only be unlocked by a privilege definition. */
    String permission();

    /** Bukkit Material name kept as a string so the domain layer stays platform independent. */
    String guiMaterial();

    /** Explicit shader/animation contract loaded from the cosmetic YAML. */
    CosmeticAnimationEffect animationEffect();

    default boolean isNone() {
        return NONE_ID.equals(id());
    }
}
