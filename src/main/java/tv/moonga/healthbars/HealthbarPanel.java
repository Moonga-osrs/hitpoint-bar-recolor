package tv.moonga.healthbars;

import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.*;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;

final class HealthbarPanel extends PluginPanel {
    interface ColorPicker {
        void open(Component parent, String title, Color initial, Consumer<Color> onChange, Runnable onClose);
        default void close() {}
    }
    private final Consumer<String> save, preview;
    private final ColorPicker picker;
    private final JPanel cards = new JPanel();
    private final JLabel error = new JLabel();
    private final List<HealthbarRules.Entry> entries = new ArrayList<>();
    private final Map<HealthbarRules.Entry, Boolean> expanded = new IdentityHashMap<>();
    private String saved;
    private boolean disposed;

    HealthbarPanel(String rules, Consumer<String> save, ColorPicker picker) {
        this(rules, save, value -> {}, picker);
    }

    HealthbarPanel(String rules, Consumer<String> save, Consumer<String> preview, ColorPicker picker) {
        super(true);
        this.save = save;
        this.preview = preview;
        this.picker = picker;
        setLayout(new BorderLayout(0, 8));
        setBackground(ColorScheme.DARK_GRAY_COLOR);
        setBorder(BorderFactory.createEmptyBorder(10, 8, 10, 8));
        JPanel header = row();
        JLabel title = new JLabel("Hitpoint bar recolor");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 13f));
        title.setForeground(Color.WHITE);
        header.add(title, BorderLayout.CENTER);
        JButton add = action("Add NPC", Glyph.PLUS);
        add.addActionListener(event -> {
            HealthbarRules.Entry entry = new HealthbarRules.Entry("", 0x0088ff, 0xaa44ff, true);
            entries.add(entry);
            expanded.put(entry, true);
            rebuild();
            JPanel card = (JPanel) cards.getComponent(cards.getComponentCount() - 1);
            JTextField name = (JTextField) card.getClientProperty("nameField");
            name.requestFocusInWindow();
        });
        header.add(add, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
        cards.setOpaque(false);
        cards.setLayout(new BoxLayout(cards, BoxLayout.Y_AXIS));
        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.add(cards, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
        error.setForeground(ColorScheme.PROGRESS_ERROR_COLOR);
        error.setFont(error.getFont().deriveFont(11f));
        error.setVisible(false);
        add(error, BorderLayout.SOUTH);
        load(rules);
    }

    void load(String rules) {
        if (disposed || rules.equals(saved)) return;
        try {
            List<HealthbarRules.Entry> loaded = HealthbarRules.entries(rules);
            entries.clear(); // Invalidate callbacks before closing a picker from another profile.
            picker.close();
            expanded.clear();
            entries.addAll(loaded);
            saved = rules;
            rebuild();
            error.setVisible(false);
        } catch (IllegalArgumentException ex) { error("Invalid NPC rules.", ex.getMessage()); }
    }

    void dispose() {
        picker.close();
        disposed = true;
    }

    private void rebuild() {
        cards.removeAll();
        for (HealthbarRules.Entry entry : entries) cards.add(card(entry));
        revalidate();
        repaint();
    }

    private JPanel card(HealthbarRules.Entry entry) {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        card.setBorder(BorderFactory.createMatteBorder(0, 0, 6, 0, ColorScheme.DARK_GRAY_COLOR));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel header = row();
        header.setOpaque(true);
        header.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        header.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 3));
        JToggleButton toggle = new JToggleButton(entry.npc.isEmpty() ? "New NPC" : entry.npc);
        toggle.setSelected(expanded.getOrDefault(entry, false));
        toggle.setHorizontalAlignment(SwingConstants.LEFT);
        decorate(toggle);
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(6, 8, 7, 8));
        body.setVisible(toggle.isSelected());
        toggle.setIcon(new Glyph(toggle.isSelected() ? Glyph.DOWN : Glyph.RIGHT));
        toggle.getAccessibleContext().setAccessibleName("Expand " + entry.npc);
        toggle.addActionListener(event -> {
            expanded.put(entry, toggle.isSelected());
            toggle.setIcon(new Glyph(toggle.isSelected() ? Glyph.DOWN : Glyph.RIGHT));
            toggle.getAccessibleContext().setAccessibleName((toggle.isSelected() ? "Collapse " : "Expand ") + entry.npc);
            body.setVisible(toggle.isSelected());
            revalidate();
            repaint();
        });
        header.add(toggle, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 1, 0));
        actions.setOpaque(false);
        JToggleButton active = new JToggleButton();
        active.setSelected(entry.enabled);
        active.setIcon(new Glyph(Glyph.EYE));
        decorate(active);
        active.setPreferredSize(new Dimension(23, 24));
        updateActive(active, entry);
        active.addActionListener(event -> {
            entry.enabled = active.isSelected();
            updateActive(active, entry);
            persist();
        });
        JButton remove = action("Remove NPC", Glyph.TRASH);
        remove.addActionListener(event -> {
            entries.remove(entry);
            expanded.remove(entry);
            picker.close();
            rebuild();
            persist();
        });
        actions.add(active);
        actions.add(remove);
        header.add(actions, BorderLayout.EAST);
        card.add(header, BorderLayout.NORTH);
        JPanel nameRow = row();
        JLabel label = new JLabel("Name");
        label.setForeground(ColorScheme.TEXT_COLOR);
        nameRow.add(label, BorderLayout.WEST);
        JTextField name = new JTextField(entry.npc);
        name.setPreferredSize(new Dimension(122, 24));
        name.setBackground(ColorScheme.DARK_GRAY_COLOR);
        name.setForeground(Color.WHITE);
        name.setCaretColor(Color.WHITE);
        name.getAccessibleContext().setAccessibleName("NPC name");
        card.putClientProperty("nameField", name);
        Runnable rename = () -> {
            if (disposed || !entries.contains(entry) || entry.npc.equals(name.getText())) return;
            entry.npc = name.getText();
            toggle.setText(entry.npc.isEmpty() ? "New NPC" : entry.npc);
            persist();
        };
        name.addActionListener(event -> rename.run());
        name.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent event) { rename.run(); }
        });
        nameRow.add(name, BorderLayout.CENTER);
        body.add(nameRow);
        body.add(Box.createVerticalStrut(6));
        body.add(colorRow("Remaining HP", entry, true));
        body.add(Box.createVerticalStrut(4));
        body.add(colorRow("Missing HP", entry, false));
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    private JPanel colorRow(String label, HealthbarRules.Entry entry, boolean remaining) {
        JPanel row = row();
        JLabel text = new JLabel(label);
        text.setForeground(ColorScheme.TEXT_COLOR);
        row.add(text, BorderLayout.WEST);
        JButton button = new JButton();
        decorate(button);
        button.setPreferredSize(new Dimension(26, 22));
        button.getAccessibleContext().setAccessibleName(label + " color picker");
        swatch(button, remaining ? entry.remaining : entry.missing);
        button.addActionListener(event -> picker.open(this, entry.npc + " - " + label,
            new Color(remaining ? entry.remaining : entry.missing), chosen -> {
                if (disposed || !entries.contains(entry)) return;
                if (remaining) entry.remaining = chosen.getRGB() & 0xffffff;
                else entry.missing = chosen.getRGB() & 0xffffff;
                swatch(button, chosen.getRGB());
                try { preview.accept(HealthbarRules.serialize(entries)); }
                catch (IllegalArgumentException ignored) { /* An unnamed draft does not replace valid rules. */ }
            }, () -> { if (!disposed && entries.contains(entry)) persist(); }));
        row.add(button, BorderLayout.EAST);
        return row;
    }

    private static void updateActive(AbstractButton button, HealthbarRules.Entry entry) {
        button.setForeground(entry.enabled ? Color.WHITE : Color.GRAY);
        button.setToolTipText(entry.enabled ? "Disable NPC" : "Enable NPC");
        button.getAccessibleContext().setAccessibleName("Active NPC");
    }

    private static JPanel row() {
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        return row;
    }

    private static JButton action(String name, int glyph) {
        JButton button = new JButton(new Glyph(glyph));
        decorate(button);
        button.setPreferredSize(new Dimension(23, 24));
        button.setToolTipText(name);
        button.getAccessibleContext().setAccessibleName(name);
        return button;
    }

    private static void decorate(AbstractButton button) {
        button.setBorder(BorderFactory.createEmptyBorder(3, 3, 3, 3));
        button.setForeground(Color.WHITE);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private static void swatch(JButton button, int rgb) {
        button.setToolTipText(HealthbarRules.hex(rgb));
        button.setIcon(new Icon() {
            public int getIconWidth() { return 18; }
            public int getIconHeight() { return 14; }
            public void paintIcon(Component c, Graphics g, int x, int y) {
                g.setColor(ColorScheme.BORDER_COLOR); g.fillRect(x, y, 18, 14);
                g.setColor(new Color(rgb & 0xffffff)); g.fillRect(x + 1, y + 1, 16, 12);
            }
        });
    }

    private void persist() {
        if (disposed) return;
        try {
            String value = HealthbarRules.serialize(entries);
            String previous = saved;
            saved = value;
            try { save.accept(value); }
            catch (RuntimeException ex) { saved = previous; throw ex; }
            error.setVisible(false);
        } catch (IllegalArgumentException ex) { error("Check NPC names.", ex.getMessage()); }
        catch (RuntimeException ex) { error("Could not save.", null); }
    }

    private void error(String message, String detail) {
        error.setText(message);
        error.setToolTipText(detail);
        error.setVisible(true);
        revalidate();
    }

    private static final class Glyph implements Icon {
        static final int PLUS = 0, RIGHT = 1, DOWN = 2, EYE = 3, TRASH = 4;
        private final int type;
        Glyph(int type) { this.type = type; }
        public int getIconWidth() { return 14; }
        public int getIconHeight() { return 14; }
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.translate(x, y);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(component.getForeground());
            g.setStroke(new BasicStroke(1.5f));
            if (type == PLUS) { g.drawLine(7, 2, 7, 12); g.drawLine(2, 7, 12, 7); }
            else if (type == RIGHT) g.fillPolygon(new int[]{4, 9, 4}, new int[]{3, 7, 11}, 3);
            else if (type == DOWN) g.fillPolygon(new int[]{3, 11, 7}, new int[]{4, 4, 9}, 3);
            else if (type == EYE) {
                g.drawOval(1, 4, 12, 7); g.fillOval(5, 6, 4, 4);
                if (component instanceof AbstractButton && !((AbstractButton) component).isSelected()) g.drawLine(2, 12, 12, 2);
            } else { g.drawLine(2, 3, 12, 3); g.drawLine(5, 1, 9, 1); g.drawRect(4, 4, 6, 8); }
            g.dispose();
        }
    }
}
