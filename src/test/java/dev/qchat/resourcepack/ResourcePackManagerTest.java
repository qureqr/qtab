package dev.qchat.resourcepack;

import dev.qchat.TestProxy;
import dev.qchat.config.ResourcePackConfig;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ResourcePackManagerTest {
    private final UUID packId = UUID.randomUUID();
    private final Player alice = player();
    private final Player bob = player();

    private static Player player() {
        UUID id = UUID.randomUUID();
        return TestProxy.of(Player.class, (name, args) -> switch (name) {
            case "getUniqueId" -> id;
            case "hasResourcePack" -> true;
            default -> null;
        });
    }

    private ResourcePackManager manager(boolean enabled, Set<UUID> loaded) {
        Server server = TestProxy.of(Server.class, (name, args) -> null);
        Plugin plugin = TestProxy.of(Plugin.class, (name, args) -> name.equals("getServer") ? server : null);
        return new ResourcePackManager(plugin, new ResourcePackConfig(enabled, packId,
                enabled ? "https://example.test/qchat.zip" : "", enabled ? "0".repeat(40) : "", false, ""), loaded);
    }

    @Test void sharedTabRequiresEveryViewerWhileChatCanRenderIndividually() {
        var packs = manager(false, Set.of(alice.getUniqueId()));
        assertTrue(packs.canRender(alice));
        assertFalse(packs.canRenderToAll(List.of(alice, bob)));
        packs.status(new PlayerResourcePackStatusEvent(bob, packId, PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED));
        assertTrue(packs.canRenderToAll(List.of(alice, bob)));
        packs.status(new PlayerResourcePackStatusEvent(bob, packId, PlayerResourcePackStatusEvent.Status.DISCARDED));
        assertFalse(packs.canRenderToAll(List.of(alice, bob)));
        assertTrue(packs.canRenderToAll(List.of(alice)));
    }

    @Test void unrelatedLoadedPackCannotEnableQChatGraphics() {
        var packs = manager(false, Set.of());
        packs.send(alice); // Generic hasResourcePack=true is insufficient without our server pack ID.
        packs.status(new PlayerResourcePackStatusEvent(alice, UUID.randomUUID(), PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED));
        assertFalse(packs.canRender(alice));
    }

    @Test void resendingPackRequiresFreshSuccessAndQuitRemovesState() {
        var packs = manager(true, Set.of(alice.getUniqueId()));
        packs.send(alice);
        assertFalse(packs.canRender(alice));
        packs.status(new PlayerResourcePackStatusEvent(alice, packId, PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED));
        assertTrue(packs.canRender(alice));
        packs.forget(alice);
        assertTrue(packs.loadedPlayers().isEmpty());
    }
}
