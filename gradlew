#!/usr/bin/env bash
# AndroidIDE launcher: use the Gradle executable supplied by the IDE.
set -e
if command -v gradle >/dev/null 2>&1; then
    exec gradle "$@"
fi
echo "Gradle executable not found. In AndroidIDE Terminal run: gradle --version" >&2
exit 1
