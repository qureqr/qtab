package dev.tabupgrade.compat;

import me.neznamy.tab.api.TabAPI;
import me.neznamy.tab.api.TabPlayer;
import me.neznamy.tab.api.event.EventBus;
import me.neznamy.tab.api.event.EventHandler;
import me.neznamy.tab.api.event.player.PlayerLoadEvent;
import me.neznamy.tab.api.event.plugin.TabLoadEvent;
import me.neznamy.tab.api.tablist.TabListFormatManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

/** Optional API adapter for NEZNAMY/TAB 6.x. */
final class NeznamyTabPlayerListNamePublisher implements PlayerListNamePublisher {
    private static final String TAB_PLUGIN_NAME = "TAB";
    private static final String EMPTY_PART = "";
    private static final long AUDIT_INTERVAL_NANOS = Duration.ofSeconds(10).toNanos();
    private static final long ERROR_RETRY_NANOS = Duration.ofSeconds(30).toNanos();

    private final Plugin plugin;
    private final EventBus eventBus;
    private final EventHandler<PlayerLoadEvent> playerLoadHandler;
    private final EventHandler<TabLoadEvent> tabLoadHandler;
    private final Object lifecycleLock = new Object();
    private final Map<UUID, PublishedName> publishedNames = new HashMap<>();
    private final Map<UUID, Backend> backends = new HashMap<>();
    private final Map<UUID, Long> nextAudits = new HashMap<>();
    private final Map<UUID, OriginalName> originalBukkitNames = new HashMap<>();
    private final AtomicBoolean failureLogged = new AtomicBoolean();

    private boolean closed;
    private long retryAfterNanos;

    NeznamyTabPlayerListNamePublisher(Plugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        TabAPI api = TabAPI.getInstance();
        EventBus bus = api.getEventBus();
        if (bus == null) {
            throw new IllegalStateException("TAB вернул пустую шину событий EventBus");
        }
        this.eventBus = bus;
        this.playerLoadHandler = this::playerLoaded;
        this.tabLoadHandler = this::tabLoaded;

        this.eventBus.register(PlayerLoadEvent.class, this.playerLoadHandler);
        try {
            this.eventBus.register(TabLoadEvent.class, this.tabLoadHandler);
        } catch (LinkageError | RuntimeException exception) {
            this.eventBus.unregister(this.playerLoadHandler);
            throw exception;
        }
    }

    @Override
    public boolean publish(Player player, Component component) {
        Objects.requireNonNull(player, "player");
        PublishedName name = new PublishedName(
                Objects.requireNonNull(component, "component"),
                TabComponentSerializer.serialize(component)
        );
        synchronized (this.lifecycleLock) {
            if (this.closed) {
                return false;
            }
            UUID uniqueId = player.getUniqueId();
            this.publishedNames.put(uniqueId, name);
            return deliverAndScheduleAudit(player, name, System.nanoTime());
        }
    }

    @Override
    public boolean ensure(Player player) {
        Objects.requireNonNull(player, "player");
        synchronized (this.lifecycleLock) {
            if (this.closed) {
                return false;
            }
            UUID uniqueId = player.getUniqueId();
            PublishedName name = this.publishedNames.get(uniqueId);
            if (name == null) {
                return true;
            }
            long now = System.nanoTime();
            if (now < this.nextAudits.getOrDefault(uniqueId, 0L)) {
                return true;
            }
            return deliverAndScheduleAudit(player, name, now);
        }
    }

    private boolean deliverAndScheduleAudit(Player player, PublishedName name, long now) {
        if (now < this.retryAfterNanos) {
            this.nextAudits.put(player.getUniqueId(), this.retryAfterNanos);
            return true;
        }
        try {
            if (!Bukkit.getPluginManager().isPluginEnabled(TAB_PLUGIN_NAME)) {
                deliverWithBukkit(player, name);
            } else {
                TabAPI api = TabAPI.getInstance();
                TabListFormatManager manager = api.getTabListFormatManager();
                if (manager == null) {
                    deliverWithBukkit(player, name);
                } else {
                    TabPlayer tabPlayer = api.getPlayer(player.getUniqueId());
                    if (tabPlayer == null || !tabPlayer.isLoaded()) {
                        return false;
                    }
                    // Claim ownership before the three independent API calls so
                    // a partial update can still be cleaned up on shutdown.
                    this.backends.put(player.getUniqueId(), Backend.TAB_API);
                    apply(manager, tabPlayer, name);
                }
            }
            this.retryAfterNanos = 0L;
            this.failureLogged.set(false);
            this.nextAudits.put(player.getUniqueId(), now + AUDIT_INTERVAL_NANOS);
            return true;
        } catch (LinkageError | RuntimeException exception) {
            pauseAfterFailure("Не удалось обновить имя в списке игроков через TAB API.", exception, now);
            this.nextAudits.put(player.getUniqueId(), this.retryAfterNanos);
            // Keep the renderer fingerprint: ensure() will retry after the
            // cooldown instead of rebuilding every component every second.
            return true;
        }
    }

