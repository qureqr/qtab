package dev.tabupgrade.privilege;

import dev.tabupgrade.cosmetic.CosmeticRegistry;
import dev.tabupgrade.cosmetic.PlayerCosmeticSelection;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrivilegeRegistryTest {
    @Test
    void rejectsUnknownUnlockAndUnknownDefaultReferences() {
        CosmeticRegistry cosmetics = new CosmeticRegistry(List.of(), List.of());
        PrivilegeDefinition broken = new PrivilegeDefinition(
                "admin", "Admin", 100, Set.of("admin"),
                Set.of("missing_background"), Set.of(), Set.of(),
                new PlayerCosmeticSelection("none", "missing_prefix", "none")
        );

        PrivilegeValidationException error = assertThrows(
                PrivilegeValidationException.class,
                () -> new PrivilegeRegistry(List.of(broken), cosmetics)
        );
        assertTrue(error.getMessage().contains("неизвестный фон в unlocks"));
        assertTrue(error.getMessage().contains("неизвестный префикс по умолчанию"));
    }
}
