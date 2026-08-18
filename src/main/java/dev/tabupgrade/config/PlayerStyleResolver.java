package dev.tabupgrade.config;
import dev.tabupgrade.tab.PlayerTabProfile;import org.bukkit.entity.Player;
public final class PlayerStyleResolver {
 private final PlayerTabProfile defaults;public PlayerStyleResolver(PlayerTabProfile defaults){this.defaults=defaults;}
 public PlayerTabProfile resolve(Player p){String badge=p.hasPermission("customtab.badge.orange")?"orange":defaults.badge();String left=p.hasPermission("customtab.icon.left.bread")?"bread":defaults.leftIcon();String right=p.hasPermission("customtab.icon.right.heart")?"heart":defaults.rightIcon();return new PlayerTabProfile(badge,left,right);}
}
