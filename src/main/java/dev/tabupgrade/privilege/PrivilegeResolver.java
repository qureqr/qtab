package dev.tabupgrade.privilege;

import dev.tabupgrade.cosmetic.Cosmetic;
import dev.tabupgrade.cosmetic.CosmeticRegistry;
import dev.tabupgrade.cosmetic.CosmeticSelectionMigration;
import dev.tabupgrade.cosmetic.CosmeticType;
import dev.tabupgrade.cosmetic.PlayerCosmeticSelection;
import dev.tabupgrade.cosmetic.ResolvedTabStyle;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Resolves group and permission grants, then validates untrusted persisted selections. */
public final class PrivilegeResolver {
    private final CosmeticRegistry cosmetics;
    private final PrivilegeRegistry privileges;

    public PrivilegeResolver(CosmeticRegistry cosmetics, PrivilegeRegistry privileges) {
        this.cosmetics = Objects.requireNonNull(cosmetics, "cosmetics");
        this.privileges = Objects.requireNonNull(privileges, "privileges");
    }

    public PlayerEntitlements resolve(EntitlementSubject subject) {
        Objects.requireNonNull(subject, "subject");
        Set<String> groups = normalizeGroups(subject.effectiveGroups());
        List<PrivilegeDefinition> matching = privileges.matching(groups);

        Map<CosmeticType, LinkedHashSet<String>> unlocked = new EnumMap<>(CosmeticType.class);
        for (CosmeticType type : CosmeticType.values()) {
            LinkedHashSet<String> values = new LinkedHashSet<>();
            values.add(Cosmetic.NONE_ID);
            unlocked.put(type, values);
        }

        for (PrivilegeDefinition privilege : matching) {
            for (CosmeticType type : CosmeticType.values()) {
                unlocked.get(type).addAll(privilege.unlocks(type));
            }
        }

        boolean unlockEverything = subject.hasAllCosmetics()
                || subject.hasPermission("qchat.cosmetics.*");
        for (CosmeticType type : CosmeticType.values()) {
            boolean unlockCategory = unlockEverything
                    || subject.hasPermission(categoryPermission(type));
            for (Cosmetic cosmetic : cosmetics.all(type)) {
                String permission = cosmetic.permission();
                if (unlockCategory
                        || (!permission.isBlank() && subject.hasPermission(permission))
                        || hasLegacyMovedPrefixPermission(subject, type, cosmetic.id())) {
                    unlocked.get(type).add(cosmetic.id());
                }
            }
        }

        return new PlayerEntitlements(
                unlocked.get(CosmeticType.BACKGROUND),
                unlocked.get(CosmeticType.PREFIX),
                unlocked.get(CosmeticType.SUFFIX),
                matching.stream().findFirst()
        );
    }

    /**
     * Applies privilege defaults only when no stored choice exists. Existing valid user choices are preserved.
     */
    public PlayerCosmeticSelection resolveSelection(
            Optional<PlayerCosmeticSelection> stored,
            PlayerEntitlements entitlements
    ) {
        Objects.requireNonNull(stored, "stored");
        Objects.requireNonNull(entitlements, "entitlements");
        PlayerCosmeticSelection candidate = stored.orElseGet(() -> defaultSelection(entitlements));
        return validateSelection(candidate, entitlements);
    }

    public PlayerCosmeticSelection defaultSelection(PlayerEntitlements entitlements) {
        Objects.requireNonNull(entitlements, "entitlements");
        return entitlements.highestPrivilege()
                .map(PrivilegeDefinition::defaults)
                .map(selection -> validateSelection(selection, entitlements))
                .orElseGet(PlayerCosmeticSelection::none);
    }

    /**
     * Reconciles a cached choice after effective permissions or groups change.
     *
     * <p>A real promotion adopts the new preset only when the player was still using the exact
     * preset of the previous highest privilege. A deliberate custom choice remains untouched as
     * long as it is still unlocked. Downgrades use normal category-by-category fallback.</p>
     */
    public PlayerCosmeticSelection reconcileSelection(
            PlayerCosmeticSelection selected,
            PlayerEntitlements previous,
            PlayerEntitlements current
    ) {
        Objects.requireNonNull(previous, "previous");
        Objects.requireNonNull(current, "current");
        PlayerCosmeticSelection candidate = selected == null ? PlayerCosmeticSelection.none() : selected;
        int previousPriority = previous.highestPrivilege()
                .map(PrivilegeDefinition::priority)
                .orElse(Integer.MIN_VALUE);
        int currentPriority = current.highestPrivilege()
                .map(PrivilegeDefinition::priority)
                .orElse(Integer.MIN_VALUE);
        if (currentPriority > previousPriority
                && sameCosmetics(candidate, defaultSelection(previous))) {
            return defaultSelection(current).withAnimationsEnabled(candidate.animationsEnabled());
        }
        return validateSelection(candidate, current);
    }

