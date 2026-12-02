package tv.moonga.healthbars;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(NpcHealthbarColorsConfig.GROUP)
public interface NpcHealthbarColorsConfig extends Config {
    String GROUP = "moongaNpcHealthbarColors";

    @ConfigItem(keyName = "rules", name = "NPC color rules", position = 0, hidden = true,
        description = "One line per NPC: name | remaining HP color | missing HP color. "
            + "Example: Hans | #0088FF | #AA44FF. Exact names, ignoring capitals. "
            + "Standard green/red overhead bars only. Invalid edits keep the previous valid rules.")
    default String rules() { return "Hans | #0088FF | #AA44FF"; }
}
