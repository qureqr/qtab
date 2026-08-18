package dev.tabupgrade.gui;

import dev.tabupgrade.cosmetic.Cosmetic;
import dev.tabupgrade.cosmetic.CosmeticType;
import dev.tabupgrade.gui.GuiItemFactory.CosmeticStatus;
import dev.tabupgrade.gui.QChatMenuHolder.MenuAction;
import dev.tabupgrade.gui.QChatMenuHolder.MenuScreen;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;

/** Безопасное GUI выбора косметики для себя или указанного игрока. */
public final class QChatGuiController implements Listener, AutoCloseable {
    private static final int MAIN_SIZE = 27;
    private static final int CATEGORY_SIZE = 54;
    private static final int PAGE_SIZE = 45;

    private static final int PREFIX_SLOT = 10;
    private static final int BACKGROUND_SLOT = 13;
    private static final int SUFFIX_SLOT = 16;
    private static final int CURRENT_STYLE_SLOT = 22;

    private static final int PREVIOUS_SLOT = 45;
    private static final int BACK_SLOT = 48;
    private static final int PAGE_SLOT = 49;
    private static final int NEXT_SLOT = 53;

    private final Plugin plugin;
    private final QChatGuiViewProvider views;
    private final CosmeticSelectionHandler selections;
    private final Map<UUID, OpenSession> sessions = new HashMap<>();

    private boolean registered;
    private boolean closed;

    public QChatGuiController(
            Plugin plugin,
            QChatGuiViewProvider views,
            CosmeticSelectionHandler selections
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.views = Objects.requireNonNull(views, "views");
        this.selections = Objects.requireNonNull(selections, "selections");
    }

    public void registerListeners() {
        requireMainThread("зарегистрировать обработчики GUI");
        if (this.closed) {
            throw new IllegalStateException("Контроллер GUI QChat уже закрыт");
        }
        if (!this.registered) {
            this.plugin.getServer().getPluginManager().registerEvents(this, this.plugin);
            this.registered = true;
        }
    }

    /** Открывает игроку меню его собственного оформления. */
    public void open(Player player) {
        open(player, player);
    }

    /** Открывает viewer меню, в котором все изменения применяются к target. */
    public void open(Player viewer, Player target) {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(target, "target");
        runOnMainThread(() -> {
            if (!canOpen(viewer) || !target.isOnline()) {
                return;
            }
            if (!canEdit(viewer, target)) {
                viewer.sendMessage(message("У вас нет прав на изменение оформления этого игрока.", NamedTextColor.RED));
                return;
            }
            if (!this.registered && !this.closed) {
                registerListeners();
            }
            openMainNow(viewer, target);
        });
    }

    public void openMainMenu(Player player) {
        open(player);
    }

    /** Обновляет все открытые меню, в которых редактируется указанный игрок. */
    public void refresh(Player target) {
        Objects.requireNonNull(target, "target");
        runOnMainThread(() -> refreshTargetNow(target));
    }

