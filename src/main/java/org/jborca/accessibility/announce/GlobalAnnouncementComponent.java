package org.jborca.accessibility.announce;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleState;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A live accessibility node that is actually attached to the active IDEA window.
 * A detached Swing component is not exposed through the Java accessibility tree,
 * so changing its AccessibleContext is not sufficient for Orca/AT-SPI.
 */
final class GlobalAnnouncementComponent {
    private static final Map<Window, JLabel> HOSTS = new WeakHashMap<>();

    private GlobalAnnouncementComponent() {}

    static void announce(String text) {
        String value = normalize(text);
        if (value.isBlank()) return;

        Runnable task = () -> {
            Window window = activeWindow();
            if (window == null) return;

            JLabel label = HOSTS.get(window);
            if (label == null || label.getParent() == null) {
                label = createHost(window);
                if (label == null) return;
                HOSTS.put(window, label);
            }

            AccessibleContext ac = label.getAccessibleContext();
            String old = ac.getAccessibleName();
            String eventValue = value + " ";
            ac.setAccessibleName(eventValue);
            ac.setAccessibleDescription(value);
            ac.firePropertyChange(AccessibleContext.ACCESSIBLE_NAME_PROPERTY, old, eventValue);
            ac.firePropertyChange(AccessibleContext.ACCESSIBLE_DESCRIPTION_PROPERTY, null, value);
            ac.firePropertyChange(AccessibleContext.ACCESSIBLE_STATE_PROPERTY, null, AccessibleState.FOCUSED);
            ac.firePropertyChange(AccessibleContext.ACCESSIBLE_VISIBLE_DATA_PROPERTY, null, value);
        };

        if (SwingUtilities.isEventDispatchThread()) task.run();
        else SwingUtilities.invokeLater(task);
    }

    private static JLabel createHost(Window window) {
        if (!(window instanceof javax.swing.RootPaneContainer rpc)) return null;
        JRootPane root = rpc.getRootPane();
        if (root == null) return null;

        JLabel label = new JLabel();
        label.setFocusable(false);
        label.setEnabled(false);
        label.setOpaque(false);
        label.setVisible(true);
        label.setBounds(0, 0, 1, 1);
        label.getAccessibleContext().setAccessibleName("JB Orca announcements");
        label.getAccessibleContext().setAccessibleDescription("JB Orca announcements");

        JLayeredPane layeredPane = root.getLayeredPane();
        layeredPane.add(label, JLayeredPane.PALETTE_LAYER);
        layeredPane.revalidate();
        layeredPane.repaint();
        return label;
    }

    private static Window activeWindow() {
        Window window = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();
        if (window != null && window.isShowing()) return window;

        for (Window candidate : Window.getWindows()) {
            if (candidate.isShowing() && candidate instanceof javax.swing.RootPaneContainer) return candidate;
        }
        return null;
    }

    private static String normalize(String text) {
        return text == null ? "" : text.replace('\n', ' ').replace('\r', ' ').replaceAll("\\s+", " ").trim();
    }
}
