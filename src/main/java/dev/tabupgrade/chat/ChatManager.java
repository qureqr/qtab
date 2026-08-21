package dev.tabupgrade.chat;

import dev.tabupgrade.config.ChatConfig;
import dev.tabupgrade.animation.GlitchAnimationFrames;
import dev.tabupgrade.cosmetic.ResolvedTabStyle;
import dev.tabupgrade.resourcepack.ResourcePackManager;
import dev.tabupgrade.tab.TabRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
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

/** Owns QChat LOCAL/GLOBAL routing without reading unsafe Bukkit state from AsyncChatEvent. */
public final class ChatManager implements Listener, AutoCloseable {
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final Component CONSOLE_LOCAL = marker(Component.text("[LOCAL]", NamedTextColor.GRAY));
    private static final Component CONSOLE_GLOBAL = marker(Component.text("[GLOBAL]", NamedTextColor.GOLD));

    private final Plugin plugin;
    private final ChatConfig config;
    private final TabRenderer renderer;
    private final ResourcePackManager packs;
    private final ConcurrentMap<UUID, OnlineProfile> profiles = new ConcurrentHashMap<>();
    private final Set<UUID> warnedFailures = ConcurrentHashMap.newKeySet();
    private final Audience console;
    private final Component localMarker;
    private final Component globalMarker;
    private final Component separator;
    private final TextColor messageColor;
    private final boolean essentials;
    private final boolean essentialsChat;
    private volatile boolean closed;

