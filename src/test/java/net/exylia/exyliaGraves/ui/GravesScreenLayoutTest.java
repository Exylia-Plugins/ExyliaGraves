package net.exylia.exyliaGraves.ui;

import net.exylia.lib.screen.Node;
import net.exylia.lib.screen.Screen;
import net.exylia.lib.screen.ScreenMarkup;
import net.exylia.lib.screen.ScreenSession;
import net.exylia.lib.screen.internal.Layout;
import net.exylia.lib.ui.UiEntry;
import org.bukkit.entity.Player;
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
    private static final List<String> LANGUAGES = List.of("en", "es", "de", "fr", "it", "pl", "pt", "ru", "tr");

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
        Path folder = Path.of(getClass().getClassLoader().getResource("screens/theme.css").toURI()).getParent();
        List<String> bad = new ArrayList<>();
        for (Case c : cases()) {
            ScreenMarkup markup = ScreenMarkup.load(folder.resolve("graves.html"), folder.resolve("theme.css"));
            Map<String, String> values = new HashMap<>(BASE);
            values.putAll(c.values());
            values.forEach((k, v) -> markup.value(k, session -> v.equals("true") ? Boolean.TRUE : v.equals("false") ? Boolean.FALSE : v));
            List<UiEntry> rows = rows(c.rows());
            markup.rows("main", session -> rows);
            String label = c.name() + "/" + c.rows();
            markup.problems().stream().filter(p -> !p.contains("no action")).forEach(p -> bad.add(label + " problem " + p));
            Session session = new Session(markup.screen());
            session.state.putAll(c.ui());
            List<Layout.Placed> placed = Layout.lay(markup.screen().render().apply(session), 480, 270);
            List<Layout.Placed> clicks = new ArrayList<>();
            int displays = 0;
            for (Layout.Placed box : placed) {
                Node node = box.node();
                if (node.text() != null || node.background() != null) displays++;
                if (node.text() != null && node.wrap() == 0 && (node.background() != null || node.outline() != null)) {
                    double wanted = Math.max(node.height(), Layout.LINE * node.scale() + node.padTop() + node.padBottom());
                    if (box.h() + 0.01 < wanted) bad.add(label + " squeezed " + box.key() + " " + box.h() + "/" + wanted);
                }
                if (node.text() != null && box.y() + box.h() > 268) bad.add(label + " text past the canvas " + box.key());
                if (node.onClick() != null && box.w() > 0 && box.h() > 0) {
                    // The kit's rail sits flush at the left edge by design.
                    if (!String.valueOf(box.key()).startsWith("#rail-") && (box.x() < 4 - 0.5 || box.y() < 4 - 0.5 || box.x() + box.w() > 476.5 || box.y() + box.h() > 266.5)) {
                        bad.add(label + " outside " + box.key() + " " + box.x() + "," + box.y() + " " + box.w() + "x" + box.h());
                    }
                    clicks.add(box);
                }
            }
            System.out.println("GravesScreenLayoutTest " + label + " clicks=" + clicks.size() + " displays~" + displays);
            if (displays > BUDGET) bad.add(label + " over the display budget: " + displays);
            if (clicks.isEmpty()) bad.add(label + " draws nothing clickable");
            for (int i = 0; i < clicks.size(); i++) {
                for (int j = i + 1; j < clicks.size(); j++) {
                    Layout.Placed a = clicks.get(i), b = clicks.get(j);
                    boolean nested = a.depth() != b.depth() && (contains(a, b) || contains(b, a));
                    boolean overlap = a.x() + 0.5 < b.x() + b.w() && b.x() + 0.5 < a.x() + a.w()
                            && a.y() + 0.5 < b.y() + b.h() && b.y() + 0.5 < a.y() + a.h();
                    if (overlap && !nested) bad.add(label + " overlap " + a.key() + " / " + b.key());
                }
            }
        }
        assertEquals(List.of(), bad.stream().distinct().toList());
    }

    /** Every t="key" of the screen has a word in each of the nine shipped languages. */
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

    private static boolean contains(Layout.Placed outer, Layout.Placed inner) {
        return outer.x() <= inner.x() + 0.5 && outer.y() <= inner.y() + 0.5
                && outer.x() + outer.w() + 0.5 >= inner.x() + inner.w() && outer.y() + outer.h() + 0.5 >= inner.y() + inner.h();
    }

    private static final class Session implements ScreenSession {
        final Map<String, Object> state = new HashMap<>();
        final Screen screen;

        Session(Screen screen) {
            this.screen = screen;
            state.putAll(screen.state());
        }

        @Override public Player viewer() { return null; }
        @Override public Screen screen() { return screen; }
        @Override @SuppressWarnings("unchecked") public <T> T state(String key, T fallback) {
            Object value = state.get(key);
            return value == null ? fallback : (T) value;
        }
        @Override public void set(String key, Object value) { if (value == null) state.remove(key); else state.put(key, value); }
        @Override public void redraw() { }
        @Override public boolean open() { return true; }
        @Override public void close() { }
    }
}
