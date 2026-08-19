package org.jborca.accessibility.ui;

import org.jborca.accessibility.announce.OrcaAnnouncer;

import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.*;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.event.TreeSelectionEvent;
import java.awt.*;
import java.awt.event.AWTEventListener;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.util.Timer;
import java.util.TimerTask;

/**
 * Generic Swing accessibility fallback. IntelliJ uses a mixture of Swing,
 * JBPopup and custom UI components, so we observe both accessibility focus and
 * Swing menu selection changes.
 */
public final class GlobalAccessibilityWatcher {
    private static final String INSTALLED = "jb.orca.listeners.installed";
    private final AWTEventListener listener = this::handle;
    private final Timer timer = new Timer("jb-orca-accessibility", true);
    private String lastMenuAnnouncement = "";
    private Component lastFocusedComponent;
    private final ChangeListener menuSelectionListener = this::menuSelectionChanged;

    public void start() {
        Toolkit.getDefaultToolkit().addAWTEventListener(listener,
                AWTEvent.FOCUS_EVENT_MASK | AWTEvent.WINDOW_EVENT_MASK |
                AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK);
        MenuSelectionManager.defaultManager().addChangeListener(menuSelectionListener);
        timer.scheduleAtFixedRate(new TimerTask() {
            @Override public void run() {
                scanVisibleWindows();
                announceSelectedMenuPath();
            }
        }, 300, 200);
    }

    private void handle(AWTEvent event) {
        if (event instanceof FocusEvent focus && focus.getID() == FocusEvent.FOCUS_GAINED) {
            Component c = focus.getComponent();
            lastFocusedComponent = c;
            installComponentListeners(c);
            announceComponentDelayed(c, 70);
        } else if (event instanceof WindowEvent window && window.getID() == WindowEvent.WINDOW_OPENED) {
            timer.schedule(new TimerTask() {
                @Override public void run() { scan(window.getWindow()); }
            }, 100);
        } else if (event instanceof KeyEvent key && key.getID() == KeyEvent.KEY_RELEASED) {
            if (isNavigationKey(key)) {
                timer.schedule(new TimerTask() {
                    @Override public void run() {
                        announceSelectedMenuPath();
                        announceFocusedComponentIfChanged();
                    }
                }, 80);
            }
        }
    }

    private boolean isNavigationKey(KeyEvent key) {
        return key.getKeyCode() == KeyEvent.VK_ESCAPE ||
                key.getKeyCode() == KeyEvent.VK_UP || key.getKeyCode() == KeyEvent.VK_DOWN ||
                key.getKeyCode() == KeyEvent.VK_LEFT || key.getKeyCode() == KeyEvent.VK_RIGHT ||
                key.getKeyCode() == KeyEvent.VK_CONTEXT_MENU || key.getKeyCode() == KeyEvent.VK_TAB;
    }

    private void announceFocusedComponentIfChanged() {
        Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (focused != null && focused != lastFocusedComponent) {
            lastFocusedComponent = focused;
            installComponentListeners(focused);
            announceComponent(focused);
        }
    }

    private void announceComponentDelayed(Component c, long delayMs) {
        timer.schedule(new TimerTask() {
            @Override public void run() { announceComponent(c); }
        }, delayMs);
    }

    private void scanVisibleWindows() {
        for (Window w : Window.getWindows()) if (w.isShowing()) scan(w);
    }

    private void scan(Window window) {
        if (window instanceof Container c) scanContainer(c);
    }

    private void scanContainer(Container root) {
        for (Component c : root.getComponents()) {
            enhance(c);
            installComponentListeners(c);
            if (c instanceof Container child) scanContainer(child);
        }
    }

    private void enhance(Component c) {
        if (!(c instanceof Accessible accessible)) return;
        AccessibleContext ac = accessible.getAccessibleContext();
        if (ac == null) return;

        String candidate = semanticText(c);
        if (candidate != null && (ac.getAccessibleName() == null || ac.getAccessibleName().isBlank())) {
            ac.setAccessibleName(stripMarkup(candidate));
        }
    }