    public ChatManager(Plugin plugin, ChatConfig config, TabRenderer renderer, ResourcePackManager packs) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.config = Objects.requireNonNull(config, "config");
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        this.packs = Objects.requireNonNull(packs, "packs");
        this.console = plugin.getServer().getConsoleSender();
        this.localMarker = config.local().showMarker()
                ? marker(MINI_MESSAGE.deserialize(config.local().marker()))
                : Component.empty();
        this.globalMarker = marker(MINI_MESSAGE.deserialize(config.global().marker()));
        this.separator = MINI_MESSAGE.deserialize(config.separator());
        TextColor parsedColor = TextColor.fromHexString(config.messageColor());
        if (parsedColor == null) {
            throw new IllegalArgumentException(
                    "chat.message-color должен быть цветом формата #RRGGBB: " + config.messageColor());
        }
        this.messageColor = parsedColor;
        this.essentials = plugin.getServer().getPluginManager().isPluginEnabled("Essentials");
        this.essentialsChat = plugin.getServer().getPluginManager().isPluginEnabled("EssentialsChat");
        warnAboutLegacyEssentialsChat();
    }

    /** Captures every Bukkit-dependent field on the main thread. */
    public void update(Player player, ResolvedTabStyle style) {
        update(player, style, GlitchAnimationFrames.staticFrames());
    }

    /** Captures every Bukkit-dependent field and the current send-time animation frame. */
    public void update(Player player, ResolvedTabStyle style, GlitchAnimationFrames frames) {
        if (!config.enabled() || closed || !player.isOnline()) return;
        Location location = player.getLocation();
        UUID playerId = player.getUniqueId();
        profiles.put(playerId, new OnlineProfile(
                new ChatParticipant(
                        playerId, player.getWorld().getUID(),
                        location.getX(), location.getY(), location.getZ()
                ),
                Objects.requireNonNull(style, "style"),
                Objects.requireNonNull(frames, "frames"),
                player,
                allowed(player, "qchat.chat.local"),
                allowed(player, "qchat.chat.global")
        ));
    }

    public void forget(UUID playerId) {
        profiles.remove(playerId);
        warnedFailures.remove(playerId);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void chat(AsyncChatEvent event) {
        if (!config.enabled() || closed) return;
        UUID playerId = event.getPlayer().getUniqueId();
        OnlineProfile source = profiles.get(playerId);
        if (source == null) return;

        String rawMessage = PLAIN.serialize(event.message());
        var parsed = ChatRouting.parse(rawMessage, config.global().trigger());
        if (parsed.isEmpty()) {
            reject(event, "После символа глобального чата нужно написать сообщение.");
            return;
        }
        ParsedChatMessage message = parsed.orElseThrow();
        if (!modeEnabled(message.mode())) {
            reject(event, message.mode() == ChatMode.GLOBAL
                    ? "Глобальный чат сейчас отключён."
                    : "Локальный чат сейчас отключён.");
            return;
        }
        if (!source.allowed(message.mode())) {
            reject(event, "У вас нет права писать в этот канал чата.");
            return;
        }

        if (message.mode() == ChatMode.GLOBAL) {
            routeGlobal(event);
        } else {
            routeLocal(event, source);
        }
        event.message(Component.text(message.text(), messageColor));
        Component playerMarker = message.mode() == ChatMode.GLOBAL ? globalMarker : localMarker;
        Component consoleMarker = message.mode() == ChatMode.GLOBAL ? CONSOLE_GLOBAL : CONSOLE_LOCAL;
        ResolvedTabStyle style = source.style();
        event.renderer(new QChatChatRenderer(
                displayName -> new ChatNameDecoration(
                        renderer.renderDisplayName(displayName, style, source.frames()),
                        renderer.fallbackDisplayName(displayName, style)
                ),
                packs::canRender,
                playerMarker,
                consoleMarker,
                separator,
                exception -> reportFailure(playerId, exception)
        ));
    }

    public String debugState(Player player) {
        if (!config.enabled()) return "выключен в config.yml";
        String integration = essentialsChat
                ? "QChat LOCAL/GLOBAL + EssentialsX nickname"
                : essentials ? "QChat LOCAL/GLOBAL + EssentialsX" : "QChat LOCAL/GLOBAL";
        return integration + ", радиус=" + config.local().radius() + ", снимок="
                + (profiles.containsKey(player.getUniqueId()) ? "готов" : "ожидается");
    }

    @Override
    public void close() {
        closed = true;
        profiles.clear();
        warnedFailures.clear();
    }

    private void routeLocal(AsyncChatEvent event, OnlineProfile source) {
        event.viewers().removeIf(audience -> {
            if (!(audience instanceof Player player)) return false;
            OnlineProfile viewer = profiles.get(player.getUniqueId());
            return viewer == null || !ChatRouting.isLocalViewer(
                    source.position(), viewer.position(), config.local().radiusSquared());
        });
        event.viewers().add(console);
    }

    private void routeGlobal(AsyncChatEvent event) {
        event.viewers().removeIf(Player.class::isInstance);
        profiles.values().forEach(profile -> event.viewers().add(profile.player()));
        event.viewers().add(console);
    }

    private boolean modeEnabled(ChatMode mode) {
        return mode == ChatMode.GLOBAL ? config.global().enabled() : config.local().enabled();
    }

    private void reject(AsyncChatEvent event, String reason) {
        event.setCancelled(true);
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!closed && player.isOnline()) {
                player.sendMessage(Component.text(reason, NamedTextColor.RED));
            }
        });
    }

    private static boolean allowed(Player player, String permission) {
        return player.isOp() || player.hasPermission("qchat.admin") || player.hasPermission(permission);
    }

    private static Component marker(Component component) {
        return component.append(Component.space());
    }

    private void warnAboutLegacyEssentialsChat() {
        if (!config.enabled() || !essentialsChat) return;
        var core = plugin.getServer().getPluginManager().getPlugin("Essentials");
        if (core instanceof JavaPlugin javaPlugin
                && !javaPlugin.getConfig().getBoolean("chat.paper-chat-events", true)) {
            plugin.getLogger().warning(
                    "QChat: EssentialsXChat использует legacy-чат. Установите chat.paper-chat-events: true "
                            + "в plugins/Essentials/config.yml и полностью перезапустите сервер."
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

    private record OnlineProfile(
            ChatParticipant position,
            ResolvedTabStyle style,
            GlitchAnimationFrames frames,
            Player player,
            boolean localAllowed,
            boolean globalAllowed
    ) {
        private boolean allowed(ChatMode mode) {
            return mode == ChatMode.GLOBAL ? globalAllowed : localAllowed;
        }
    }
}
