package dev.tabupgrade.cosmetic;

import java.util.Objects;
import java.util.List;

/** One-way compatibility rules for selections created before the suffix-only model layout. */
public final class CosmeticSelectionMigration {
    public static final List<String> MOVED_PREFIX_IDS = List.of(
            "crown", "pentagram", "star", "diamond", "wing", "skull",
            "eye", "lightning", "flame", "glitch", "void"
    );

    private CosmeticSelectionMigration() {
    }

    /**
     * Keeps Admin on the left. A former prefix moves to the suffix slot only when that slot
     * was empty; an explicit suffix always wins and is never overwritten by migration.
     */
    public static PlayerCosmeticSelection migrate(
            PlayerCosmeticSelection selection,
            CosmeticRegistry registry
    ) {
        Objects.requireNonNull(selection, "selection");
        Objects.requireNonNull(registry, "registry");
        String prefix = selection.prefixId();
        if (!MOVED_PREFIX_IDS.contains(prefix)) {
            return selection;
        }
        String suffix = selection.suffixId();
        if (Cosmetic.NONE_ID.equals(suffix) && registry.contains(CosmeticType.SUFFIX, prefix)) {
            suffix = prefix;
        }
        return new PlayerCosmeticSelection(
                selection.backgroundId(), Cosmetic.NONE_ID, suffix, selection.animationsEnabled()
        );
    }

    public static boolean isMovedPrefix(String id) {
        return id != null && MOVED_PREFIX_IDS.contains(id);
    }
}
