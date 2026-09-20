package dev.qchat.gui;

import dev.qchat.cosmetic.Cosmetic;
import dev.qchat.cosmetic.CosmeticRegistry;
import dev.qchat.cosmetic.CosmeticType;
import dev.qchat.cosmetic.PlayerCosmeticSelection;
import dev.qchat.privilege.PlayerEntitlements;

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
