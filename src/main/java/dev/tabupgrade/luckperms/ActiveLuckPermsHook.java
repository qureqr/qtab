package dev.tabupgrade.luckperms;

import dev.tabupgrade.privilege.EntitlementSubject;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.event.EventBus;
import net.luckperms.api.event.EventSubscription;
import net.luckperms.api.event.context.ContextUpdateEvent;
import net.luckperms.api.event.group.GroupDataRecalculateEvent;
import net.luckperms.api.event.user.UserDataRecalculateEvent;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.platform.PlayerAdapter;
import net.luckperms.api.query.QueryOptions;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.stream.Collectors;

final class ActiveLuckPermsHook implements LuckPermsHook {
    private final PlayerAdapter<Player> playerAdapter;
    private final MainThreadRefreshQueue refreshQueue;
    private final List<EventSubscription<?>> subscriptions;
    private final AtomicBoolean closed = new AtomicBoolean();

    static LuckPermsHook create(
            Plugin plugin,
            Consumer<UUID> refreshPlayer,
            Runnable refreshAllOnline
    ) {
        RegisteredServiceProvider<LuckPerms> registration =
                Bukkit.getServicesManager().getRegistration(LuckPerms.class);
        if (registration == null) {
            plugin.getLogger().warning(
                    "LuckPerms включён, но не зарегистрировал свой API-сервис; "
                            + "косметика, выдаваемая через LuckPerms, останется заблокированной."
            );
            return NoOpLuckPermsHook.INSTANCE;
        }

        return new ActiveLuckPermsHook(
                plugin,
                registration.getProvider(),
                refreshPlayer,
                refreshAllOnline
        );
    }

    private ActiveLuckPermsHook(
            Plugin plugin,
            LuckPerms api,
            Consumer<UUID> refreshPlayer,
            Runnable refreshAllOnline
    ) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(api, "api");

        this.playerAdapter = api.getPlayerAdapter(Player.class);
        this.refreshQueue = new MainThreadRefreshQueue(
                plugin,
                refreshPlayer,
                refreshAllOnline
        );

