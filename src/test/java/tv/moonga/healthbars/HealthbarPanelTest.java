package tv.moonga.healthbars;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class HealthbarPanelTest {
    private static final String ORIGINAL = "Hans | #0088FF | #AA44FF";

    private static final class Picker implements HealthbarPanel.ColorPicker {
        Consumer<Color> change;
        Runnable finish;
        public void open(Component parent, String title, Color initial, Consumer<Color> onChange, Runnable onClose) {
            close(); change = onChange; finish = onClose;
        }
        public void close() {
            Runnable callback = finish; finish = null; change = null;
            if (callback != null) callback.run();
        }
    }

    @Test public void liveColorChangesPreviewImmediatelyAndSaveOnClose() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<String> saves = new ArrayList<>(), previews = new ArrayList<>();
            Picker picker = new Picker();
            HealthbarPanel panel = new HealthbarPanel(ORIGINAL, saves::add, previews::add, picker);
            active(panel).doClick();
            assertTrue(HealthbarRules.parse(last(saves)).isEmpty());
            color(panel, "Remaining HP").doClick();
            int before = saves.size();
            picker.change.accept(new Color(0x123456));
            assertEquals(before, saves.size());
            assertEquals(0x123456, HealthbarRules.entries(last(previews)).get(0).remaining);
            picker.close();
            color(panel, "Missing HP").doClick();
            picker.change.accept(new Color(0xabcdef));
            picker.close();
            HealthbarPanel reloaded = new HealthbarPanel(last(saves), saves::add, new Picker());
            assertFalse(active(reloaded).isSelected());
            active(reloaded).doClick();
            assertEquals(0x123456, HealthbarRules.parse(last(saves)).get("hans").remaining);
            assertEquals(0xabcdef, HealthbarRules.parse(last(saves)).get("hans").missing);
        });
    }

    @Test public void collapsedCardsToggleWithoutChangingEnabledStateOrSaving() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<String> saves = new ArrayList<>();
            HealthbarPanel panel = new HealthbarPanel(ORIGINAL, saves::add, new Picker());
            JToggleButton expand = find(panel, JToggleButton.class).stream().filter(b -> "Hans".equals(b.getText())).findFirst().get();
            JTextField name = find(panel, JTextField.class).get(0);
            assertFalse(name.getParent().getParent().isVisible());
            expand.doClick();
            assertTrue(name.getParent().getParent().isVisible());
            expand.doClick();
            assertFalse(name.getParent().getParent().isVisible());
            assertTrue(active(panel).isSelected());
            assertTrue(saves.isEmpty());
        });
    }

    @Test public void addRenameDeleteAndDuplicateValidationPreserveOtherEntries() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<String> saves = new ArrayList<>();
            HealthbarPanel panel = new HealthbarPanel(ORIGINAL, saves::add, new Picker());
            action(panel, "Add NPC").doClick();
            assertTrue(saves.isEmpty());
            JTextField added = find(panel, JTextField.class).get(1);
            assertTrue(added.getParent().getParent().isVisible());
            added.setText("hANS"); added.postActionEvent();
            assertTrue(saves.isEmpty());
            added.setText("Goblin"); added.postActionEvent();
            assertEquals(2, HealthbarRules.parse(last(saves)).size());
            List<JButton> remove = new ArrayList<>();
            for (JButton button : find(panel, JButton.class))
                if ("Remove NPC".equals(button.getAccessibleContext().getAccessibleName())) remove.add(button);
            remove.get(1).doClick();
            assertEquals(1, HealthbarRules.parse(last(saves)).size());
            assertNotNull(HealthbarRules.parse(last(saves)).get("hans"));
            action(panel, "Remove NPC").doClick();
            assertTrue(last(saves).isEmpty());
        });
    }

    @Test public void profileChangeAndDeletionIgnoreStalePickerCallbacks() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<String> saves = new ArrayList<>();
            Picker picker = new Picker();
            HealthbarPanel panel = new HealthbarPanel(ORIGINAL, saves::add, picker);
            color(panel, "Remaining HP").doClick();
            Consumer<Color> staleChange = picker.change;
            Runnable staleClose = picker.finish;
            panel.load("Goblin | #112233 | #445566");
            staleChange.accept(Color.RED); staleClose.run();
            assertTrue(saves.isEmpty());
            assertEquals("Goblin", find(panel, JTextField.class).get(0).getText());
            color(panel, "Remaining HP").doClick();
            staleChange = picker.change; staleClose = picker.finish;
            action(panel, "Remove NPC").doClick();
            int count = saves.size();
            staleChange.accept(Color.BLUE); staleClose.run();
            assertEquals(count, saves.size());
            assertTrue(last(saves).isEmpty());
        });
    }

    @Test public void shuttingDownSavesOpenPickerAndConfigEchoDoesNotRebuildEditor() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<String> saves = new ArrayList<>();
            Picker picker = new Picker();
            HealthbarPanel panel = new HealthbarPanel(ORIGINAL, saves::add, picker);
            active(panel).doClick();
            JTextField name = find(panel, JTextField.class).get(0);
            panel.load(last(saves));
            assertSame(name, find(panel, JTextField.class).get(0));
            color(panel, "Remaining HP").doClick();
            picker.change.accept(new Color(0x123456));
            panel.dispose();
            assertEquals(0x123456, HealthbarRules.entries(last(saves)).get(0).remaining);
        });
    }

    @Test public void renderSyntheticSidebar() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            HealthbarPanel panel = new HealthbarPanel(ORIGINAL + "\nGoblin | #00CCFF | #663399 | off", value -> {}, new Picker());
            find(panel, JToggleButton.class).stream().filter(b -> "Hans".equals(b.getText())).findFirst().get().doClick();
            panel.setSize(225, 245);
            layout(panel);
            BufferedImage image = new BufferedImage(225, 245, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            panel.printAll(graphics); graphics.dispose();
            try { ImageIO.write(image, "png", new File("build/healthbar-sidebar-preview.png")); }
            catch (Exception ex) { throw new RuntimeException(ex); }
        });
    }

    private static JToggleButton active(Container root) {
        return find(root, JToggleButton.class).stream().filter(b -> "Active NPC".equals(b.getAccessibleContext().getAccessibleName())).findFirst().get();
    }
    private static JButton color(Container root, String label) { return action(root, label + " color picker"); }
    private static JButton action(Container root, String name) {
        return find(root, JButton.class).stream().filter(b -> name.equals(b.getAccessibleContext().getAccessibleName())).findFirst().orElseThrow(AssertionError::new);
    }
    private static void layout(Container root) {
        root.doLayout();
        for (Component child : root.getComponents()) if (child instanceof Container) layout((Container) child);
    }
    private static String last(List<String> values) { return values.get(values.size() - 1); }
    private static <T> List<T> find(Container root, Class<T> type) {
        List<T> result = new ArrayList<>();
        for (Component child : root.getComponents()) {
            if (type.isInstance(child)) result.add(type.cast(child));
            if (child instanceof Container) result.addAll(find((Container) child, type));
        }
        return result;
    }
}
