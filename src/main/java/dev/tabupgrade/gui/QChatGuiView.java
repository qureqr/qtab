package dev.tabupgrade.gui;

import dev.tabupgrade.cosmetic.Cosmetic;
import dev.tabupgrade.cosmetic.CosmeticRegistry;
import dev.tabupgrade.cosmetic.CosmeticType;
import dev.tabupgrade.cosmetic.PlayerCosmeticSelection;
import dev.tabupgrade.privilege.PlayerEntitlements;

import java.util.Objects;

/** Immutable input used to render one revision of the QChat GUI. */
public record QChatGuiView(
        CosmeticRegistry cosmetics,
        PlayerCosmeticSelection selection,
        PlayerEntitlements entitlements,
        boolean showLockedCosmetics
) {
    public QChatGuiView {
        Objects.requireNonNull(cosmetics, "cosmetics");
        selection = selection == null ? PlayerCosmeticSelection.none() : selection;
        Objects.requireNonNull(entitlements, "entitlements");
    }

    public boolean isSelected(Cosmetic cosmetic) {
        Objects.requireNonNull(cosmetic, "cosmetic");
        return selection.selected(cosmetic.type()).equals(cosmetic.id());
    }

    public boolean isUnlocked(Cosmetic cosmetic) {
        Objects.requireNonNull(cosmetic, "cosmetic");
        return entitlements.isUnlocked(cosmetic.type(), cosmetic.id());
    }

    public String selectedId(CosmeticType type) {
        return selection.selected(Objects.requireNonNull(type, "type"));
    }
}
