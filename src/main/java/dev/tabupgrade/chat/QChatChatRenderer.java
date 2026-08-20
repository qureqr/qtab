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

/** Replaces only sourceDisplayName and delegates the complete chat format to Paper/EssentialsXChat. */
final class QChatChatRenderer implements ChatRenderer {
    private final ChatRenderer delegate;
    private final Function<Component, ChatNameDecoration> decorator;
    private final Predicate<UUID> resourcePackLoaded;
    private final Consumer<RuntimeException> failureHandler;
    private volatile DecoratedNames cachedNames;

    QChatChatRenderer(
            ChatRenderer delegate,
            Function<Component, ChatNameDecoration> decorator,
            Predicate<UUID> resourcePackLoaded,
            Consumer<RuntimeException> failureHandler
    ) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.decorator = Objects.requireNonNull(decorator, "decorator");
        this.resourcePackLoaded = Objects.requireNonNull(resourcePackLoaded, "resourcePackLoaded");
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
                // Diagnostics must never suppress the downstream chat renderer.
            }
        }
        // The downstream renderer is intentionally called exactly once and outside QChat's fail-safe.
        return delegate.render(source, decoratedName, message, viewer);
    }

    private DecoratedNames decoratedNames(Component sourceDisplayName) {
        DecoratedNames current = cachedNames;
        if (current != null && current.sourceDisplayName().equals(sourceDisplayName)) return current;
        DecoratedNames replacement = new DecoratedNames(sourceDisplayName, decorator.apply(sourceDisplayName));
        cachedNames = replacement;
        return replacement;
    }

    private record DecoratedNames(
            Component sourceDisplayName,
            ChatNameDecoration decoration
    ) { }
}
