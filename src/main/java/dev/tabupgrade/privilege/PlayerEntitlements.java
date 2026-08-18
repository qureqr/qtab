package dev.tabupgrade.privilege;

import dev.tabupgrade.cosmetic.Cosmetic;
import dev.tabupgrade.cosmetic.CosmeticType;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** Snapshot suitable for caching; contains unioned unlocks plus the highest matching role. */
public record PlayerEntitlements(
        Set<String> backgrounds,
        Set<String> prefixes,
        Set<String> suffixes,
        Optional<PrivilegeDefinition> highestPrivilege
) {
    public PlayerEntitlements {
        backgrounds = immutableWithNone(backgrounds);
        prefixes = immutableWithNone(prefixes);
        suffixes = immutableWithNone(suffixes);
        highestPrivilege = highestPrivilege == null ? Optional.empty() : highestPrivilege;
    }

    public Set<String> unlocked(CosmeticType type) {
        return switch (type) {
            case BACKGROUND -> backgrounds;
            case PREFIX -> prefixes;
            case SUFFIX -> suffixes;
        };
    }

    public boolean isUnlocked(CosmeticType type, String cosmeticId) {
        if (cosmeticId == null) {
            return false;
        }
        return unlocked(type).contains(cosmeticId.trim().toLowerCase(Locale.ROOT));
    }

    private static Set<String> immutableWithNone(Set<String> source) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        result.add(Cosmetic.NONE_ID);
        if (source != null) {
            source.stream()
                    .filter(value -> value != null && !value.isBlank())
                    .map(value -> value.trim().toLowerCase(Locale.ROOT))
                    .forEach(result::add);
        }
        return Set.copyOf(result);
    }
}
