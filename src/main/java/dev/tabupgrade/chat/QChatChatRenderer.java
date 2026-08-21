package dev.tabupgrade.chat;

import io.papermc.paper.chat.ChatRenderer;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** Per-viewer QChat layout; Essentials still supplies the current display-name component. */
final class QChatChatRenderer implements ChatRenderer {
    private final Function<Component, ChatNameDecoration> decorator;
    private final Predicate<UUID> resourcePackLoaded;
    private final Component playerMarker;
    private final Component consoleMarker;
    private final Component separator;
    private final Consumer<RuntimeException> failureHandler;
    private volatile DecoratedNames cachedNames;

    QChatChatRenderer(
            Function<Component, ChatNameDecoration> decorator,
            Predicate<UUID> resourcePackLoaded,
            Component playerMarker,
            Component consoleMarker,
            Component separator,
            Consumer<RuntimeException> failureHandler
    ) {
        this.decorator = Objects.requireNonNull(decorator, "decorator");
        this.resourcePackLoaded = Objects.requireNonNull(resourcePackLoaded, "resourcePackLoaded");
        this.playerMarker = Objects.requireNonNull(playerMarker, "playerMarker");
        this.consoleMarker = Objects.requireNonNull(consoleMarker, "consoleMarker");
        this.separator = Objects.requireNonNull(separator, "separator");
        this.failureHandler = Objects.requireNonNull(failureHandler, "failureHandler");
    }

    @Override
    public Component render(
            Player source,
            Component sourceDisplayName,
            Component message,
            Audience viewer
    ) {
        Component decoratedName = sourceDisplayName;
        try {
            DecoratedNames names = decoratedNames(sourceDisplayName);
            boolean graphical = viewer instanceof Player player
                    && resourcePackLoaded.test(player.getUniqueId());
            decoratedName = graphical ? names.decoration().graphical() : names.decoration().fallback();
        } catch (RuntimeException exception) {
            try {
                failureHandler.accept(exception);
            } catch (RuntimeException ignored) {
                // Diagnostics must not suppress the chat line.
            }
        }
        Component marker = viewer instanceof Player ? playerMarker : consoleMarker;
        return Component.empty()
                .append(marker)
                .append(decoratedName)
                .append(separator)
                .append(message);
    }

    private DecoratedNames decoratedNames(Component sourceDisplayName) {
        DecoratedNames current = cachedNames;
        if (current != null && current.sourceDisplayName().equals(sourceDisplayName)) return current;
        DecoratedNames replacement = new DecoratedNames(sourceDisplayName, decorator.apply(sourceDisplayName));
        cachedNames = replacement;
        return replacement;
    }

    private record DecoratedNames(Component sourceDisplayName, ChatNameDecoration decoration) {
    }
}
