package dev.tabupgrade.gui;

import dev.tabupgrade.cosmetic.CosmeticType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Inventory identity and server-owned click routing; titles and item metadata are never trusted. */
final class QChatMenuHolder implements InventoryHolder {
    private final QChatGuiController owner;
    private final UUID viewerId;
    private final UUID targetId;
    private final MenuScreen screen;
    private final CosmeticType category;
    private final int page;
    private final Map<Integer, MenuAction> actions = new HashMap<>();
    private Inventory inventory;

    private QChatMenuHolder(
            QChatGuiController owner,
            UUID viewerId,
            UUID targetId,
            MenuScreen screen,
            CosmeticType category,
            int page
    ) {
        this.owner = Objects.requireNonNull(owner, "owner");
        this.viewerId = Objects.requireNonNull(viewerId, "viewerId");
        this.targetId = Objects.requireNonNull(targetId, "targetId");
        this.screen = Objects.requireNonNull(screen, "screen");
        this.category = category;
        this.page = page;
    }

    static QChatMenuHolder main(QChatGuiController owner, UUID viewerId, UUID targetId) {
        return new QChatMenuHolder(owner, viewerId, targetId, MenuScreen.MAIN, null, 0);
    }

    static QChatMenuHolder category(
            QChatGuiController owner,
            UUID viewerId,
            UUID targetId,
            CosmeticType category,
            int page
    ) {
        return new QChatMenuHolder(
                owner,
                viewerId,
                targetId,
                MenuScreen.CATEGORY,
                Objects.requireNonNull(category, "category"),
                page
        );
    }

    void bind(Inventory inventory) {
        if (this.inventory != null) {
            throw new IllegalStateException("Inventory holder is already bound");
        }
        this.inventory = Objects.requireNonNull(inventory, "inventory");
    }

    void action(int slot, MenuAction action) {
        actions.put(slot, Objects.requireNonNull(action, "action"));
    }

    MenuAction actionAt(int slot) {
        return actions.get(slot);
    }

    boolean belongsTo(QChatGuiController controller) {
        return owner == controller;
    }

    UUID viewerId() {
        return viewerId;
    }

    UUID targetId() {
        return targetId;
    }

    MenuScreen screen() {
        return screen;
    }

    CosmeticType category() {
        return category;
    }

    int page() {
        return page;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return Objects.requireNonNull(inventory, "Inventory holder has not been bound yet");
    }

    enum MenuScreen {
        MAIN,
        CATEGORY
    }

    enum ActionKind {
        OPEN_CATEGORY,
        SELECT_COSMETIC,
        PREVIOUS_PAGE,
        NEXT_PAGE,
        BACK
    }

    record MenuAction(ActionKind kind, CosmeticType type, String cosmeticId) {
        MenuAction {
            Objects.requireNonNull(kind, "kind");
            cosmeticId = cosmeticId == null ? "" : cosmeticId;
        }

        static MenuAction openCategory(CosmeticType type) {
            return new MenuAction(ActionKind.OPEN_CATEGORY, Objects.requireNonNull(type, "type"), "");
        }

        static MenuAction select(CosmeticType type, String cosmeticId) {
            return new MenuAction(
                    ActionKind.SELECT_COSMETIC,
                    Objects.requireNonNull(type, "type"),
                    Objects.requireNonNull(cosmeticId, "cosmeticId")
            );
        }

        static MenuAction previous() {
            return new MenuAction(ActionKind.PREVIOUS_PAGE, null, "");
        }

        static MenuAction next() {
            return new MenuAction(ActionKind.NEXT_PAGE, null, "");
        }

        static MenuAction back() {
            return new MenuAction(ActionKind.BACK, null, "");
        }
    }
}
