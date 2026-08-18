package dev.tabupgrade.gui;

import dev.tabupgrade.cosmetic.CosmeticType;
import org.bukkit.entity.Player;

/**
 * Applies a cosmetic choice made in the QChat inventory.
 *
 * <p>The implementation is the authoritative security boundary: it must re-check both the
 * viewer's ability to edit the target and the target's current entitlement before saving.</p>
 */
@FunctionalInterface
public interface CosmeticSelectionHandler {

    /**
     * @return {@code true} only when the choice was accepted and the current view may be refreshed
     */
    boolean select(Player viewer, Player target, CosmeticType type, String cosmeticId);
}
