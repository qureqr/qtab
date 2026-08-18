package dev.tabupgrade.luckperms;

import dev.tabupgrade.privilege.EntitlementSubject;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.Set;

enum NoOpLuckPermsHook implements LuckPermsHook {
    INSTANCE;

    private static final EntitlementSubject EMPTY_SUBJECT = new EntitlementSubject() {
        @Override
        public Set<String> effectiveGroups() {
            return Set.of();
        }

        @Override
        public boolean hasPermission(String permission) {
            return false;
        }
    };

    static EntitlementSubject emptySubject() {
        return EMPTY_SUBJECT;
    }

    @Override
    public boolean isAvailable() {
        return false;
    }

    @Override
    public EntitlementSubject subject(Player player) {
        Objects.requireNonNull(player, "player");
        return EMPTY_SUBJECT;
    }

    @Override
    public void close() {
        // Nothing was registered.
    }
}
