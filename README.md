# JB Orca Accessibility Bridge 0.2.5

This release focuses on three issues found during real Orca testing on Debian:

- IntelliJ completion is now connected to `LookupManagerListener`/`LookupListener` instead of an 80 ms background poll. This makes the first completion item and arrow-key selection deterministic.
- IntelliJ/Swing menu selection is observed directly through `MenuSelectionManager`, improving File/Edit/etc. menus and Applications/context menus.
- Run/Debug/Test console editors are detected by IntelliJ's `EditorKind.CONSOLE` and by editor focus. When the console editor receives focus, Orca announces the editor and the current line; document changes announce the changed output line.

Build with Java 25 and IntelliJ Platform 2026.2.1:

```bash
gradle clean build
```

The existing `scripts/run-intellij-orca.sh` remains available for the installed IntelliJ launcher.


## 0.2.5 accessibility fixes

- Completion announcements are delivered through an accessible node attached to the active IDEA window and a temporary accessibility event on the focused editor.
- Main menus and context menus announce the actual selected JMenuItem as well as the attached live node.
- Dialog focus is announced after the UI settles; text fields include their current value, and combo boxes/spinners/check boxes expose their selected value/state.
- Target platform updated to IntelliJ IDEA 2026.2.1.

## Debian prerequisites

```bash
sudo apt update
sudo apt install orca libatk-wrapper-java libatk-wrapper-java-jni
```