    private void installComponentListeners(Component c) {
        if (!(c instanceof JComponent jc)) return;
        if (Boolean.TRUE.equals(jc.getClientProperty(INSTALLED))) return;
        jc.putClientProperty(INSTALLED, Boolean.TRUE);

        if (c instanceof JTree tree) {
            tree.addTreeSelectionListener((TreeSelectionEvent e) -> announceTree(tree));
        } else if (c instanceof JList<?> list) {
            list.addListSelectionListener((ListSelectionListener) e -> {
                if (!e.getValueIsAdjusting()) announceList(list);
            });
        } else if (c instanceof JTable table) {
            table.getSelectionModel().addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting()) announceTable(table);
            });
        } else if (c instanceof JTextArea area) {
            area.getDocument().addDocumentListener(new DocumentListener() {
                public void insertUpdate(DocumentEvent e) { announceTextChange(area); }
                public void removeUpdate(DocumentEvent e) { announceTextChange(area); }
                public void changedUpdate(DocumentEvent e) { }
            });
        }

        if (c instanceof JMenuItem item) {
            item.addChangeListener(e -> {
                if (item.isArmed() || item.isSelected()) announceMenuItem(item);
            });
        }
        if (c instanceof JPopupMenu popup) {
            popup.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
                public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) {
                    installPopupChildren(popup);
                    announcePopup(popup);
                }
                public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) { }
                public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) { }
            });
            installPopupChildren(popup);
        }
    }

    private void installPopupChildren(JPopupMenu popup) {
        for (Component child : popup.getComponents()) {
            installComponentListeners(child);
            if (child instanceof Container container) scanContainer(container);
        }
    }

    private void announceComponent(Component component) {
        if (!(component instanceof Accessible accessible)) return;
        AccessibleContext ac = accessible.getAccessibleContext();
        if (ac == null) return;

        String name = componentAnnouncement(component);
        if (name != null) OrcaAnnouncer.announceTransient(name);

        if (component instanceof JMenuItem item) announceMenuItem(item);
        if (component instanceof JTree tree) announceTree(tree);
        if (component instanceof JList<?> list) announceList(list);
        if (component instanceof JTable table) announceTable(table);
    }

    private String componentAnnouncement(Component c) {
        if (!(c instanceof Accessible accessible)) return null;
        AccessibleContext ac = accessible.getAccessibleContext();
        if (ac == null) return null;

        String accessibleName = firstNonBlank(ac.getAccessibleName());
        String value = null;

        if (c instanceof JComboBox<?> combo) {
            Object selected = combo.getSelectedItem();
            value = selected == null ? null : selected.toString();
            return formatLabelValue(accessibleName, value);
        }
        if (c instanceof JSpinner spinner) {
            Object valueObject = spinner.getValue();
            value = valueObject == null ? null : valueObject.toString();
            return formatLabelValue(accessibleName, value);
        }
        if (c instanceof JCheckBox checkBox || c instanceof JRadioButton) {
            AbstractButton button = (AbstractButton)c;
            String label = firstNonBlank(button.getText(), accessibleName);
            if (label == null) return null;
            return label + (button.isSelected() ? ", selected" : ", not selected");
        }
        if (c instanceof AbstractButton button) {
            return firstNonBlank(button.getText(), accessibleName, button.getToolTipText());
        }
        if (c instanceof JTextField field) {
            return formatLabelValue(accessibleName, field.getText());
        }
        if (c instanceof JTextArea area && isConsoleLike(area)) {
            return currentLine(area);
        }
        if (c instanceof JLabel label) return firstNonBlank(label.getText(), accessibleName);
        if (c instanceof JList<?> list) {
            Object selected = list.getSelectedValue();
            return selected == null ? accessibleName : selected.toString();
        }
        if (c instanceof JTree tree) {
            Object selected = tree.getLastSelectedPathComponent();
            return selected == null ? accessibleName : selected.toString();
        }
        return firstNonBlank(accessibleName, semanticText(c));
    }

    private String formatLabelValue(String label, String value) {
        if (label == null && value == null) return null;
        if (label == null) return stripMarkup(value);
        if (value == null || value.isBlank()) return stripMarkup(label);
        return stripMarkup(label) + ": " + stripMarkup(value);
    }

    private String semanticText(Component c) {
        if (c instanceof JMenuItem item) return firstNonBlank(item.getText(), item.getToolTipText());
        if (c instanceof AbstractButton button) return firstNonBlank(button.getText(), button.getToolTipText());
        if (c instanceof JLabel label) return label.getText();
        if (c instanceof JTextField field) return field.getText();
        String n = c.getName();
        return n == null || n.isBlank() ? c.getClass().getSimpleName() : n;
    }

    private void announceTree(JTree tree) {
        Object node = tree.getLastSelectedPathComponent();
        if (node != null) OrcaAnnouncer.announceTransient(node.toString());
    }

    private void announceList(JList<?> list) {
        Object value = list.getSelectedValue();
        if (value != null) OrcaAnnouncer.announceTransient(value.toString());
    }

    private void announceTable(JTable table) {
        int row = table.getSelectedRow();
        if (row < 0) return;
        StringBuilder b = new StringBuilder();
        for (int col = 0; col < table.getColumnCount(); col++) {
            Object value = table.getValueAt(row, col);
            if (value != null) {
                if (!b.isEmpty()) b.append(", ");
                b.append(table.getColumnName(col)).append(": ").append(value);
            }
        }
        if (!b.isEmpty()) OrcaAnnouncer.announceTransient(b.toString());
    }

    private void announceTextChange(JTextArea area) {
        if (!isConsoleLike(area)) return;
        String line = currentLine(area);
        if (!line.isBlank()) OrcaAnnouncer.announceTransient(line);
    }

    private String currentLine(JTextArea area) {
        String text = area.getText();
        if (text == null || text.isBlank()) return "";
        int caret = Math.max(0, Math.min(area.getCaretPosition(), text.length()));
        int start = text.lastIndexOf('\n', Math.max(0, caret - 1)) + 1;
        int end = text.indexOf('\n', caret);
        if (end < 0) end = text.length();
        return text.substring(start, end).trim();
    }

    private void menuSelectionChanged(ChangeEvent event) {
        announceSelectedMenuPath();
    }

    private void announceSelectedMenuPath() {
        MenuElement[] path = MenuSelectionManager.defaultManager().getSelectedPath();
        if (path.length == 0) return;
        MenuElement selected = path[path.length - 1];
        if (selected instanceof JMenuItem item) announceMenuItem(item);
    }

    private void announceMenuItem(JMenuItem item) {
        String text = firstNonBlank(item.getText(), item.getAccessibleContext().getAccessibleName(), item.getToolTipText());
        if (text == null) return;
        String value = stripMarkup(text) + (item.isEnabled() ? "" : ", disabled");
        if (value.equals(lastMenuAnnouncement)) return;
        lastMenuAnnouncement = value;

        // Update the actual menu item's accessible object and also use the
        // attached live node. This covers both Swing's normal focus events and
        // IntelliJ's custom JBPopup menu implementation.
        OrcaAnnouncer.announce(item, value);
        OrcaAnnouncer.announceTransient(value);
    }

    private void announcePopup(JPopupMenu popup) {
        MenuElement[] path = MenuSelectionManager.defaultManager().getSelectedPath();
        if (path.length > 0 && path[path.length - 1] instanceof JMenuItem item) {
            announceMenuItem(item);
            return;
        }
        if (popup.getComponentCount() > 0 && popup.getComponent(0) instanceof JMenuItem item) {
            announceMenuItem(item);
        }
    }

    private boolean isConsoleLike(Component c) {
        StringBuilder s = new StringBuilder();
        for (Component p = c; p != null; p = p.getParent()) {
            s.append(' ').append(p.getClass().getName());
            if (p instanceof JComponent jc && jc.getName() != null) s.append(' ').append(jc.getName());
        }
        String x = s.toString().toLowerCase(java.util.Locale.ROOT);
        return x.contains("console") || x.contains("terminal") || x.contains("runcontent") ||
                x.contains("debugger") || x.contains("testresults") || x.contains("diff");
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) if (v != null && !v.isBlank()) return stripMarkup(v.trim());
        return null;
    }

    private static String stripMarkup(String value) {
        if (value == null) return null;
        return value.replaceAll("<[^>]+>", "").replace("&nbsp;", " ").replaceAll("\\s+", " ").trim();
    }
}
