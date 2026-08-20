package dev.tabupgrade.chat;

import dev.tabupgrade.config.ChatConfig;
import dev.tabupgrade.cosmetic.ResolvedTabStyle;
import dev.tabupgrade.resourcepack.ResourcePackManager;
import dev.tabupgrade.tab.TabRenderer;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.logging.Level;

/**
 * Paper chat integration that preserves the renderer installed by EssentialsXChat.
 *
 * <p>Authorized immutable styles are published by the main-thread TAB update path.
 * AsyncChatEvent never queries permissions or storage and decorates the exact display-name
 * component supplied for the current message.</p>
 */
public final class ChatManager implements Listener, AutoCloseable {
    private final Plugin plugin;
    private final boolean enabled;
    private final TabRenderer renderer;
    private final ResourcePackManager packs;
    private final ConcurrentMap<UUID, ResolvedTabStyle> styles = new ConcurrentHashMap<>();
    private final Set<UUID> warnedFailures = ConcurrentHashMap.newKeySet();
    private final boolean essentials;
    private final boolean essentialsChat;
    private volatile boolean closed;

    public ChatManager(
            Plugin plugin,
            ChatConfig config,
            TabRenderer renderer,
            ResourcePackManager packs
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.enabled = Objects.requireNonNull(config, "config").enabled();
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        this.packs = Objects.requireNonNull(packs, "packs");
        this.essentials = plugin.getServer().getPluginManager().isPluginEnabled("Essentials");
        this.essentialsChat = plugin.getServer().getPluginManager().isPluginEnabled("EssentialsChat");
        warnAboutLegacyEssentialsChat();
    }

    /** Must be called from the main thread. */
    public void update(Player player, ResolvedTabStyle style) {
        if (!enabled || closed || !player.isOnline()) return;
        styles.put(player.getUniqueId(), Objects.requireNonNull(style, "style"));
    }

    public void forget(UUID playerId) {
        styles.remove(playerId);
        warnedFailures.remove(playerId);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void chat(AsyncChatEvent event) {
        if (!enabled || closed) return;
        UUID playerId = event.getPlayer().getUniqueId();
        ResolvedTabStyle style = styles.get(playerId);
        if (style == null) return;
        ChatRenderer delegate = event.renderer();
        if (delegate instanceof QChatChatRenderer) return;
        event.renderer(new QChatChatRenderer(
                delegate,
                displayName -> new ChatNameDecoration(
                        renderer.renderDisplayName(displayName, style),
                        renderer.fallbackDisplayName(displayName, style)
                ),
                packs::canRender,
                exception -> reportFailure(playerId, exception)
        ));
    }

    public String debugState(Player player) {
        if (!enabled) return "выключен в config.yml";
        String integration = essentialsChat
                ? "EssentialsXChat (Paper ChatRenderer)"
                : essentials ? "Paper ChatRenderer + EssentialsX nickname" : "Paper ChatRenderer";
        return integration + ", снимок="
                + (styles.containsKey(player.getUniqueId()) ? "готов" : "ожидается");
    }

    @Override
    public void close() {
        closed = true;
        styles.clear();
        warnedFailures.clear();
    }

    private void warnAboutLegacyEssentialsChat() {
        if (!enabled || !essentialsChat) return;
        var core = plugin.getServer().getPluginManager().getPlugin("Essentials");
        if (core instanceof JavaPlugin javaPlugin
                && !javaPlugin.getConfig().getBoolean("chat.paper-chat-events", true)) {
            plugin.getLogger().warning(
                    "QChat: EssentialsXChat использует legacy-чат. Установите chat.paper-chat-events: true "
                            + "в plugins/Essentials/config.yml и полностью перезапустите сервер, "
                            + "иначе custom-font косметика в чате недоступна."
            );
        }
    }

    private void reportFailure(UUID playerId, RuntimeException exception) {
        if (warnedFailures.add(playerId)) {
            plugin.getLogger().log(Level.WARNING,
                    "QChat: не удалось оформить имя в чате для " + playerId
                            + "; в этом сообщении используется исходное display name.", exception);
        }
    }
}
