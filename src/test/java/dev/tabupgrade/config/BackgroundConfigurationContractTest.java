package dev.tabupgrade.config;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BackgroundConfigurationContractTest {
    @Test
    void whiteAndAdminPresetsHaveReadableNicknameColors() throws IOException {
        String yaml;
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("backgrounds.yml")) {
            if (input == null) {
                throw new AssertionError("backgrounds.yml is not on the test classpath");
            }
            yaml = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertEquals("#202020", property(yaml, "white", "text-color"));
        assertEquals("#FFFFFF", property(yaml, "admin_red", "text-color"));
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