    /** Replaces unknown or no-longer-unlocked IDs with the highest privilege's valid default, then none. */
    public PlayerCosmeticSelection validateSelection(
            PlayerCosmeticSelection selected,
            PlayerEntitlements entitlements
    ) {
        Objects.requireNonNull(entitlements, "entitlements");
        PlayerCosmeticSelection candidate = selected == null ? PlayerCosmeticSelection.none() : selected;
        String background = validatedOrFallback(CosmeticType.BACKGROUND, candidate.backgroundId(), entitlements);
        String prefix = validatedOrFallback(CosmeticType.PREFIX, candidate.prefixId(), entitlements);
        String suffix = validatedOrFallback(CosmeticType.SUFFIX, candidate.suffixId(), entitlements);
        return new PlayerCosmeticSelection(background, prefix, suffix, candidate.animationsEnabled());
    }

    /** Always validates first, so a hand-edited storage file cannot grant a locked cosmetic. */
    public ResolvedTabStyle resolveStyle(
            PlayerCosmeticSelection selected,
            PlayerEntitlements entitlements
    ) {
        PlayerCosmeticSelection safe = validateSelection(selected, entitlements);
        return new ResolvedTabStyle(
                cosmetics.requireBackground(safe.backgroundId()),
                cosmetics.requireModel(CosmeticType.PREFIX, safe.prefixId()),
                cosmetics.requireModel(CosmeticType.SUFFIX, safe.suffixId())
        );
    }

    public ResolvedTabStyle resolveStyle(
            Optional<PlayerCosmeticSelection> stored,
            PlayerEntitlements entitlements
    ) {
        return resolveStyle(resolveSelection(stored, entitlements), entitlements);
    }

    private String validatedOrFallback(
            CosmeticType type,
            String selectedId,
            PlayerEntitlements entitlements
    ) {
        if (isValid(type, selectedId, entitlements)) {
            return normalizeId(selectedId);
        }
        String defaultId = entitlements.highestPrivilege()
                .map(privilege -> privilege.defaultId(type))
                .orElse(Cosmetic.NONE_ID);
        return isValid(type, defaultId, entitlements) ? normalizeId(defaultId) : Cosmetic.NONE_ID;
    }

    private boolean isValid(CosmeticType type, String id, PlayerEntitlements entitlements) {
        String normalized = normalizeId(id);
        return cosmetics.contains(type, normalized) && entitlements.isUnlocked(type, normalized);
    }

    private static Set<String> normalizeGroups(Set<String> values) {
        if (values == null || values.isEmpty()) {
            return Set.of();
        }
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                normalized.add(value.trim().toLowerCase(Locale.ROOT));
            }
        }
        return Set.copyOf(normalized);
    }

    private static String categoryPermission(CosmeticType type) {
        return switch (type) {
            case BACKGROUND -> "qchat.background.*";
            case PREFIX -> "qchat.prefix.*";
            case SUFFIX -> "qchat.suffix.*";
        };
    }

    private static boolean hasLegacyMovedPrefixPermission(
            EntitlementSubject subject,
            CosmeticType type,
            String cosmeticId
    ) {
        return type == CosmeticType.SUFFIX
                && CosmeticSelectionMigration.isMovedPrefix(cosmeticId)
                && (subject.hasPermission("qchat.prefix.*")
                || subject.hasPermission("qchat.prefix." + cosmeticId));
    }

    private static String normalizeId(String value) {
        if (value == null || value.isBlank()) {
            return Cosmetic.NONE_ID;
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean sameCosmetics(PlayerCosmeticSelection first, PlayerCosmeticSelection second) {
        return first.backgroundId().equals(second.backgroundId())
                && first.prefixId().equals(second.prefixId())
                && first.suffixId().equals(second.suffixId());
    }
}
