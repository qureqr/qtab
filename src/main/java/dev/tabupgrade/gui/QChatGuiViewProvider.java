package dev.tabupgrade.gui;

import org.bukkit.entity.Player;

/** Supplies a fresh, immutable view of cosmetics and player state whenever a menu is rendered. */
@FunctionalInterface
public interface QChatGuiViewProvider {

    QChatGuiView viewFor(Player target);
}
