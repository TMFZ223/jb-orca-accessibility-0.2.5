package org.jborca.accessibility.completion;

import com.intellij.codeInsight.lookup.Lookup;
import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.codeInsight.lookup.LookupEvent;
import com.intellij.codeInsight.lookup.LookupListener;
import com.intellij.codeInsight.lookup.LookupManagerListener;
import com.intellij.openapi.editor.Editor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jborca.accessibility.announce.OrcaAnnouncer;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Announces IntelliJ completion lookup changes. The announcement is sent both
 * through an attached AT-SPI live node and through the currently focused editor,
 * because JetBrains completion popups may be custom-rendered and not exposed as
 * ordinary Swing menu items.
 */
public final class CompletionAccessibility implements LookupManagerListener {
    private final Map<Lookup, LookupListener> listeners = new IdentityHashMap<>();
    private final Map<Lookup, LookupElement> lastItems = new IdentityHashMap<>();

    @Override
    public void activeLookupChanged(@Nullable Lookup oldLookup, @Nullable Lookup newLookup) {
        if (oldLookup != null) {
            LookupListener oldListener = listeners.remove(oldLookup);
            if (oldListener != null) oldLookup.removeLookupListener(oldListener);
            lastItems.remove(oldLookup);
        }
        if (newLookup == null) return;

        LookupListener listener = new LookupListener() {
            @Override
            public void lookupShown(@NotNull LookupEvent event) {
                announce(event.getLookup(), true);
            }

            @Override
            public void currentItemChanged(@NotNull LookupEvent event) {
                announce(event.getLookup(), false);
            }

            @Override
            public void lookupCanceled(@NotNull LookupEvent event) {
                lastItems.remove(event.getLookup());
            }
        };

        newLookup.addLookupListener(listener);
        listeners.put(newLookup, listener);
        announce(newLookup, true);
    }

    private void announce(@NotNull Lookup lookup, boolean force) {
        LookupElement item = lookup.getCurrentItem();
        if (item == null) {
            if (lookup.getItems().isEmpty()) return;
            item = lookup.getItems().get(0);
        }

        LookupElement previous = lastItems.get(lookup);
        if (!force && previous == item) return;
        lastItems.put(lookup, item);

        int index = lookup.getItems().indexOf(item);
        int total = lookup.getItems().size();
        StringBuilder message = new StringBuilder(item.getLookupString());
        if (index >= 0 && total > 1) {
            message.append(", ").append(index + 1).append(" of ").append(total);
        }

        String text = message.toString();
        OrcaAnnouncer.announceTransient(text);

        Editor editor = lookup.getEditor();
        if (editor != null) {
            // The editor is the AT-SPI object that already owns keyboard focus.
            // Firing an accessibility-name/state change gives Orca a second,
            // focused object to observe without stealing focus from completion.
            OrcaAnnouncer.announceFocused(editor.getContentComponent(), text);
        }
    }
}