    private void deliverWithBukkit(Player player, PublishedName name) {
        UUID uniqueId = player.getUniqueId();
        this.originalBukkitNames.putIfAbsent(uniqueId, new OriginalName(player.playerListName()));
        if (this.backends.get(uniqueId) != Backend.BUKKIT
                || !name.component().equals(player.playerListName())) {
            player.playerListName(name.component());
        }
        this.backends.put(uniqueId, Backend.BUKKIT);
    }

    private static void apply(TabListFormatManager manager, TabPlayer player, PublishedName name) {
        // QChat renders the complete line. TAB's own prefix and suffix must be
        // empty or they would alter the pixel-perfect background width.
        if (!EMPTY_PART.equals(manager.getCustomPrefix(player))) {
            manager.setPrefix(player, EMPTY_PART);
        }
        if (!EMPTY_PART.equals(manager.getCustomSuffix(player))) {
            manager.setSuffix(player, EMPTY_PART);
        }
        if (!name.miniMessage().equals(manager.getCustomName(player))) {
            manager.setName(player, name.miniMessage());
        }
    }

    private void playerLoaded(PlayerLoadEvent event) {
        synchronized (this.lifecycleLock) {
            if (this.closed) {
                return;
            }
            TabPlayer player = event.getPlayer();
            UUID uniqueId = player.getUniqueId();
            this.backends.remove(uniqueId);
            this.nextAudits.remove(uniqueId);
            PublishedName name = this.publishedNames.get(uniqueId);
            if (name == null) {
                return;
            }
            long now = System.nanoTime();
            try {
                TabListFormatManager manager = TabAPI.getInstance().getTabListFormatManager();
                if (manager != null) {
                    this.backends.put(uniqueId, Backend.TAB_API);
                    apply(manager, player, name);
                    this.retryAfterNanos = 0L;
                    this.failureLogged.set(false);
                    this.nextAudits.put(uniqueId, now + AUDIT_INTERVAL_NANOS);
                }
            } catch (LinkageError | RuntimeException exception) {
                pauseAfterFailure("Не удалось восстановить имя QChat после загрузки игрока в TAB.", exception, now);
            }
        }
    }

    private void tabLoaded(TabLoadEvent ignored) {
        synchronized (this.lifecycleLock) {
            if (this.closed) {
                return;
            }
            this.backends.clear();
            this.nextAudits.clear();
            this.retryAfterNanos = 0L;
            long now = System.nanoTime();
            try {
                TabAPI api = TabAPI.getInstance();
                TabListFormatManager manager = api.getTabListFormatManager();
                if (manager == null) {
                    return;
                }
                for (Map.Entry<UUID, PublishedName> entry : this.publishedNames.entrySet()) {
                    TabPlayer player = api.getPlayer(entry.getKey());
                    if (player != null && player.isLoaded()) {
                        this.backends.put(entry.getKey(), Backend.TAB_API);
                        apply(manager, player, entry.getValue());
                        this.nextAudits.put(entry.getKey(), now + AUDIT_INTERVAL_NANOS);
                    }
                }
                this.failureLogged.set(false);
            } catch (LinkageError | RuntimeException exception) {
                pauseAfterFailure("Не удалось восстановить имена QChat после перезагрузки TAB.", exception, now);
            }
        }
    }

    @Override
    public void forget(Player player) {
        Objects.requireNonNull(player, "player");
        synchronized (this.lifecycleLock) {
            UUID uniqueId = player.getUniqueId();
            this.publishedNames.remove(uniqueId);
            this.backends.remove(uniqueId);
            this.nextAudits.remove(uniqueId);
            this.originalBukkitNames.remove(uniqueId);
        }
    }

