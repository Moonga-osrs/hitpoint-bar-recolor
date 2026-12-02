package tv.moonga.healthbars;

import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class HealthbarRulesTest {
    @Test public void oldRulesMigrateAndDisabledEntriesRetainTheirColors() {
        java.util.List<HealthbarRules.Entry> entries = HealthbarRules.entries("Hans | #0088FF | #AA44FF");
        assertTrue(entries.get(0).enabled);
        entries.get(0).enabled = false;
        String saved = HealthbarRules.serialize(entries);
        assertTrue(HealthbarRules.parse(saved).isEmpty());
        HealthbarRules.Entry restored = HealthbarRules.entries(saved).get(0);
        assertEquals("Hans", restored.npc);
        assertEquals(0x0088ff, restored.remaining);
        assertEquals(0xaa44ff, restored.missing);
        restored.enabled = true;
        assertNotNull(HealthbarRules.parse(HealthbarRules.serialize(java.util.Collections.singletonList(restored))).get("hans"));
    }

    @Test public void exactNamesIgnoreTagsCapitalsAndSpace() {
        Map<String, HealthbarRules.Colors> rules = HealthbarRules.parse(
            "// example\n Hans | #0088ff | #AA44FF\r\nGoblin | #112233 | #445566\n");
        assertEquals(2, rules.size());
        assertEquals(0x0088ff, rules.get(HealthbarRules.name("<col=ffffff>HANS</col>\u00a0")).remaining);
        assertEquals(0xaa44ff, rules.get("hans").missing);
        assertNull(rules.get("hans guard"));
        assertNull(rules.get(HealthbarRules.name(null)));
    }

    @Test public void invalidRulesAreRejectedAsAWhole() {
        for (String value : new String[]{"Hans | blue | purple", "Hans | #12345 | #123456",
                " | #123456 | #123456", "Hans | #123456", "Hans | #123456 | #123456\nhANS | #ffffff | #000000"}) {
            assertThrows(IllegalArgumentException.class, () -> HealthbarRules.parse(value));
        }
        assertTrue(HealthbarRules.parse("\n").isEmpty());
    }
}