        EventBus eventBus = api.getEventBus();
        List<EventSubscription<?>> registered = new ArrayList<>(3);
        try {
            registered.add(eventBus.subscribe(
                    plugin,
                    UserDataRecalculateEvent.class,
                    event -> this.refreshQueue.enqueuePlayer(event.getUser().getUniqueId())
            ));
            registered.add(eventBus.subscribe(
                    plugin,
                    GroupDataRecalculateEvent.class,
                    event -> this.refreshQueue.enqueueAll()
            ));
            registered.add(eventBus.subscribe(
                    plugin,
                    ContextUpdateEvent.class,
                    event -> event.getSubject(Player.class)
                            .ifPresent(player -> this.refreshQueue.enqueuePlayer(player.getUniqueId()))
            ));
        } catch (LinkageError | RuntimeException exception) {
            registered.forEach(EventSubscription::close);
            this.refreshQueue.close();
            throw exception;
        }
        this.subscriptions = List.copyOf(registered);
    }

    @Override
    public boolean isAvailable() {
        return !this.closed.get();
    }

    @Override
    public EntitlementSubject subject(Player player) {
        Objects.requireNonNull(player, "player");
        if (this.closed.get() || !player.isOnline()) {
            return NoOpLuckPermsHook.emptySubject();
        }

        User user = this.playerAdapter.getUser(player);
        QueryOptions queryOptions = this.playerAdapter.getQueryOptions(player);
        Set<String> groups = user.getInheritedGroups(queryOptions).stream()
                .map(Group::getName)
                .collect(Collectors.toUnmodifiableSet());

        return new LuckPermsEntitlementSubject(
                groups,
                user.getCachedData().getPermissionData(queryOptions)
        );
    }

    @Override
    public void close() {
        if (!this.closed.compareAndSet(false, true)) {
            return;
        }

        this.refreshQueue.close();
        for (EventSubscription<?> subscription : this.subscriptions) {
            subscription.close();
        }
    }

    /**
     * Thread-safe next-tick buffer. LuckPerms user/group events normally arrive
     * asynchronously, while the consumers are expected to touch Bukkit state.
     */
    private static final class MainThreadRefreshQueue implements AutoCloseable {
        private final Plugin plugin;
        private final Consumer<UUID> refreshPlayer;
        private final Runnable refreshAllOnline;
        private final Object lock = new Object();
        private final Set<UUID> pendingPlayers = new HashSet<>();

        private boolean pendingAll;
        private boolean taskScheduled;
        private volatile boolean closed;

        private MainThreadRefreshQueue(
                Plugin plugin,
                Consumer<UUID> refreshPlayer,
                Runnable refreshAllOnline
        ) {
            this.plugin = Objects.requireNonNull(plugin, "plugin");
            this.refreshPlayer = Objects.requireNonNull(refreshPlayer, "refreshPlayer");
            this.refreshAllOnline = Objects.requireNonNull(refreshAllOnline, "refreshAllOnline");
        }

        void enqueuePlayer(UUID uniqueId) {
            Objects.requireNonNull(uniqueId, "uniqueId");
            boolean schedule;
            synchronized (this.lock) {
                if (this.closed) {
                    return;
                }
                if (!this.pendingAll) {
                    this.pendingPlayers.add(uniqueId);
                }
                schedule = markScheduledIfNeeded();
            }
            if (schedule) {
                scheduleTask();
            }
        }

        void enqueueAll() {
            boolean schedule;
            synchronized (this.lock) {
                if (this.closed) {
                    return;
                }
                this.pendingAll = true;
                this.pendingPlayers.clear();
                schedule = markScheduledIfNeeded();
            }
            if (schedule) {
                scheduleTask();
            }
        }

        private boolean markScheduledIfNeeded() {
            if (this.taskScheduled) {
                return false;
            }
            this.taskScheduled = true;
            return true;
        }

        private void scheduleTask() {
            try {
                Bukkit.getScheduler().runTask(this.plugin, this::flush);
            } catch (RuntimeException exception) {
                synchronized (this.lock) {
                    this.taskScheduled = false;
                }
                if (!this.closed && this.plugin.isEnabled()) {
                    this.plugin.getLogger().log(
                            Level.WARNING,
                            "Не удалось запланировать обновление TAB после события LuckPerms.",
                            exception
                    );
                }
            }
        }

        private void flush() {
            boolean refreshAll;
            Set<UUID> players;
            synchronized (this.lock) {
                if (this.closed) {
                    this.taskScheduled = false;
                    this.pendingAll = false;
                    this.pendingPlayers.clear();
                    return;
                }

                refreshAll = this.pendingAll;
                players = Set.copyOf(this.pendingPlayers);
                this.pendingAll = false;
                this.pendingPlayers.clear();
            }

            try {
                if (refreshAll) {
                    invokeRefreshAll();
                } else {
                    players.forEach(this::invokeRefreshPlayer);
                }
            } finally {
                boolean reschedule;
                synchronized (this.lock) {
                    this.taskScheduled = false;
                    reschedule = !this.closed
                            && (this.pendingAll || !this.pendingPlayers.isEmpty());
                    if (reschedule) {
                        this.taskScheduled = true;
                    }
                }
                if (reschedule) {
                    scheduleTask();
                }
            }
        }

        private void invokeRefreshAll() {
            try {
                this.refreshAllOnline.run();
            } catch (RuntimeException exception) {
                this.plugin.getLogger().log(
                        Level.SEVERE,
                        "Ошибка при обновлении всех игроков после события LuckPerms.",
                        exception
                );
            }
        }

        private void invokeRefreshPlayer(UUID uniqueId) {
            try {
                this.refreshPlayer.accept(uniqueId);
            } catch (RuntimeException exception) {
                this.plugin.getLogger().log(
                        Level.SEVERE,
                        "Ошибка обновления LuckPerms для игрока " + uniqueId + '.',
                        exception
                );
            }
        }

        @Override
        public void close() {
            synchronized (this.lock) {
                if (this.closed) {
                    return;
                }
                this.closed = true;
                this.pendingAll = false;
                this.pendingPlayers.clear();
            }
        }
    }
}
