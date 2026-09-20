package dev.qchat.config;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public record ResourcePackConfig(
        boolean enabled,
        UUID id,
        String url,
        String sha1,
        boolean required,
        String prompt
) {
    private static final Pattern SHA1 = Pattern.compile("[0-9a-fA-F]{40}");

    public ResourcePackConfig {
        Objects.requireNonNull(id, "id");
        url = url == null ? "" : url.trim();
        sha1 = sha1 == null ? "" : sha1.trim().toLowerCase(Locale.ROOT);
        prompt = prompt == null ? "" : prompt;
        ChatConfig.validateFormat(prompt, "resource-pack.prompt");
        if (enabled) {
            if (!SHA1.matcher(sha1).matches()) {
                throw new IllegalArgumentException(
                        "resource-pack.sha1 должен содержать ровно 40 шестнадцатеричных символов"
                );
            }
            validateHttpUri(url);
        }
    }

    public boolean matchesId(UUID candidate) {
        return id.equals(candidate);
    }

    public URI uri() {
        return URI.create(url);
    }

    private static void validateHttpUri(String value) {
        URI parsed;
        try {
            parsed = new URI(value);
        } catch (URISyntaxException exception) {
            throw new IllegalArgumentException(
                    "resource-pack.url должен содержать корректный абсолютный HTTP(S)-адрес: " + value,
                    exception
            );
        }
        String scheme = parsed.getScheme();
        if (!parsed.isAbsolute()
                || scheme == null
                || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                || parsed.getHost() == null
                || parsed.getHost().isBlank()) {
            throw new IllegalArgumentException(
                    "resource-pack.url должен быть абсолютным адресом http:// или https://: " + value
            );
        }
    }
}
