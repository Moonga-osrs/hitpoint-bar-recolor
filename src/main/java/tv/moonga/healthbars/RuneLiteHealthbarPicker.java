package tv.moonga.healthbars;

import java.awt.Color;
import java.awt.Component;
import java.awt.event.WindowEvent;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import net.runelite.client.ui.components.colorpicker.ColorPickerManager;
import net.runelite.client.ui.components.colorpicker.RuneliteColorPicker;

/** Use the same non-modal RuneLite picker and live updates as Radius Markers. */
final class RuneLiteHealthbarPicker implements HealthbarPanel.ColorPicker {
    private final ColorPickerManager manager;
    private RuneliteColorPicker current;
    private Runnable saveOnClose;

    RuneLiteHealthbarPicker(ColorPickerManager manager) { this.manager = manager; }

    @Override public void open(Component parent, String title, Color initial,
                               Consumer<Color> onChange, Runnable onClose) {
        close();
        RuneliteColorPicker picker = manager.create(SwingUtilities.windowForComponent(parent), initial, title, false);
        current = picker;
        saveOnClose = onClose;
        picker.setLocationRelativeTo(parent);
        picker.setOnColorChange(color -> { if (current == picker) onChange.accept(color); });
        picker.setOnClose(color -> {
            if (current == picker) {
                onChange.accept(color);
                current = null;
                Runnable save = saveOnClose;
                saveOnClose = null;
                save.run();
            }
        });
        picker.setVisible(true);
    }

    @Override public void close() {
        RuneliteColorPicker picker = current;
        if (picker != null) {
            // Let RuneLite commit typed hex values and maintain its recent-color history.
            picker.dispatchEvent(new WindowEvent(picker, WindowEvent.WINDOW_CLOSING));
            if (current == picker) {
                Runnable save = saveOnClose;
                current = null;
                saveOnClose = null;
                picker.dispose();
                save.run();
            }
        }
    }
}
