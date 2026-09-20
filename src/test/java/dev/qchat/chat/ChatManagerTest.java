package dev.qchat.chat;

import dev.qchat.TestProxy;
import dev.qchat.badge.BackgroundBuilder;
import dev.qchat.config.ChatConfig;
import dev.qchat.config.ResourcePackConfig;
import dev.qchat.cosmetic.BackgroundCosmetic;
import dev.qchat.cosmetic.CosmeticType;
import dev.qchat.cosmetic.ModelGlyph;
import dev.qchat.cosmetic.ResolvedTabStyle;
import dev.qchat.font.MinecraftFontMetrics;
import dev.qchat.font.SpaceGlyphs;
import dev.qchat.resourcepack.ResourcePackManager;
import dev.qchat.tab.TabRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.chat.SignedMessage;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class ChatManagerTest {
    private final UUID worldId = UUID.randomUUID();
    private final World world = TestProxy.of(World.class, (name, args) -> name.equals("getUID") ? worldId : null);
    private final ResolvedTabStyle style = new ResolvedTabStyle(BackgroundCosmetic.none(),
            ModelGlyph.none(CosmeticType.PREFIX), ModelGlyph.none(CosmeticType.SUFFIX));
    private final ChatManager chat = manager();

    private ChatManager manager() {
        PluginManager pluginManager = TestProxy.of(PluginManager.class, (name, args) -> null);
        BukkitScheduler scheduler = TestProxy.of(BukkitScheduler.class, (name, args) -> {
            if (name.equals("runTask")) ((Runnable) args[1]).run();
            return null;
        });
        Server server = TestProxy.of(Server.class, (name, args) -> switch (name) {
            case "getPluginManager" -> pluginManager;
            case "getScheduler" -> scheduler;
            default -> null;
        });
        Plugin plugin = TestProxy.of(Plugin.class, (name, args) -> switch (name) {
            case "getServer" -> server;
            case "getLogger" -> Logger.getAnonymousLogger();
            case "isEnabled" -> true;
            default -> null;
        });
        Map<Integer, String> glyphs = new HashMap<>();
        for (int width = 1; width <= 128; width <<= 1) glyphs.put(width, " ");
        SpaceGlyphs spaces = new SpaceGlyphs(Key.key("qchat:spaces"), glyphs, glyphs);
        var pack = new ResourcePackManager(plugin, new ResourcePackConfig(false, UUID.randomUUID(), "", "", false, ""));
        return new ChatManager(plugin, new ChatConfig(true,
                new ChatConfig.Local(true, 100, false, "[L]"), new ChatConfig.Global(true, "!", "[G]"), " : ", "#AAAAAA"),
                new TabRenderer(new MinecraftFontMetrics(), new BackgroundBuilder(spaces), spaces), pack);
    }

    private Player player(double x, boolean allowed) {
        UUID id = UUID.randomUUID();
        return TestProxy.of(Player.class, (name, args) -> switch (name) {
            case "getUniqueId" -> id;
            case "getLocation" -> new Location(world, x, 64, 0);
            case "getWorld" -> world;
            case "isOnline" -> true;
            case "hasPermission" -> allowed;
            default -> null;
        });
    }

    private AsyncChatEvent event(Player source, String message, Audience... viewers) {
        return new AsyncChatEvent(true, source, new HashSet<>(Set.of(viewers)),
                (player, name, text, viewer) -> text, Component.text(message), Component.text(message),
                SignedMessage.system(message, Component.text(message)));
    }

    @Test void globalDoesNotRestoreRecipientsRemovedByOtherPlugins() {
        Player sender = player(0, true), ignored = player(10, true), viewer = player(200, true);
        for (Player player : new Player[]{sender, ignored, viewer}) chat.update(player, style);
        var event = event(sender, "!hello", sender, viewer);
        chat.chat(event);
        assertEquals(Set.of(sender, viewer), event.viewers());
        assertFalse(event.isCancelled());
    }

    @Test void localFiltersBySnapshotAndTeleportUpdatesItImmediately() {
        Player sender = player(0, true), viewer = player(200, true);
        chat.update(sender, style);
        chat.update(viewer, style);
        var before = event(sender, "hello", sender, viewer);
        chat.chat(before);
        assertEquals(Set.of(sender), before.viewers());
        chat.teleport(new PlayerTeleportEvent(viewer, new Location(world, 200, 64, 0), new Location(world, 2, 64, 0)));
        var after = event(sender, "hello", sender, viewer);
        chat.chat(after);
        assertEquals(Set.of(sender, viewer), after.viewers());
    }

    @Test void unknownSenderCannotBypassLocalRouting() {
        Player sender = player(0, true);
        var event = event(sender, "hello", sender);
        chat.chat(event);
        assertTrue(event.isCancelled());
    }

    @Test void missingPermissionAndEmptyGlobalMessageAreRejected() {
        Player sender = player(0, false);
        chat.update(sender, style);
        var denied = event(sender, "hello", sender);
        chat.chat(denied);
        assertTrue(denied.isCancelled());
        var empty = event(sender, "!   ", sender);
        chat.chat(empty);
        assertTrue(empty.isCancelled());
    }
}
