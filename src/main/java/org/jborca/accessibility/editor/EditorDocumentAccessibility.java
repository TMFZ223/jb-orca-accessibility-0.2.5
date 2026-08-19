package org.jborca.accessibility.editor;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.editor.EditorKind;
import com.intellij.openapi.editor.ex.EditorEx;
import com.intellij.openapi.editor.ex.FocusChangeListener;
import com.intellij.openapi.editor.event.CaretEvent;
import com.intellij.openapi.editor.event.CaretListener;
import com.intellij.openapi.editor.event.DocumentEvent;
import com.intellij.openapi.editor.event.DocumentListener;
import com.intellij.openapi.editor.event.EditorFactoryEvent;
import com.intellij.openapi.editor.event.EditorFactoryListener;
import org.jetbrains.annotations.NotNull;
import org.jborca.accessibility.announce.OrcaAnnouncer;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Accessibility support for IntelliJ text editors, with special handling for
 * Run/Debug/Test Console editors. Console output is an IntelliJ Editor, not a
 * JTextArea, so Swing-only accessibility cannot reliably expose it.
 */
public final class EditorDocumentAccessibility {
    private EditorDocumentAccessibility() {}

    public static void install(@NotNull Disposable parentDisposable) {
        EditorFactory factory = EditorFactory.getInstance();
        Map<Editor, Disposable> editorDisposables = new IdentityHashMap<>();

        EditorFactoryListener factoryListener = new EditorFactoryListener() {
            @Override
            public void editorCreated(@NotNull EditorFactoryEvent event) {
                attach(event.getEditor());
            }

            @Override
            public void editorReleased(@NotNull EditorFactoryEvent event) {
                Editor editor = event.getEditor();
                Disposable editorDisposable = editorDisposables.remove(editor);
                if (editorDisposable != null) {
                    Disposer.dispose(editorDisposable);
                }
            }

            private void attach(Editor editor) {
                if (!(editor instanceof EditorEx ex) || editorDisposables.containsKey(editor)) return;
                Disposable editorDisposable = Disposer.newDisposable();
                editorDisposables.put(editor, editorDisposable);
                ex.addFocusListener(new EditorFocusListener(), editorDisposable);
            }
        };

        factory.addEditorFactoryListener(factoryListener, parentDisposable);

        factory.getEventMulticaster().addCaretListener(new CaretListener() {
            @Override
            public void caretPositionChanged(@NotNull CaretEvent event) {
                Editor editor = event.getEditor();
                if (isConsoleLike(editor)) {
                    announceCurrentLine(editor, "");
                }
            }
        }, parentDisposable);

        factory.getEventMulticaster().addDocumentListener(new DocumentListener() {
            @Override
            public void documentChanged(@NotNull DocumentEvent event) {
                for (Editor editor : factory.getEditors(event.getDocument())) {
                    if (isConsoleLike(editor)) {
                        announceLineAtOffset(editor, event.getOffset());
                    }
                }
            }
        }, parentDisposable);

        for (Editor editor : factory.getAllEditors()) {
            if (editor instanceof EditorEx ex && !editorDisposables.containsKey(editor)) {
                Disposable editorDisposable = Disposer.newDisposable();
                editorDisposables.put(editor, editorDisposable);
                ex.addFocusListener(new EditorFocusListener(), editorDisposable);
            }
        }
    }

    private static final class EditorFocusListener implements FocusChangeListener {
        @Override
        public void focusGained(@NotNull Editor editor) {
            if (!isConsoleLike(editor)) return;
            OrcaAnnouncer.announceTransient(editor.getEditorKind() == EditorKind.CONSOLE
                    ? "Console editor"
                    : "Output editor");
            announceCurrentLine(editor, "");
        }

        @Override
        public void focusLost(@NotNull Editor editor) {
            // Intentionally empty. Focus changes are observed on gain only.
        }

    }

    private static void announceLineAtOffset(@NotNull Editor editor, int offset) {
        Document doc = editor.getDocument();
        if (doc.getTextLength() == 0) return;
        int safeOffset = Math.max(0, Math.min(offset, doc.getTextLength()));
        int line = doc.getLineNumber(safeOffset);
        int start = doc.getLineStartOffset(line);
        int end = doc.getLineEndOffset(line);
        String text = doc.getText().substring(start, end).trim();
        if (!text.isBlank()) {
            OrcaAnnouncer.announceTransient(text);
            return;
        }

        // If the changed line is empty (common when output ends with a newline),
        // announce the nearest previous non-empty line instead.
        for (int i = line - 1; i >= 0; i--) {
            String previous = doc.getText().substring(doc.getLineStartOffset(i), doc.getLineEndOffset(i)).trim();
            if (!previous.isBlank()) {
                OrcaAnnouncer.announceTransient(previous);
                return;
            }
        }
    }

    private static void announceCurrentLine(@NotNull Editor editor, String prefix) {
        Document doc = editor.getDocument();
        int textLength = doc.getTextLength();
        if (textLength == 0) {
            OrcaAnnouncer.announceTransient(prefix.isBlank() ? "Empty editor" : prefix + ", empty editor");
            return;
        }
        int offset = Math.max(0, Math.min(editor.getCaretModel().getOffset(), textLength));
        int line = doc.getLineNumber(offset);
        int start = doc.getLineStartOffset(line);
        int end = doc.getLineEndOffset(line);
        String text = doc.getText().substring(start, end).trim();
        String message = text.isBlank() ? "Empty line" : text;
        if (!prefix.isBlank()) message = prefix + ": " + message;
        OrcaAnnouncer.announceTransient(message);
    }

    private static boolean isConsoleLike(@NotNull Editor editor) {
        if (editor.getEditorKind() == EditorKind.CONSOLE) return true;

        StringBuilder s = new StringBuilder();
        for (java.awt.Component p = editor.getComponent(); p != null; p = p.getParent()) {
            s.append(' ').append(p.getClass().getName());
            if (p instanceof javax.swing.JComponent jc && jc.getName() != null) {
                s.append(' ').append(jc.getName());
            }
        }
        String x = s.toString().toLowerCase(java.util.Locale.ROOT);
        return x.contains("console")
                || x.contains("terminal")
                || x.contains("runcontent")
                || x.contains("debugger")
                || x.contains("testresults")
                || x.contains("diff");
    }
}
