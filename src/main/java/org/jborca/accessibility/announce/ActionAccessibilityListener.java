package org.jborca.accessibility.announce;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.Presentation;
import com.intellij.openapi.actionSystem.ex.AnActionListener;
import org.jetbrains.annotations.NotNull;

/** Announces the semantic name of actions when IntelliJ executes them. */
public final class ActionAccessibilityListener implements AnActionListener {
    @Override
    public void beforeActionPerformed(@NotNull AnAction action, @NotNull AnActionEvent event) {
        Presentation p = event.getPresentation();
        String text = p.getText();
        if (text == null || text.isBlank()) text = p.getDescription();
        if (text != null && !text.isBlank()) OrcaAnnouncer.announceTransient(text);
    }
}
