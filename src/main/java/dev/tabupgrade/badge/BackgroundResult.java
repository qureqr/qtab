package dev.tabupgrade.badge;
import net.kyori.adventure.text.Component;
import java.util.List;

public record BackgroundResult(Component component, int width, List<Integer> segments) {
    public BackgroundResult {
        segments = List.copyOf(segments);
    }

    public BackgroundResult(Component component, int width) {
        this(component, width, List.of());
    }
}