    public boolean isOpen(Player viewer) {
        Objects.requireNonNull(viewer, "viewer");
        QChatMenuHolder holder = currentHolder(viewer);
        return holder != null && holder.viewerId().equals(viewer.getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory topInventory = event.getView().getTopInventory();
        QChatMenuHolder holder = holderOf(topInventory);
        if (holder == null) {
            return;
        }

        event.setCancelled(true);
        event.setResult(Event.Result.DENY);

        if (!(event.getWhoClicked() instanceof Player viewer)
                || !holder.viewerId().equals(viewer.getUniqueId())
                || event.getRawSlot() < 0
                || event.getRawSlot() >= topInventory.getSize()
                || !isSelectionClick(event.getClick())) {
            return;
        }

        MenuAction action = holder.actionAt(event.getRawSlot());
        if (action == null) {
            return;
        }
        Player target = resolveTarget(viewer, holder, topInventory);
        if (target != null) {
            handleAction(viewer, target, holder, action, topInventory);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (holderOf(event.getView().getTopInventory()) != null) {
            event.setCancelled(true);
            event.setResult(Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player viewer)) {
            return;
        }
        OpenSession session = this.sessions.get(viewer.getUniqueId());
        if (session != null && session.inventory() == event.getInventory()) {
            this.sessions.remove(viewer.getUniqueId(), session);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID leavingId = event.getPlayer().getUniqueId();
        this.sessions.remove(leavingId);
        for (Map.Entry<UUID, OpenSession> entry : List.copyOf(this.sessions.entrySet())) {
            if (!entry.getValue().targetId().equals(leavingId)) {
                continue;
            }
            this.sessions.remove(entry.getKey(), entry.getValue());
            Player viewer = Bukkit.getPlayer(entry.getKey());
            if (viewer != null && viewer.isOnline()) {
                viewer.sendMessage(message("Игрок вышел с сервера. Меню закрыто.", NamedTextColor.RED));
                if (viewer.getOpenInventory().getTopInventory() == entry.getValue().inventory()) {
                    viewer.closeInventory();
                }
            }
        }
    }

    @Override
    public void close() {
        requireMainThread("закрыть контроллер GUI QChat");
        if (this.closed) {
            return;
        }
        this.closed = true;
        if (this.registered) {
            HandlerList.unregisterAll(this);
            this.registered = false;
        }
        for (Map.Entry<UUID, OpenSession> entry : List.copyOf(this.sessions.entrySet())) {
            Player viewer = Bukkit.getPlayer(entry.getKey());
            if (viewer != null && viewer.getOpenInventory().getTopInventory() == entry.getValue().inventory()) {
                viewer.closeInventory();
            }
        }
        this.sessions.clear();
    }

    private void refreshTargetNow(Player target) {
        if (this.closed) {
            return;
        }
        UUID targetId = target.getUniqueId();
        for (Map.Entry<UUID, OpenSession> entry : List.copyOf(this.sessions.entrySet())) {
            if (!entry.getValue().targetId().equals(targetId)) {
                continue;
            }
            Player viewer = Bukkit.getPlayer(entry.getKey());
            if (viewer == null || !viewer.isOnline()) {
                this.sessions.remove(entry.getKey(), entry.getValue());
                continue;
            }
            QChatMenuHolder holder = currentHolder(viewer);
            if (holder == null || !holder.targetId().equals(targetId)) {
                continue;
            }
            if (!canEdit(viewer, target)) {
                this.sessions.remove(entry.getKey(), entry.getValue());
                viewer.sendMessage(message(
                        "У вас больше нет прав на изменение оформления этого игрока.", NamedTextColor.RED));
                if (viewer.getOpenInventory().getTopInventory() == entry.getValue().inventory()) {
                    viewer.closeInventory();
                }
                continue;
            }
            if (holder.screen() == MenuScreen.MAIN) {
                openMainNow(viewer, target);
            } else {
                openCategoryNow(viewer, target, holder.category(), holder.page());
            }
        }
    }

    private void openMainNow(Player viewer, Player target) {
        if (!canUseSession(viewer, target)) {
            return;
        }
        QChatGuiView view = loadView(viewer, target);
        if (view == null) {
            return;
        }

        QChatMenuHolder holder = QChatMenuHolder.main(
                this, viewer.getUniqueId(), target.getUniqueId());
        Inventory inventory = Bukkit.createInventory(
                holder, MAIN_SIZE, title(mainTitle(viewer, target)));
        holder.bind(inventory);
        fill(inventory);

        addCategory(inventory, holder, view, PREFIX_SLOT, CosmeticType.PREFIX);
        addCategory(inventory, holder, view, BACKGROUND_SLOT, CosmeticType.BACKGROUND);
        addCategory(inventory, holder, view, SUFFIX_SLOT, CosmeticType.SUFFIX);
        inventory.setItem(CURRENT_STYLE_SLOT, GuiItemFactory.currentStyle(
                view, target.getName(), isEditingOther(viewer, target)));

        display(viewer, target, inventory);
    }

    private void addCategory(
            Inventory inventory,
            QChatMenuHolder holder,
            QChatGuiView view,
            int slot,
            CosmeticType type
    ) {
        inventory.setItem(slot, GuiItemFactory.category(type, GuiItemFactory.selectedDisplayName(view, type)));
        holder.action(slot, MenuAction.openCategory(type));
    }

    private void openCategoryNow(Player viewer, Player target, CosmeticType type, int requestedPage) {
        if (!canUseSession(viewer, target)) {
            return;
        }
        QChatGuiView view = loadView(viewer, target);
        if (view == null) {
            return;
        }

        List<Cosmetic> visible = new ArrayList<>();
        for (Cosmetic cosmetic : view.cosmetics().all(type)) {
            if (view.showLockedCosmetics() || view.isUnlocked(cosmetic)) {
                visible.add(cosmetic);
            }
        }
        Pagination.Page<Cosmetic> page = Pagination.page(visible, requestedPage, PAGE_SIZE);

        QChatMenuHolder holder = QChatMenuHolder.category(
                this, viewer.getUniqueId(), target.getUniqueId(), type, page.index());
        String menuTitle = "QChat • " + GuiItemFactory.categoryName(type);
        if (isEditingOther(viewer, target)) {
            menuTitle += " • " + target.getName();
        }
        Inventory inventory = Bukkit.createInventory(holder, CATEGORY_SIZE, title(menuTitle));
        holder.bind(inventory);
        fill(inventory);

        for (int slot = 0; slot < page.entries().size(); slot++) {
            Cosmetic cosmetic = page.entries().get(slot);
            CosmeticStatus status = status(view, cosmetic);
            inventory.setItem(slot, GuiItemFactory.cosmetic(cosmetic, status));
            if (status == CosmeticStatus.AVAILABLE) {
                holder.action(slot, MenuAction.select(type, cosmetic.id()));
            }
        }

        if (page.hasPrevious()) {
            inventory.setItem(PREVIOUS_SLOT, GuiItemFactory.previousPage());
            holder.action(PREVIOUS_SLOT, MenuAction.previous());
        }
        inventory.setItem(BACK_SLOT, GuiItemFactory.back());
        holder.action(BACK_SLOT, MenuAction.back());
        inventory.setItem(PAGE_SLOT, GuiItemFactory.pageIndicator(page.index() + 1, page.totalPages()));
        if (page.hasNext()) {
            inventory.setItem(NEXT_SLOT, GuiItemFactory.nextPage());
            holder.action(NEXT_SLOT, MenuAction.next());
        }

        display(viewer, target, inventory);
    }

    private void handleAction(
            Player viewer,
            Player target,
            QChatMenuHolder holder,
            MenuAction action,
            Inventory expectedInventory
    ) {
        switch (action.kind()) {
            case OPEN_CATEGORY -> reopenNextTick(
                    viewer, target, expectedInventory,
                    () -> openCategoryNow(viewer, target, action.type(), 0));
            case PREVIOUS_PAGE -> reopenNextTick(
                    viewer, target, expectedInventory,
                    () -> openCategoryNow(viewer, target, holder.category(), holder.page() - 1));
            case NEXT_PAGE -> reopenNextTick(
                    viewer, target, expectedInventory,
                    () -> openCategoryNow(viewer, target, holder.category(), holder.page() + 1));
            case BACK -> reopenNextTick(
                    viewer, target, expectedInventory, () -> openMainNow(viewer, target));
            case SELECT_COSMETIC -> select(viewer, target, holder, action, expectedInventory);
        }
    }

    private void select(
            Player viewer,
            Player target,
            QChatMenuHolder holder,
            MenuAction action,
            Inventory expectedInventory
    ) {
        if (!canEdit(viewer, target)) {
            viewer.sendMessage(message("Право на изменение оформления было отозвано.", NamedTextColor.RED));
            return;
        }
        QChatGuiView latest = loadView(viewer, target);
        if (latest == null) {
            return;
        }
        Cosmetic cosmetic = latest.cosmetics().find(action.type(), action.cosmeticId()).orElse(null);
        if (cosmetic == null || !latest.isUnlocked(cosmetic)) {
            viewer.sendMessage(message(
                    !isEditingOther(viewer, target)
                            ? "Это оформление вам недоступно."
                            : "Это оформление недоступно игроку " + target.getName() + '.',
                    NamedTextColor.RED));
            reopenNextTick(
                    viewer, target, expectedInventory,
                    () -> openCategoryNow(viewer, target, holder.category(), holder.page()));
            return;
        }
        if (latest.isSelected(cosmetic)) {
            return;
        }

        final boolean accepted;
        try {
            accepted = this.selections.select(viewer, target, action.type(), action.cosmeticId());
        } catch (RuntimeException exception) {
            this.plugin.getLogger().log(Level.SEVERE,
                    "Не удалось применить косметику QChat '" + action.cosmeticId()
                            + "' для игрока " + target.getName(), exception);
            viewer.sendMessage(message("Не удалось применить это оформление.", NamedTextColor.RED));
            return;
        }

        if (!accepted) {
            viewer.sendMessage(message(
                    "Оформление больше недоступно или право управления было отозвано.",
                    NamedTextColor.RED));
            reopenNextTick(
                    viewer, target, expectedInventory,
                    () -> openCategoryNow(viewer, target, holder.category(), holder.page()));
            return;
        }

        if (isEditingOther(viewer, target)) {
            viewer.sendMessage(message(
                    "Оформление игрока " + target.getName() + " обновлено.", NamedTextColor.GREEN));
        }
        refreshAllEditorsNextTick(target);
    }

    private void reopenNextTick(
            Player viewer,
            Player target,
            Inventory expectedInventory,
            Runnable action
    ) {
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
            if (canUseSession(viewer, target)
                    && viewer.getOpenInventory().getTopInventory() == expectedInventory
                    && holderOf(expectedInventory) != null) {
                action.run();
            }
        });
    }

    private void refreshAllEditorsNextTick(Player target) {
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
            if (!this.closed && target.isOnline()) {
                refreshTargetNow(target);
            }
        });
    }

    private QChatGuiView loadView(Player viewer, Player target) {
        try {
            return Objects.requireNonNull(this.views.viewFor(target),
                    "Поставщик представления GUI вернул null");
        } catch (RuntimeException exception) {
            this.plugin.getLogger().log(Level.SEVERE,
                    "Не удалось построить GUI QChat для игрока " + target.getName(), exception);
            viewer.sendMessage(message("Меню QChat временно недоступно.", NamedTextColor.RED));
            return null;
        }
    }

    private Player resolveTarget(Player viewer, QChatMenuHolder holder, Inventory inventory) {
        Player target = Bukkit.getPlayer(holder.targetId());
        if (target != null && target.isOnline() && canEdit(viewer, target)) {
            return target;
        }
        String reason = target == null || !target.isOnline()
                ? "Игрок вышел с сервера. Меню закрыто."
                : "У вас больше нет прав на изменение оформления этого игрока.";
        viewer.sendMessage(message(reason, NamedTextColor.RED));
        this.sessions.remove(viewer.getUniqueId());
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
            if (viewer.isOnline() && viewer.getOpenInventory().getTopInventory() == inventory) {
                viewer.closeInventory();
            }
        });
        return null;
    }

    private void display(Player viewer, Player target, Inventory inventory) {
        viewer.openInventory(inventory);
        this.sessions.put(viewer.getUniqueId(), new OpenSession(inventory, target.getUniqueId()));
    }

    private QChatMenuHolder currentHolder(Player viewer) {
        return holderOf(viewer.getOpenInventory().getTopInventory());
    }

    private QChatMenuHolder holderOf(Inventory inventory) {
        if (inventory.getHolder(false) instanceof QChatMenuHolder holder && holder.belongsTo(this)) {
            return holder;
        }
        return null;
    }

    private boolean canUseSession(Player viewer, Player target) {
        return canOpen(viewer) && target.isOnline() && canEdit(viewer, target);
    }

    private boolean canOpen(Player viewer) {
        return !this.closed && this.plugin.isEnabled() && viewer.isOnline();
    }

    private static boolean canEdit(Player viewer, Player target) {
        if (viewer.isOp()) {
            return true;
        }
        return viewer.getUniqueId().equals(target.getUniqueId())
                ? viewer.hasPermission("qchat.use")
                : viewer.hasPermission("qchat.admin");
    }

    private void runOnMainThread(Runnable action) {
        if (Bukkit.isPrimaryThread()) {
            action.run();
        } else if (!this.closed && this.plugin.isEnabled()) {
            this.plugin.getServer().getScheduler().runTask(this.plugin, action);
        }
    }

    private static void requireMainThread(String operation) {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Операцию '" + operation + "' нужно выполнять в основном потоке сервера");
        }
    }

    private static CosmeticStatus status(QChatGuiView view, Cosmetic cosmetic) {
        if (!view.isUnlocked(cosmetic)) {
            return CosmeticStatus.LOCKED;
        }
        if (view.isSelected(cosmetic)) {
            return CosmeticStatus.SELECTED;
        }
        return CosmeticStatus.AVAILABLE;
    }

    private static boolean isSelectionClick(ClickType click) {
        return click == ClickType.LEFT || click == ClickType.RIGHT;
    }

    private static void fill(Inventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, GuiItemFactory.filler());
        }
    }

    private static String mainTitle(Player viewer, Player target) {
        return isEditingOther(viewer, target)
                ? "QChat • " + target.getName()
                : "QChat • Моё оформление";
    }

    private static boolean isEditingOther(Player viewer, Player target) {
        return !viewer.getUniqueId().equals(target.getUniqueId());
    }

    private static Component title(String value) {
        return message(value, NamedTextColor.DARK_AQUA);
    }

    private static Component message(String value, NamedTextColor color) {
        return Component.text(value, color).decoration(TextDecoration.ITALIC, false);
    }

    private record OpenSession(Inventory inventory, UUID targetId) {
    }
}