    @Override
    public String debugState(Player player) {
        Objects.requireNonNull(player, "player");
        synchronized (this.lifecycleLock) {
            if (this.closed) {
                return "TAB API (закрыт)";
            }
            if (System.nanoTime() < this.retryAfterNanos) {
                return "NEZNAMY/TAB API (временно недоступен; повтор запланирован)";
            }
            try {
                if (!Bukkit.getPluginManager().isPluginEnabled(TAB_PLUGIN_NAME)) {
                    return "Bukkit (TAB выключен)";
                }
                TabAPI api = TabAPI.getInstance();
                if (api.getTabListFormatManager() == null) {
                    return "Bukkit (форматирование имён в TAB выключено)";
                }
                TabPlayer tabPlayer = api.getPlayer(player.getUniqueId());
                return tabPlayer != null && tabPlayer.isLoaded()
                        ? "NEZNAMY/TAB API (активен)"
                        : "NEZNAMY/TAB API (ожидание загрузки игрока)";
            } catch (LinkageError | RuntimeException exception) {
                return "NEZNAMY/TAB API (недоступен)";
            }
        }
    }

    @Override
    public void close() {
        synchronized (this.lifecycleLock) {
            if (this.closed) {
                return;
            }
            // Set this before unregistering. Any concurrent callback that was
            // waiting for the lock will now leave without applying stale data.
            this.closed = true;
        }

        unregister(this.playerLoadHandler);
        unregister(this.tabLoadHandler);

        synchronized (this.lifecycleLock) {
            resetOwnedTabValues();
            restoreOriginalBukkitNames();
            this.publishedNames.clear();
            this.backends.clear();
            this.nextAudits.clear();
            this.originalBukkitNames.clear();
        }
    }

    private <E extends me.neznamy.tab.api.event.TabEvent> void unregister(EventHandler<E> handler) {
        try {
            this.eventBus.unregister(handler);
        } catch (LinkageError | RuntimeException exception) {
            warnOnce("Не удалось отменить регистрацию QChat в шине событий TAB.", exception);
        }
    }

    private void resetOwnedTabValues() {
        try {
            if (!Bukkit.getPluginManager().isPluginEnabled(TAB_PLUGIN_NAME)) {
                return;
            }
            TabAPI api = TabAPI.getInstance();
            TabListFormatManager manager = api.getTabListFormatManager();
            if (manager == null) {
                return;
            }
            for (Map.Entry<UUID, PublishedName> entry : this.publishedNames.entrySet()) {
                if (this.backends.get(entry.getKey()) != Backend.TAB_API) {
                    continue;
                }
                TabPlayer player = api.getPlayer(entry.getKey());
                if (player == null || !player.isLoaded()) {
                    continue;
                }
                resetOwnedTabValue(manager, player, entry.getValue());
            }
        } catch (LinkageError | RuntimeException exception) {
            warnOnce("Не удалось сбросить значения QChat в TAB API.", exception);
        }
    }

    private static void resetOwnedTabValue(
            TabListFormatManager manager, TabPlayer player, PublishedName publishedName
    ) {
        if (publishedName.miniMessage().equals(manager.getCustomName(player))) {
            manager.setName(player, null);
        }
        if (EMPTY_PART.equals(manager.getCustomPrefix(player))) {
            manager.setPrefix(player, null);
        }
        if (EMPTY_PART.equals(manager.getCustomSuffix(player))) {
            manager.setSuffix(player, null);
        }
    }

    private void restoreOriginalBukkitNames() {
        for (Map.Entry<UUID, OriginalName> entry : this.originalBukkitNames.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            PublishedName published = this.publishedNames.get(entry.getKey());
            if (player != null && published != null
                    && Objects.equals(player.playerListName(), published.component())) {
                player.playerListName(entry.getValue().component());
            }
        }
    }

    private void pauseAfterFailure(String message, Throwable exception, long now) {
        this.retryAfterNanos = now + ERROR_RETRY_NANOS;
        warnOnce(message + " Повторная попытка через 30 секунд.", exception);
    }

    private void warnOnce(String message, Throwable exception) {
        if (this.failureLogged.compareAndSet(false, true) && this.plugin.isEnabled()) {
            this.plugin.getLogger().log(Level.WARNING, message, exception);
        }
    }

    private enum Backend {
        BUKKIT,
        TAB_API
    }

    private record PublishedName(Component component, String miniMessage) {
    }

    private record OriginalName(Component component) {
    }
}
