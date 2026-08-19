package org.jborca.accessibility.announce;

import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleState;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Component;
import java.util.Map;
import java.util.WeakHashMap;

public final class OrcaAnnouncer {
    private static final Map<Component, String> LAST = new WeakHashMap<>();

    private OrcaAnnouncer() {}

    public static void announce(Component component, String text) {
        if (component == null || text == null || text.isBlank()) return;
        String normalized = normalize(text);
        synchronized (LAST) {
            if (normalized.equals(LAST.get(component))) return;
            LAST.put(component, normalized);
        }

        if (!(component instanceof Accessible accessible)) {
            announceTransient(normalized);
            return;
        }
        AccessibleContext context = accessible.getAccessibleContext();
        if (context == null) {
            announceTransient(normalized);
            return;
        }

        String old = context.getAccessibleName();
        context.setAccessibleName(normalized);
        context.setAccessibleDescription(normalized);
        context.firePropertyChange(AccessibleContext.ACCESSIBLE_NAME_PROPERTY, old, normalized);
        context.firePropertyChange(AccessibleContext.ACCESSIBLE_DESCRIPTION_PROPERTY, null, normalized);
        context.firePropertyChange(AccessibleContext.ACCESSIBLE_STATE_PROPERTY, null, AccessibleState.FOCUSED);
    }

    /** Announces through an accessible node attached to the active IDEA window. */
    public static void announceTransient(String text) {
        GlobalAnnouncementComponent.announce(text);
    }

    /**
     * Sends a focused accessibility event from the current component without
     * permanently replacing its semantic name. Useful for completion: the
     * editor must remain the focused object, but Orca needs the completion item
     * as the event payload.
     */
    public static void announceFocused(Component component, String text) {
        if (component == null || text == null || text.isBlank() ||
                !(component instanceof Accessible accessible)) {
            announceTransient(text);
            return;
        }
        AccessibleContext context = accessible.getAccessibleContext();
        if (context == null) {
            announceTransient(text);
            return;
        }

        String normalized = normalize(text);
        String oldName = context.getAccessibleName();
        String oldDescription = context.getAccessibleDescription();
        context.setAccessibleName(normalized);
        context.setAccessibleDescription(normalized);
        context.firePropertyChange(AccessibleContext.ACCESSIBLE_NAME_PROPERTY, oldName, normalized);
        context.firePropertyChange(AccessibleContext.ACCESSIBLE_DESCRIPTION_PROPERTY, oldDescription, normalized);
        context.firePropertyChange(AccessibleContext.ACCESSIBLE_STATE_PROPERTY, null, AccessibleState.FOCUSED);

        // Restore the editor's original semantic name after the AT-SPI event has
        // had a chance to propagate. Focus is never moved to another component.
        Runnable restore = () -> {
            if (context.getAccessibleName() != null && context.getAccessibleName().equals(normalized)) {
                context.setAccessibleName(oldName);
                context.setAccessibleDescription(oldDescription);
                context.firePropertyChange(AccessibleContext.ACCESSIBLE_NAME_PROPERTY, normalized, oldName);
                context.firePropertyChange(AccessibleContext.ACCESSIBLE_DESCRIPTION_PROPERTY, normalized, oldDescription);
            }
        };
        if (SwingUtilities.isEventDispatchThread()) {
            new Timer(180, e -> restore.run()).start();
        } else {
            SwingUtilities.invokeLater(() -> new Timer(180, e -> restore.run()).start());
        }
    }

    private static String normalize(String text) {
        return text.replace('\n', ' ').replace('\r', ' ').replaceAll("\\s+", " ").trim();
    }
}
