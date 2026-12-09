#!/usr/bin/env sh
# Lightweight Gradle bootstrapper. It downloads the pinned Gradle distribution once,
# then delegates to it. This keeps the repository free of a checked-in wrapper JAR.
set -eu
APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
GRADLE_VERSION="9.6.0"
GRADLE_USER_HOME="${GRADLE_USER_HOME:-$HOME/.gradle}"
INSTALL_DIR="$GRADLE_USER_HOME/manual-distributions/gradle-$GRADLE_VERSION"
GRADLE_BIN="$INSTALL_DIR/bin/gradle"
if [ ! -x "$GRADLE_BIN" ]; then
    mkdir -p "$GRADLE_USER_HOME/manual-distributions"
    TEMP_ZIP="$GRADLE_USER_HOME/manual-distributions/gradle-$GRADLE_VERSION.zip"
    if [ ! -f "$TEMP_ZIP" ]; then
        if command -v curl >/dev/null 2>&1; then
            curl -fL --retry 3 "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" -o "$TEMP_ZIP"
        elif command -v wget >/dev/null 2>&1; then
            wget -O "$TEMP_ZIP" "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip"
        else
            echo "Install curl or wget to download Gradle $GRADLE_VERSION." >&2
            exit 1
        fi
    fi
    unzip -q -o "$TEMP_ZIP" -d "$GRADLE_USER_HOME/manual-distributions"
fi
exec "$GRADLE_BIN" -p "$APP_HOME" "$@"
