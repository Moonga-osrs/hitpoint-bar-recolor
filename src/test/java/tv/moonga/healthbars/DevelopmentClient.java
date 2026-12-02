package tv.moonga.healthbars;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public final class DevelopmentClient {
    private DevelopmentClient() {}

    public static void main(String[] args) throws Exception {
        ExternalPluginManager.loadBuiltin(NpcHealthbarColorsPlugin.class);
        RuneLite.main(args);
    }
}
