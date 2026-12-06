package com.nbagm.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
class PlayerNameAliases {
    private final List<Alias> aliases;

    PlayerNameAliases() throws IOException {
        try (var reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource("search/player-name-aliases.tsv").getInputStream(), StandardCharsets.UTF_8))) {
            aliases = reader.lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .map(line -> line.split("\t", 2))
                    .map(parts -> new Alias(parts[0], koreanKey(parts[1])))
                    .toList();
        }
    }

    List<String> matchingNames(String query) {
        if (query.codePoints().noneMatch(character -> Character.UnicodeScript.of(character) == Character.UnicodeScript.HANGUL)) {
            return List.of();
        }
        String key = koreanKey(query);
        return aliases.stream().filter(alias -> alias.korean().contains(key)).map(Alias::name).distinct().toList();
    }

    private static String koreanKey(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFC).replaceAll("[\\s-]+", "");
    }

    private record Alias(String name, String korean) {}
}
