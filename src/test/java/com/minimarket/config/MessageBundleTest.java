package com.minimarket.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class MessageBundleTest {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{[^}]+}");

    @Test
    void englishHasSameKeysAndPlaceholdersAsVietnamese() throws Exception {
        assertThat(placeholders("/messages_en.properties")).isEqualTo(placeholders("/messages.properties"));
    }

    private static Map<String, List<String>> placeholders(String file) throws Exception {
        Properties messages = new Properties();
        try (Reader reader = new InputStreamReader(MessageBundleTest.class.getResourceAsStream(file),
                StandardCharsets.UTF_8)) {
            messages.load(reader);
        }
        return messages.stringPropertyNames().stream().collect(Collectors.toMap(key -> key,
                key -> PLACEHOLDER.matcher(messages.getProperty(key)).results()
                        .map(MatchResult::group).sorted().toList()));
    }
}
