package dev.tabupgrade.privilege;

import dev.tabupgrade.cosmetic.BackgroundCosmetic;
import dev.tabupgrade.cosmetic.CosmeticRegistry;
import dev.tabupgrade.cosmetic.CosmeticType;
import dev.tabupgrade.cosmetic.GlyphAsset;
import dev.tabupgrade.cosmetic.ModelGlyph;
import dev.tabupgrade.cosmetic.PlayerCosmeticSelection;
import dev.tabupgrade.cosmetic.ResolvedTabStyle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrivilegeResolverTest {
    private CosmeticRegistry cosmetics;
    private PrivilegeRegistry privileges;
    private PrivilegeResolver resolver;

    @BeforeEach
    void setUp() {
        List<BackgroundCosmetic> backgrounds = List.of(
                background("green", 0xE100),
                background("blue", 0xE110),
                background("admin_red", 0xE120),
                background("permission_only", 0xE130)
        );
        List<ModelGlyph> models = List.of(
                model("vip", CosmeticType.PREFIX, 0xE200),
                model("admin", CosmeticType.PREFIX, 0xE201),
                model("crown", CosmeticType.PREFIX, 0xE202),
                model("flame", CosmeticType.SUFFIX, 0xE300),
                model("pentagram", CosmeticType.SUFFIX, 0xE301)
        );
        cosmetics = new CosmeticRegistry(backgrounds, models);

        PrivilegeDefinition defaultRole = privilege(
                "default", 0, Set.of("default"), Set.of(), Set.of(), Set.of(), PlayerCosmeticSelection.none()
        );
        PrivilegeDefinition vip = privilege(
                "vip", 10, Set.of("vip"), Set.of("green", "blue"), Set.of("vip"), Set.of(),
                new PlayerCosmeticSelection("green", "vip", "none")
        );
        PrivilegeDefinition admin = privilege(
                "admin", 100, Set.of("admin"), Set.of("admin_red"), Set.of("admin", "crown"), Set.of("flame"),
                new PlayerCosmeticSelection("admin_red", "admin", "none")
        );
        privileges = new PrivilegeRegistry(List.of(defaultRole, vip, admin), cosmetics);
        resolver = new PrivilegeResolver(cosmetics, privileges);
    }

    @Test
    void choosesHighestPriorityAndUnionsEveryMatchingPrivilege() {
        PlayerEntitlements result = resolver.resolve(subject(Set.of("default", "vip", "admin"), Set.of()));

        assertEquals("admin", result.highestPrivilege().orElseThrow().id());
        assertTrue(result.backgrounds().containsAll(Set.of("none", "green", "blue", "admin_red")));
        assertTrue(result.prefixes().containsAll(Set.of("none", "vip", "admin", "crown")));
        assertTrue(result.suffixes().containsAll(Set.of("none", "flame")));
    }

    @Test
    void directEffectivePermissionUnlocksCosmeticWithoutAGroup() {
        PlayerEntitlements allowed = resolver.resolve(subject(
                Set.of("default"), Set.of("qchat.background.permission_only")
        ));
        PlayerEntitlements denied = resolver.resolve(subject(Set.of("default"), Set.of()));

        assertTrue(allowed.isUnlocked(CosmeticType.BACKGROUND, "permission_only"));
        assertFalse(denied.isUnlocked(CosmeticType.BACKGROUND, "permission_only"));
    }

    @Test
    void operatorUnlocksEveryCosmeticEvenWithoutGroupsOrPermissionNodes() {
        EntitlementSubject operator = new EntitlementSubject() {
            @Override
            public Set<String> effectiveGroups() {
                return Set.of();
            }

            @Override
            public boolean hasPermission(String permission) {
                return false;
            }

            @Override
            public boolean hasAllCosmetics() {
                return true;
            }
        };

        PlayerEntitlements result = resolver.resolve(operator);

        assertTrue(result.backgrounds().containsAll(
                cosmetics.backgrounds().stream().map(BackgroundCosmetic::id).toList()));
        assertTrue(result.prefixes().containsAll(
                cosmetics.prefixes().stream().map(ModelGlyph::id).toList()));
        assertTrue(result.suffixes().containsAll(
                cosmetics.suffixes().stream().map(ModelGlyph::id).toList()));
    }

    @Test
    void legacyPrefixWildcardAlsoUnlocksMovedSuffixes() {
        PlayerEntitlements result = resolver.resolve(subject(Set.of(), Set.of("qchat.prefix.*")));

        assertTrue(result.prefixes().containsAll(
                cosmetics.prefixes().stream().map(ModelGlyph::id).toList()));
        assertEquals(Set.of("none"), result.backgrounds());
        assertEquals(Set.of("none", "flame", "pentagram"), result.suffixes());
    }

    @Test
    void legacyIndividualPrefixPermissionUnlocksMatchingMovedSuffix() {
        PlayerEntitlements result = resolver.resolve(subject(
                Set.of(), Set.of("qchat.prefix.pentagram")
        ));

        assertTrue(result.isUnlocked(CosmeticType.SUFFIX, "pentagram"));
        assertFalse(result.isUnlocked(CosmeticType.SUFFIX, "flame"));
    }

    @Test
    void invalidSelectionFallsBackAfterAdminRemoval() {
        PlayerEntitlements afterRemoval = resolver.resolve(subject(Set.of("default", "vip"), Set.of()));
        PlayerCosmeticSelection oldAdminChoice = new PlayerCosmeticSelection("admin_red", "admin", "flame");

        PlayerCosmeticSelection repaired = resolver.validateSelection(oldAdminChoice, afterRemoval);

        assertEquals(new PlayerCosmeticSelection("green", "vip", "none"), repaired);
        ResolvedTabStyle style = resolver.resolveStyle(oldAdminChoice, afterRemoval);
        assertEquals(repaired, style.selection());
    }

    @Test
    void newAdminGetsDefaultsButExplicitValidNoneIsPreserved() {
        PlayerEntitlements admin = resolver.resolve(subject(Set.of("default", "admin"), Set.of()));

        assertEquals(
                new PlayerCosmeticSelection("admin_red", "admin", "none"),
                resolver.resolveSelection(Optional.empty(), admin)
        );
        assertEquals(
                PlayerCosmeticSelection.none(),
                resolver.resolveSelection(Optional.of(PlayerCosmeticSelection.none()), admin)
        );
    }

    @Test
    void promotionReplacesTheOldUntouchedPresetWithTheNewHighestPreset() {
        PlayerEntitlements before = resolver.resolve(subject(Set.of("default", "vip"), Set.of()));
        PlayerEntitlements after = resolver.resolve(subject(Set.of("default", "vip", "admin"), Set.of()));
        PlayerCosmeticSelection oldPreset = resolver.defaultSelection(before);

        assertEquals(
                new PlayerCosmeticSelection("admin_red", "admin", "none"),
                resolver.reconcileSelection(oldPreset, before, after)
        );
    }

    @Test
    void promotionPreservesAValidCustomChoice() {
        PlayerEntitlements before = resolver.resolve(subject(Set.of("default", "vip"), Set.of()));
        PlayerEntitlements after = resolver.resolve(subject(Set.of("default", "vip", "admin"), Set.of()));
        PlayerCosmeticSelection custom = new PlayerCosmeticSelection("blue", "vip", "none");

        assertEquals(custom, resolver.reconcileSelection(custom, before, after));
    }

    @Test
    void validationAndPromotionPreserveDisabledAnimations() {
        PlayerEntitlements before = resolver.resolve(subject(Set.of("default", "vip"), Set.of()));
        PlayerEntitlements after = resolver.resolve(subject(Set.of("default", "vip", "admin"), Set.of()));
        PlayerCosmeticSelection oldPreset = resolver.defaultSelection(before).withAnimationsEnabled(false);

        PlayerCosmeticSelection promoted = resolver.reconcileSelection(oldPreset, before, after);

        assertEquals("admin_red", promoted.backgroundId());
        assertEquals("admin", promoted.prefixId());
        assertFalse(promoted.animationsEnabled());
        assertFalse(resolver.validateSelection(promoted, after).animationsEnabled());
    }

    @Test
    void equalPriorityUsesLexicallySmallestId() {
        PrivilegeDefinition zebra = privilege(
                "zebra", 200, Set.of("staff"), Set.of(), Set.of(), Set.of(), PlayerCosmeticSelection.none()
        );
        PrivilegeDefinition alpha = privilege(
                "alpha", 200, Set.of("staff"), Set.of(), Set.of(), Set.of(), PlayerCosmeticSelection.none()
        );
        PrivilegeResolver tiedResolver = new PrivilegeResolver(
                cosmetics, new PrivilegeRegistry(List.of(zebra, alpha), cosmetics)
        );

        PlayerEntitlements result = tiedResolver.resolve(subject(Set.of("staff"), Set.of()));
        assertEquals("alpha", result.highestPrivilege().orElseThrow().id());
    }

    private static PrivilegeDefinition privilege(
            String id,
            int priority,
            Set<String> groups,
            Set<String> backgrounds,
            Set<String> prefixes,
            Set<String> suffixes,
            PlayerCosmeticSelection defaults
    ) {
        return new PrivilegeDefinition(
                id, title(id), priority, groups, backgrounds, prefixes, suffixes, defaults
        );
    }

    private static EntitlementSubject subject(Set<String> groups, Set<String> permissions) {
        return new EntitlementSubject() {
            @Override
            public Set<String> effectiveGroups() {
                return groups;
            }

            @Override
            public boolean hasPermission(String permission) {
                return permissions.contains(permission);
            }
        };
    }

    private static BackgroundCosmetic background(String id, int baseCodePoint) {
        LinkedHashMap<Integer, GlyphAsset> segments = new LinkedHashMap<>();
        int[] widths = {1, 2, 4, 8};
        for (int index = 0; index < widths.length; index++) {
            int width = widths[index];
            segments.put(width, asset(baseCodePoint + index + 2, width, width + 1));
        }
        return new BackgroundCosmetic(
                id, title(id), "qchat.background." + id,
                asset(baseCodePoint, 3, 4), 3, segments,
                asset(baseCodePoint + 1, 3, 4), 3,
                4, 4, "#FFFFFF", 0, 0, "RED_DYE"
        );
    }

    private static ModelGlyph model(String id, CosmeticType type, int codePoint) {
        return new ModelGlyph(
                id, type, title(id), "qchat." + type.name().toLowerCase() + "." + id,
                asset(codePoint, 12, 13), 2, 2, "NETHER_STAR", "[" + title(id) + "]"
        );
    }

    private static GlyphAsset asset(int codePoint, int textureWidth, int advanceWidth) {
        return new GlyphAsset(
                "qchat:tab", new String(Character.toChars(codePoint)),
                "font/glyph_" + Integer.toHexString(codePoint) + ".png",
                textureWidth, advanceWidth, 9, 11
        );
    }

    private static String title(String value) {
        return Character.toUpperCase(value.charAt(0)) + value.substring(1).replace('_', ' ');
    }
}
