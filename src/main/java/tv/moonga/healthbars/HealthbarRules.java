package tv.moonga.healthbars;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import net.runelite.client.util.Text;

final class HealthbarRules {
    static final class Entry {
        String npc;
        boolean enabled;
        int remaining, missing;
        Entry(String npc, int remaining, int missing, boolean enabled) {
            this.npc = npc; this.remaining = remaining; this.missing = missing; this.enabled = enabled;
        }
    }
    static final class Colors {
        final int remaining, missing;
        Colors(int remaining, int missing) { this.remaining = remaining; this.missing = missing; }
    }

    static String name(String value) {
        return value == null ? "" : Text.removeTags(value).replace('\u00a0', ' ').trim().toLowerCase(Locale.ROOT);
    }

    static Map<String, Colors> parse(String text) {
        Map<String, Colors> result = new LinkedHashMap<>();
        for (Entry entry : entries(text))
            if (entry.enabled) result.put(name(entry.npc), new Colors(entry.remaining, entry.missing));
        return Collections.unmodifiableMap(result);
    }

    static List<Entry> entries(String text) {
        List<Entry> result = new ArrayList<>();
        Map<String, Boolean> names = new LinkedHashMap<>();
        int line = 0;
        for (String row : text.split("\\R", -1)) {
            line++;
            if (row.trim().isEmpty() || row.trim().startsWith("//")) continue;
            String[] parts = row.split("\\|", -1);
            if ((parts.length != 3 && parts.length != 4) || name(parts[0]).isEmpty())
                throw new IllegalArgumentException("Line " + line + ": use NPC name | #RRGGBB | #RRGGBB");
            Colors colors = new Colors(color(parts[1], line), color(parts[2], line));
            if (names.putIfAbsent(name(parts[0]), true) != null)
                throw new IllegalArgumentException("Line " + line + ": duplicate NPC name");
            boolean enabled = true;
            if (parts.length == 4) {
                String flag = parts[3].trim();
                if (!flag.equals("on") && !flag.equals("off"))
                    throw new IllegalArgumentException("Line " + line + ": expected on or off");
                enabled = flag.equals("on");
            }
            result.add(new Entry(Text.removeTags(parts[0]).replace('\u00a0', ' ').trim(),
                colors.remaining, colors.missing, enabled));
        }
        return result;
    }

    static String serialize(List<Entry> entries) {
        StringBuilder text = new StringBuilder();
        for (Entry entry : entries) {
            if (entry.npc.indexOf('|') >= 0 || entry.npc.indexOf('\n') >= 0 || entry.npc.indexOf('\r') >= 0
                || name(entry.npc).isEmpty() || entry.npc.trim().startsWith("//"))
                throw new IllegalArgumentException("Enter a valid NPC name.");
            text.append(entry.npc.trim()).append(" | ").append(hex(entry.remaining)).append(" | ")
                .append(hex(entry.missing)).append(" | ").append(entry.enabled ? "on" : "off").append('\n');
        }
        entries(text.toString()); // Validate duplicates, including disabled entries.
        return text.toString();
    }

    static String hex(int color) { return String.format(Locale.ROOT, "#%06X", color & 0xffffff); }

    private static int color(String text, int line) {
        String value = text.trim();
        if (!value.matches("#[0-9a-fA-F]{6}"))
            throw new IllegalArgumentException("Line " + line + ": colors must use #RRGGBB");
        return Integer.parseInt(value.substring(1), 16);
    }
}
