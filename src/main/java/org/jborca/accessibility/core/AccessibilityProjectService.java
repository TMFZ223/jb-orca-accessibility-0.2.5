package org.jborca.accessibility.core;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.editor.event.CaretEvent;
import com.intellij.openapi.editor.event.CaretListener;
import com.intellij.openapi.editor.Editor;
import org.jetbrains.annotations.NotNull;
import org.jborca.accessibility.announce.OrcaAnnouncer;
import org.jborca.accessibility.editor.EditorDocumentAccessibility;

public final class AccessibilityProjectService implements Disposable {
    private final Project project;
    private final CaretListener caretListener = new CaretListener() {
        @Override
        public void caretPositionChanged(@NotNull CaretEvent event) {
            announceEditorPosition(event.getEditor());
        }
    };

    public AccessibilityProjectService(Project project) {
        this.project = project;
        EditorFactory.getInstance().getEventMulticaster().addCaretListener(caretListener, this);
        EditorDocumentAccessibility.install(this);
    }

    private void announceEditorPosition(Editor editor) {
        if (editor == null || editor.getDocument() == null) return;
        int offset = editor.getCaretModel().getOffset();
        int line = editor.getDocument().getLineNumber(offset);
        int start = editor.getDocument().getLineStartOffset(line);
        int end = editor.getDocument().getLineEndOffset(line);
        String text = editor.getDocument().getText().substring(start, end);
        String prefix = "Line " + (line + 1) + ", column " + (offset - start + 1);
        OrcaAnnouncer.announce(editor.getComponent(), prefix + ": " + text);
    }

    @Override
    public void dispose() {
    }
}
