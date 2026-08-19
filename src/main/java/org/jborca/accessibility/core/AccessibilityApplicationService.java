package org.jborca.accessibility.core;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.diagnostic.Logger;
import org.jborca.accessibility.ui.GlobalAccessibilityWatcher;

@Service(Service.Level.APP)
public final class AccessibilityApplicationService {
    private static final Logger LOG = Logger.getInstance(AccessibilityApplicationService.class);
    private final GlobalAccessibilityWatcher watcher;

    public AccessibilityApplicationService() {
        watcher = new GlobalAccessibilityWatcher();
        watcher.start();
        LOG.info("JB Orca Accessibility Bridge started: UI/menu/completion monitoring enabled");
    }

    public static AccessibilityApplicationService getInstance() {
        return ApplicationManager.getApplication().getService(AccessibilityApplicationService.class);
    }
}
