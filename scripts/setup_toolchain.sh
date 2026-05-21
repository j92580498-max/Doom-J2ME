#!/usr/bin/env bash
# Download the build-time dependencies (MIDP/CLDC API stubs from MicroEmulator
# and ProGuard 5.3.3) used by scripts/build.sh.  Idempotent: re-running just
# refreshes anything missing.
#
# Usage: ./scripts/setup_toolchain.sh [target-dir]
# Default target-dir: /home/ubuntu/j2me-tools

set -euo pipefail

TOOLS="${1:-/home/ubuntu/j2me-tools}"
STUBS="$TOOLS/stubs"

mkdir -p "$STUBS"

download() {
    local url="$1"
    local out="$2"
    if [[ -f "$out" ]]; then
        return
    fi
    echo "fetching $(basename "$out") ..."
    curl -sSL -o "$out" "$url"
}

download "https://repo1.maven.org/maven2/com/github/mcpat/apistubs/cldc-1.1-stub/1.0.1/cldc-1.1-stub-1.0.1.jar" \
    "$STUBS/cldc11.jar"
download "https://repo1.maven.org/maven2/com/github/mcpat/apistubs/midp-2.0-stub/1.0/midp-2.0-stub-1.0.jar" \
    "$STUBS/midp20.jar"
download "https://repo1.maven.org/maven2/net/sf/proguard/proguard-base/5.3.3/proguard-base-5.3.3.jar" \
    "$TOOLS/pg5.zip"

echo "toolchain ready under $TOOLS"
