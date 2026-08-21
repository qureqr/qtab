package dev.tabupgrade.config;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CosmeticPermissionContractTest {
    private static final Pattern COSMETIC_ID = Pattern.compile("^  ([a-z0-9_.-]+):\\s*$");
    private static final Pattern COSMETIC_PERMISSION = Pattern.compile(
            "^    permission: \\\"(qchat\\.(?:background|prefix|suffix)\\.[a-z0-9_.-]+)\\\"\\s*$"
    );
    private static final Pattern TOP_LEVEL_PERMISSION = Pattern.compile("^  ([^\\s:]+):.*$");
    private static final Pattern CHILD_PERMISSION = Pattern.compile("^      ([^\\s:]+):\\s*true\\s*$");

    @Test
    void bundledCosmeticsAndPluginYmlExposeTheSameLeafPermissions() throws IOException {
        Map<String, Integer> expectedCounts = Map.of(
                "background", 30,
                "prefix", 1,
                "suffix", 19
        );
        Map<String, String> resources = Map.of(
                "background", "backgrounds.yml",
                "prefix", "prefixes.yml",
                "suffix", "suffixes.yml"
        );

        Map<String, Set<String>> expectedByType = new LinkedHashMap<>();
        List<String> allConfiguredPermissions = new ArrayList<>();
        for (String type : List.of("background", "prefix", "suffix")) {
            CosmeticEntries entries = cosmeticEntries(resource(resources.get(type)));
            Set<String> expectedPermissions = new LinkedHashSet<>();

            for (String id : entries.ids()) {
                String expectedPermission = "qchat." + type + "." + id;
                String configuredPermission = entries.permissionsById().get(id);
                assertNotNull(configuredPermission, () -> resources.get(type)
                        + " has no permission for cosmetic " + id);
                assertEquals(expectedPermission, configuredPermission,
                        () -> resources.get(type) + " must use a permission derived from cosmetic id " + id);
                expectedPermissions.add(expectedPermission);
                allConfiguredPermissions.add(configuredPermission);
            }

            assertEquals(expectedCounts.get(type), entries.ids().size(),
                    () -> "Unexpected number of " + type + " cosmetics");
            assertEquals(entries.ids().size(), entries.permissionsById().size(),
                    () -> "Every " + type + " cosmetic must have exactly one permission");
            expectedByType.put(type, expectedPermissions);
        }

        Set<String> allExpectedPermissions = new LinkedHashSet<>();
        expectedByType.values().forEach(allExpectedPermissions::addAll);
        int total = expectedCounts.values().stream().mapToInt(Integer::intValue).sum();
        assertEquals(total, allConfiguredPermissions.size());
        assertEquals(total, new HashSet<>(allConfiguredPermissions).size(),
                "Every bundled cosmetic permission must be globally unique");
        assertEquals(total, allExpectedPermissions.size());
        assertTrue(allExpectedPermissions.stream().noneMatch(permission -> permission.endsWith(".*")));

        PluginPermissions pluginPermissions = pluginPermissions(resource("plugin.yml"));
        assertEquals(allExpectedPermissions, pluginPermissions.cosmeticLeaves(),
                "plugin.yml top-level cosmetic leaf nodes must exactly match bundled cosmetics");
        assertEquals(total, pluginPermissions.cosmeticLeafOccurrences(),
                "plugin.yml must declare every cosmetic leaf exactly once");

        for (Map.Entry<String, Set<String>> entry : expectedByType.entrySet()) {
            String wildcard = "qchat." + entry.getKey() + ".*";
            List<String> children = pluginPermissions.children().get(wildcard);
            assertNotNull(children, () -> "plugin.yml has no children for " + wildcard);
            assertEquals(entry.getValue(), new LinkedHashSet<>(children),
                    () -> wildcard + " children must exactly match bundled " + entry.getKey() + " cosmetics");
            assertEquals(entry.getValue().size(), children.size(),
                    () -> wildcard + " must not contain duplicate children");
        }

        assertEquals(
                Set.of("qchat.background.*", "qchat.prefix.*", "qchat.suffix.*"),
                new LinkedHashSet<>(pluginPermissions.children().getOrDefault("qchat.cosmetics.*", List.of())),
                "qchat.cosmetics.* must contain all and only category wildcards"
        );
    }

    private static CosmeticEntries cosmeticEntries(String yaml) {
        Set<String> ids = new LinkedHashSet<>();
        Map<String, String> permissionsById = new LinkedHashMap<>();
        String currentId = null;

        for (String line : yaml.split("\\R")) {
            Matcher idMatcher = COSMETIC_ID.matcher(line);
            if (idMatcher.matches()) {
                currentId = idMatcher.group(1);
                assertTrue(ids.add(currentId), () -> "Duplicate cosmetic id " + idMatcher.group(1));
                continue;
            }

            Matcher permissionMatcher = COSMETIC_PERMISSION.matcher(line);
            if (permissionMatcher.matches()) {
                assertNotNull(currentId, "Permission appears before a cosmetic id");
                String previous = permissionsById.put(currentId, permissionMatcher.group(1));
                assertEquals(null, previous, "Cosmetic " + currentId + " has multiple permissions");
            }
        }
        return new CosmeticEntries(ids, permissionsById);
    }

    private static PluginPermissions pluginPermissions(String yaml) {
        Set<String> cosmeticLeaves = new LinkedHashSet<>();
        int cosmeticLeafOccurrences = 0;
        Map<String, List<String>> children = new HashMap<>();
        String currentTopLevelPermission = null;
        boolean inChildren = false;

        for (String line : yaml.split("\\R")) {
            Matcher topLevelMatcher = TOP_LEVEL_PERMISSION.matcher(line);
            if (topLevelMatcher.matches()) {
                currentTopLevelPermission = topLevelMatcher.group(1);
                inChildren = false;
                if (currentTopLevelPermission.matches("qchat\\.(background|prefix|suffix)\\.[a-z0-9_.-]+")) {
                    cosmeticLeaves.add(currentTopLevelPermission);
                    cosmeticLeafOccurrences++;
                }
                continue;
            }

            if (line.equals("    children:")) {
                inChildren = true;
                children.computeIfAbsent(currentTopLevelPermission, ignored -> new ArrayList<>());
                continue;
            }

            if (inChildren) {
                Matcher childMatcher = CHILD_PERMISSION.matcher(line);
                if (childMatcher.matches()) {
                    children.get(currentTopLevelPermission).add(childMatcher.group(1));
                }
            }
        }
        return new PluginPermissions(cosmeticLeaves, cosmeticLeafOccurrences, children);
    }

    private static String resource(String name) throws IOException {
        try (InputStream input = CosmeticPermissionContractTest.class.getClassLoader()
                .getResourceAsStream(name)) {
            if (input == null) {
                throw new AssertionError("Missing classpath test resource " + name);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private record CosmeticEntries(Set<String> ids, Map<String, String> permissionsById) {
    }

    private record PluginPermissions(
            Set<String> cosmeticLeaves,
            int cosmeticLeafOccurrences,
            Map<String, List<String>> children
    ) {
    }
}
