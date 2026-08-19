package org.jborca.accessibility.announce;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;

public final class TestAnnouncementAction extends AnAction {
    @Override
    public void actionPerformed(AnActionEvent e) {
        OrcaAnnouncer.announceTransient("JB Orca Accessibility Bridge is working");
    }
}
