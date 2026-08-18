package dev.tabupgrade.privilege;

import java.util.List;

/** Indicates invalid role IDs, group names, defaults, or cosmetic references. */
public final class PrivilegeValidationException extends IllegalArgumentException {
    private final List<String> problems;

    public PrivilegeValidationException(List<String> problems) {
        super("Некорректный реестр привилегий:\n - " + String.join("\n - ", problems));
        this.problems = List.copyOf(problems);
    }

    public List<String> problems() {
        return problems;
    }
}
