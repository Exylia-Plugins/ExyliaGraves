package net.exylia.exyliaGraves.ui;

import net.exylia.lib.screen.ScreenLint;
import net.exylia.lib.screen.ScreenMarkup;
import net.exylia.lib.ui.UiEntry;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The screen compiles with no problems, and each of its main states fits the 480x270 canvas, keeps its buttons whole,
 * does not lay clickable boxes over one another and stays inside the display budget. Every word has a translation.
 */
class GravesScreenLayoutTest {

    private static final int BUDGET = 400;
    private static final List<String> LANGUAGES = List.of("en", "es", "de", "fr", "it", "nb", "pl", "pt", "ru", "tr");

    private static Map<String, String> m(String... kv) {
        Map<String, String> out = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) out.put(kv[i], kv[i + 1]);
        return out;
    }

    private static final Map<String, String> BASE = m("owner_name", "Notch", "owner_id", "u1", "graves", "5", "can_teleport", "true", "can_preview", "true");

    private static List<UiEntry> rows(int count) {
        List<UiEntry> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Map<String, String> r = new HashMap<>();
            r.put("grave_id", ("g{i}").replace("{i}", "" + i));
            r.put("grave_owner", ("Notch").replace("{i}", "" + i));
            r.put("grave_items", ("36 items").replace("{i}", "" + i));
            r.put("grave_experience", ("1,230 XP").replace("{i}", "" + i));
            r.put("grave_server", ("survival").replace("{i}", "" + i));
            r.put("grave_world", ("world_nether {i}").replace("{i}", "" + i));
            r.put("grave_x", ("-1204").replace("{i}", "" + i));
            r.put("grave_y", ("64").replace("{i}", "" + i));
            r.put("grave_z", ("3050").replace("{i}", "" + i));
            r.put("grave_age", ("2h 14m").replace("{i}", "" + i));
            r.put("grave_time_left", ("21h 40m").replace("{i}", "" + i));
            r.put("grave_protection", ("Only you").replace("{i}", "" + i));

            var b = UiEntry.of("r" + i);
            for (var e : r.entrySet()) b = b.with(e.getKey(), e.getValue());
            out.add(b.build());
        }
        return out;
    }

    private record Case(String name, Map<String, String> values, int rows, Map<String, Object> ui) { }

    private static List<Case> cases() {
        List<Case> c = new ArrayList<>();
        c.add(new Case("one", m(), 1, Map.of()));
        c.add(new Case("four", m(), 4, Map.of()));
        c.add(new Case("many", m(), 13, Map.of()));
        c.add(new Case("picked", m(), 6, Map.of("pick_graves", "g3")));
        c.add(new Case("noteleport", m("can_teleport", "false"), 3, Map.of()));
        c.add(new Case("nopreview", m("can_preview", "false"), 3, Map.of()));
        c.add(new Case("empty", m("graves", "0"), 0, Map.of()));
        return c;
    }

    @Test
    void statesFit() throws Exception {
        Path resources = Path.of("src/main/resources");
        Path folder = resources.resolve("screens");
        List<String> bad = new ArrayList<>();
        for (ScreenLint.Lang lang : ScreenLint.languages(resources, "graves")) {
            for (Case c : cases()) {
                ScreenMarkup markup = ScreenMarkup.loadWithWords(folder.resolve("graves.html"), lang.words(), folder.resolve("theme.css"));
                Map<String, String> values = new HashMap<>(BASE);
                values.putAll(c.values());
                values.forEach((k, v) -> markup.value(k, session -> v.equals("true") ? Boolean.TRUE : v.equals("false") ? Boolean.FALSE : v));
                List<UiEntry> rows = rows(c.rows());
                markup.rows("main", session -> rows);
                String label = lang.code() + " " + c.name() + "/" + c.rows();
                markup.problems().stream().filter(p -> !p.contains("no action")).forEach(p -> bad.add(label + " problem " + p));
                bad.addAll(ScreenLint.check(label, markup, c.ui(), ScreenLint.Options.defaults().budget(BUDGET)));
            }
        }
        assertEquals(List.of(), bad.stream().distinct().toList());
    }

    /** Every t="key" of the screen has a word in each of the ten shipped languages. */
    @Test
    void everyWordIsTranslated() throws Exception {
        Path root = Path.of(getClass().getClassLoader().getResource("screens/theme.css").toURI()).getParent();
        java.util.Set<String> keys = new java.util.TreeSet<>();
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("\\b(?:t|t-hold-label|label|line|hint)=\"([a-z_]+(?:\\.[a-z_]+)*)\"");
        String text = java.nio.file.Files.readString(root.resolve("graves.html")).replaceAll("(?s)<!--.*?-->", "");
        var m = pattern.matcher(text);
        while (m.find()) keys.add(m.group(1));
        for (String language : LANGUAGES) {
            org.bukkit.configuration.file.YamlConfiguration yaml = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                    new java.io.File(getClass().getClassLoader().getResource("lang/" + language + "/screens/graves.yml").toURI()));
            List<String> missing = keys.stream().filter(k -> !yaml.isString(k)).toList();
            assertEquals(List.of(), missing, language);
        }
    }
}
