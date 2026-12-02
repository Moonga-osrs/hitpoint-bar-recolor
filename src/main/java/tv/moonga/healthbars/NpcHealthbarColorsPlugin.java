package tv.moonga.healthbars;

import com.google.inject.Provides;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Collections;
import java.util.Map;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.image.BufferedImage;
import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.Renderable;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.coords.LocalPoint;
import net.runelite.client.callback.RenderCallback;
import net.runelite.client.callback.RenderCallbackManager;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.components.colorpicker.ColorPickerManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.OverlayPosition;

@PluginDescriptor(name = "Hitpoint bar recolor",
    description = "Recolor NPC health bars with custom colors.",
    tags = {"npc", "health", "hitpoints", "colors", "moonga"}, enabledByDefault = false)
public class NpcHealthbarColorsPlugin extends Plugin implements RenderCallback {
    @Inject private Client client;
    @Inject private NpcHealthbarColorsConfig config;
    @Inject private RenderCallbackManager callbacks;
    @Inject private OverlayManager overlays;
    @Inject private ClientToolbar toolbar;
    @Inject private ConfigManager configManager;
    @Inject private ColorPickerManager colorPickerManager;
    private HealthbarPanel panel;
    private NavigationButton navigation;
    private volatile long uiGeneration;
    private volatile Map<String, HealthbarRules.Colors> rules = Collections.emptyMap();
    private NativeHealthbarTint pending;
    private final Overlay finishOverlay = new Overlay() {
        { setPosition(OverlayPosition.DYNAMIC); setLayer(OverlayLayer.UNDER_WIDGETS); setPriority(Float.MAX_VALUE); }
        @Override public Dimension render(Graphics2D graphics) { finish(); return null; }
    };

    @Provides NpcHealthbarColorsConfig provideConfig(ConfigManager manager) {
        return manager.getConfig(NpcHealthbarColorsConfig.class);
    }

    @Override protected void startUp() {
        reload();
        overlays.add(finishOverlay);
        callbacks.register(this);
        long generation = ++uiGeneration;
        SwingUtilities.invokeLater(() -> {
            if (generation != uiGeneration) return;
            panel = new HealthbarPanel(config.rules(), value -> {
                configManager.setConfiguration(NpcHealthbarColorsConfig.GROUP, "rules", value);
                reload();
            }, value -> rules = HealthbarRules.parse(value), new RuneLiteHealthbarPicker(colorPickerManager));
            BufferedImage icon = new BufferedImage(24, 24, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = icon.createGraphics();
            graphics.setColor(Color.BLACK); graphics.fillRoundRect(1, 6, 22, 12, 4, 4);
            graphics.setColor(new Color(0x0088ff)); graphics.fillRect(3, 8, 11, 8);
            graphics.setColor(new Color(0xaa44ff)); graphics.fillRect(14, 8, 7, 8);
            graphics.dispose();
            navigation = NavigationButton.builder().tooltip("Hitpoint bar recolor")
                .icon(icon).panel(panel).priority(6).build();
            toolbar.addNavigation(navigation);
        });
    }

    @Override protected void shutDown() {
        callbacks.unregister(this);
        overlays.remove(finishOverlay);
        pending = null;
        rules = Collections.emptyMap();
        ++uiGeneration;
        SwingUtilities.invokeLater(() -> {
            if (panel != null) panel.dispose();
            if (navigation != null) toolbar.removeNavigation(navigation);
            navigation = null;
            panel = null;
        });
    }

    @Subscribe public void onConfigChanged(ConfigChanged event) {
        if (NpcHealthbarColorsConfig.GROUP.equals(event.getGroup())) reload();
    }

    private void reload() {
        try {
            String value = config.rules();
            rules = HealthbarRules.parse(value);
            long generation = uiGeneration;
            SwingUtilities.invokeLater(() -> {
                if (generation == uiGeneration && panel != null) panel.load(value);
            });
        }
        catch (IllegalArgumentException ex) {
            org.slf4j.LoggerFactory.getLogger(getClass()).warn("Hitpoint bar recolor: {}", ex.getMessage());
        }
    }

    @Subscribe public void onBeforeRender(BeforeRender event) {
        // A missing draw/overlay hook must never carry a snapshot into a later frame.
        pending = null;
    }

    @Override public boolean addEntity(Renderable renderable, boolean ui) {
        if (!ui) return true;
        finish();
        if (!(renderable instanceof NPC)) return true;
        NPC npc = (NPC) renderable;
        HealthbarRules.Colors colors = rules.get(HealthbarRules.name(npc.getName()));
        int scale = npc.getHealthScale();
        if (colors == null || npc.getHealthRatio() < 0 || scale <= 0 || npc.getWorldView() == null) return true;
        LocalPoint local = npc.getLocalLocation();
        if (local == null) return true;
        // Match native overhead height: footprint terrain, model height and animation offset.
        int terrain = Perspective.getFootprintTileHeight(client, local, npc.getWorldView().getPlane(),
            npc.getFootprintSize());
        Point point = Perspective.localToCanvas(client, local.getWorldView(), local.getX(), local.getY(),
            terrain - npc.getLogicalHeight() - npc.getAnimationHeightOffset() - 15);
        if (point != null) {
            Rectangle viewport = new Rectangle(client.getViewportXOffset(), client.getViewportYOffset(),
                client.getViewportWidth(), client.getViewportHeight());
            pending = NativeHealthbarTint.capture(client.getBufferProvider(), viewport,
                point.getX(), point.getY(), scale, colors);
        }
        return true;
    }

    private void finish() {
        NativeHealthbarTint tint = pending;
        pending = null;
        if (tint != null) tint.finish(client.getBufferProvider());
    }
}
