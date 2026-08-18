package dev.tabupgrade.cosmetic;

import java.util.List;

/** Thrown when a registry contains unsafe or internally inconsistent definitions. */
public final class CosmeticValidationException extends IllegalArgumentException {
    private final List<String> problems;

    public CosmeticValidationException(List<String> problems) {
        super("Некорректный реестр косметики:\n - " + String.join("\n - ", problems));
        this.problems = List.copyOf(problems);
    }

    public List<String> problems() {
        return problems;
    }
}
