/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The texts of {@code /appliede team}: every sub-command has a usage, arguments and a help in both languages, the
 * two languages say the same and no key the command uses is missing.
 */
class TeamCommandLangTest {

    private static final Path DIRECTORY = Paths.get("src", "main", "resources", "assets", "appliede", "lang");

    /** The values of the constants the command builds its keys with. */
    private static final Map<String, String> PREFIXES = Map.of("USAGE_KEY", "commands.appliede.team.usage",
        "USAGE_PREFIX", "commands.appliede.team.usage.", "ARGUMENTS_PREFIX", "command.appliede.team.arguments.",
        "HELP_PREFIX", "command.appliede.team.help.", "ERROR_PREFIX", "command.appliede.team.error.", "PREFIX_KEY",
        "command.appliede.team.prefix"
    );

    private static final String[] WITHOUT_ARGUMENTS = { "members", "leave", "admin.list" };

    private static Map<String, String> english;
    private static Map<String, String> chinese;

    @BeforeAll
    static void load() throws IOException {
        english = load("en_us.lang");
        chinese = load("zh_cn.lang");
    }

    private static Map<String, String> load(String file) throws IOException {
        var entries = new LinkedHashMap<String, String>();
        for (String line : Files.readAllLines(DIRECTORY.resolve(file), StandardCharsets.UTF_8)) {
            line = line.trim();
            if (line.isEmpty() || line.charAt(0) == '#') {
                continue;
            }
            int separator = line.indexOf('=');
            assertTrue(separator > 0, file + ": " + line);
            assertNull(entries.put(line.substring(0, separator), line.substring(separator + 1)),
                file + " has two entries for " + line.substring(0, separator)
            );
        }
        return entries;
    }

    private static List<String> subCommands() {
        var names = new java.util.ArrayList<String>(Arrays.asList(TeamCommand.ACTIONS));
        for (String action : TeamCommand.ADMIN_ACTIONS) {
            names.add(TeamCommand.ADMIN + "." + action);
        }
        return names;
    }

    private static int placeholders(String text) {
        return text.split("%s", -1).length - 1;
    }

    /** The keys of the language files, which leaves out the constants the keys are built from: they end with a dot. */
    private static void addKey(Set<String> keys, String key) {
        if (!key.endsWith(".")) {
            keys.add(key);
        }
    }

    /**
     * How wide the text is in the chat, with the two spaces it is indented by. A chat line is 320 pixels wide. The
     * numbers are a little larger than the ones of the font of the game, so that whatever passes here really fits.
     */
    private static int width(String text) {
        int width = 10;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0x2000) {
                // Chinese characters and punctuation
                width += 9;
            } else if (c == ' ') {
                width += 5;
            } else if ("il|.,:;!`".indexOf(c) >= 0) {
                width += 3;
            } else if (c == 't') {
                width += 5;
            } else if ("\"'()[]<>{}-_".indexOf(c) >= 0) {
                width += 6;
            } else {
                width += Character.isUpperCase(c) ? 7 : 6;
            }
        }
        return width;
    }

    @Test
    void bothLanguagesHaveTheSameTexts() {
        assertEquals(english.keySet(), chinese.keySet());
    }

    @Test
    void bothLanguagesUseTheSamePlaceholders() {
        for (var entry : english.entrySet()) {
            assertEquals(placeholders(entry.getValue()), placeholders(chinese.get(entry.getKey())), entry.getKey());
        }
    }

    @Test
    void everySubCommandHasItsTexts() {
        for (String name : subCommands()) {
            for (Map<String, String> language : Arrays.asList(english, chinese)) {
                assertTrue(language.get("commands.appliede.team.usage." + name)
                        .startsWith("/appliede team " + name.replace('.', ' ')),
                    name
                );
                assertFalse(language.get("command.appliede.team.help." + name).isBlank(), name);
                boolean arguments = Arrays.asList(WITHOUT_ARGUMENTS).contains(name);
                assertEquals(!arguments, language.containsKey("command.appliede.team.arguments." + name), name);
            }
        }
    }

    @Test
    void theListFitsOneChatLine() {
        for (String language : Arrays.asList("en_us", "zh_cn")) {
            Map<String, String> texts = language.equals("en_us") ? english : chinese;
            for (String name : subCommands()) {
                String line = name.substring(name.lastIndexOf('.') + 1) + " - " +
                    texts.get("command.appliede.team.help." + name);
                if (texts.containsKey("command.appliede.team.arguments." + name)) {
                    line = line.replace(" - ", " " + texts.get("command.appliede.team.arguments." + name) + " - ");
                }
                assertTrue(width(line) <= 310, language + ": " + line + " is " + width(line) + " pixels wide");
            }
        }
    }

    @Test
    void noKeyTheCommandUsesIsMissing() throws IOException {
        String source = Files.readString(Paths.get("src", "main", "java", "com", "kleinblue", "appliede", "team",
            "TeamCommand.java"
        ));
        var used = new java.util.TreeSet<String>();
        Matcher whole = Pattern.compile("\"((?:commands?)\\.appliede\\.[a-z_.]+)\"").matcher(source);
        while (whole.find()) {
            addKey(used, whole.group(1));
        }
        Matcher part = Pattern.compile("(USAGE_KEY|USAGE_PREFIX|ARGUMENTS_PREFIX|HELP_PREFIX|ERROR_PREFIX|PREFIX_KEY)" +
                "\\s*\\+\\s*\"([a-z_.]+)\""
        )
            .matcher(source);
        while (part.find()) {
            addKey(used, PREFIXES.get(part.group(1)) + part.group(2));
        }
        for (String key : new String[] { "USAGE_KEY", "PREFIX_KEY" }) {
            used.add(PREFIXES.get(key));
        }
        used.add("commands.appliede.team.usage." + TeamCommand.ADMIN);
        // The notes that are put together out of the name of the sub-command.
        for (String action : new String[] { "accept", "decline" }) {
            used.add("command.appliede.team.help." + action + ".note");
        }
        used.add("command.appliede.team.help.settings.note2");

        assertTrue(used.size() > 15, "the search of the source found only " + used.size() + " keys");
        for (String key : used) {
            assertNotNull(chinese.get(key), key + " is missing in zh_cn.lang");
            assertNotNull(english.get(key), key + " is missing in en_us.lang");
        }
    }

}
