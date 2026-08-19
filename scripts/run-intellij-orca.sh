#!/usr/bin/env bash
set -euo pipefail

# Debian: Java ATK Wrapper exposes Swing accessibility through AT-SPI2.
# Install: sudo apt install libatk-wrapper-java libatk-wrapper-java-jni orca
# The property must be present before the IDE JVM initializes AWT.

if ! dpkg-query -W -f='${Status}' libatk-wrapper-java 2>/dev/null | grep -q 'install ok installed'; then
  echo "Missing libatk-wrapper-java. Install it with: sudo apt install libatk-wrapper-java libatk-wrapper-java-jni orca" >&2
  exit 1
fi

IDEA_BIN="${IDEA_BIN:-$(command -v idea || true)}"
if [[ -z "$IDEA_BIN" ]]; then
  echo "Set IDEA_BIN to your IntelliJ IDEA launcher, for example: /opt/idea/bin/idea.sh" >&2
  exit 1
fi

export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Djavax.accessibility.assistive_technologies=org.GNOME.Accessibility.AtkWrapper"
exec "$IDEA_BIN" "$@"
