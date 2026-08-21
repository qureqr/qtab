package dev.tabupgrade.config;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BackgroundConfigurationContractTest {
    @Test
    void bundledPresetsHaveExpectedNicknameColors() throws IOException {
        String yaml;
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("backgrounds.yml")) {
            if (input == null) {
                throw new AssertionError("backgrounds.yml is not on the test classpath");
            }
            yaml = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }

        for (String id : Set.of(
                "white", "yellow", "lime", "toxic", "silver", "gold",
                "aqua_float", "rainbow_flow", "slime_flow", "lava_flow",
                "void_drift", "ice_shimmer", "toxic_bubbles", "neon_scan"
        )) {
            assertEquals("#FFFFFF", property(yaml, id, "text-color"), id);
        }

        Map<String, String> unchanged = Map.ofEntries(
                Map.entry("admin_red", "#FFFFFF"),
                Map.entry("black", "#FFFFFF"),
                Map.entry("gray", "#FFFFFF"),
                Map.entry("orange", "#FFFFFF"),
                Map.entry("green", "#FFFFFF"),
                Map.entry("cyan", "#202020"),
                Map.entry("blue", "#FFFFFF"),
                Map.entry("dark_blue", "#FFFFFF"),
                Map.entry("purple", "#FFFFFF"),
                Map.entry("pink", "#202020"),
                Map.entry("crimson", "#FFFFFF"),
                Map.entry("void", "#FFFFFF"),
                Map.entry("glitch_red", "#FFFFFF"),
                Map.entry("glitch_blue", "#FFFFFF"),
                Map.entry("glitch_purple", "#FFFFFF"),
                Map.entry("ice", "#202020")
        );
        unchanged.forEach((id, color) -> assertEquals(color, property(yaml, id, "text-color"), id));
    }

    private static String property(String yaml, String sectionId, String property) {
        Pattern sectionPattern = Pattern.compile(
                "(?ms)^  " + Pattern.quote(sectionId) + ":\\R(.*?)(?=^  [a-z0-9_]+:|\\z)"
        );
        Matcher section = sectionPattern.matcher(yaml);
        if (!section.find()) {
            throw new AssertionError("Отсутствует раздел фона " + sectionId);
        }
        Pattern propertyPattern = Pattern.compile(
                "(?m)^    " + Pattern.quote(property) + ":\\s*\"([^\"]+)\"\\s*$"
        );
        Matcher value = propertyPattern.matcher(section.group(1));
        if (!value.find()) {
            throw new AssertionError("Отсутствует " + property + " у фона " + sectionId);
        }
        return value.group(1);
    }
}
