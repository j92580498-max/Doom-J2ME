#!/usr/bin/env bash
# Build the Doom J2ME MIDlet into Doom.jar + Doom.jad.
#
# Requires: OpenJDK 8 (for -source/-target 1.4 compilation) and the
# MicroEmulator CLDC/MIDP stubs downloaded under tools/stubs/.  ProGuard 5.x is
# used both to obfuscate and to preverify the classes (CLDC requires
# preverified bytecode).
#
# Usage: ./scripts/build.sh

set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$ROOT/build"
CLS="$OUT/classes"
JAR_DIR="$OUT/jar"
TOOLS="${J2ME_TOOLS_DIR:-/home/ubuntu/j2me-tools}"
JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-8-openjdk-amd64}"

export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"

STUBS_CP="$TOOLS/stubs/cldc11.jar:$TOOLS/stubs/midp20.jar"
PROGUARD_JAR="$TOOLS/pg5.zip"

if [[ ! -f "$TOOLS/stubs/cldc11.jar" || ! -f "$TOOLS/stubs/midp20.jar" ]]; then
    echo "Missing MIDP/CLDC stubs in $TOOLS/stubs/" >&2
    echo "Re-run scripts/setup_toolchain.sh to download them." >&2
    exit 1
fi

if [[ ! -f "$PROGUARD_JAR" ]]; then
    echo "Missing ProGuard at $PROGUARD_JAR" >&2
    echo "Re-run scripts/setup_toolchain.sh." >&2
    exit 1
fi

rm -rf "$OUT"
mkdir -p "$CLS" "$JAR_DIR"

echo "[1/4] compiling Java sources..."
SOURCES=$(find "$ROOT/src" -name '*.java')
javac -source 1.4 -target 1.4 \
    -bootclasspath "$STUBS_CP" -d "$CLS" \
    -nowarn \
    $SOURCES
JAVAC_RC=$?
if [[ $JAVAC_RC -ne 0 ]]; then
    echo "javac failed (exit $JAVAC_RC)" >&2
    exit $JAVAC_RC
fi

echo "[2/4] preverifying / shrinking with ProGuard..."
PG_CFG="$OUT/proguard.cfg"
cat > "$PG_CFG" <<EOF
-injars $CLS
-outjars $OUT/classes-preverified.jar
-libraryjars $TOOLS/stubs/cldc11.jar
-libraryjars $TOOLS/stubs/midp20.jar
-microedition
-dontwarn
-dontnote
-dontoptimize
-dontobfuscate
-dontshrink
-keep public class * extends javax.microedition.midlet.MIDlet {
    public protected *;
}
EOF
java -jar "$PROGUARD_JAR" @"$PG_CFG"

echo "[3/4] assembling jar..."
unzip -q -o "$OUT/classes-preverified.jar" -d "$JAR_DIR"
cp "$ROOT/res/icon.png" "$JAR_DIR/icon.png"
mkdir -p "$JAR_DIR/META-INF"
cp "$ROOT/res/MANIFEST.MF" "$JAR_DIR/META-INF/MANIFEST.MF"

# Drop META-INF/MANIFEST.MF copied from the preverified jar
rm -f "$JAR_DIR/META-INF/MANIFEST.MF~" || true

# Embed the shareware doom1.wad if available (4.2 MB; ok for j2me-loader, too
# big for real S500i — the user can then strip it and re-zip if needed).
WAD_SRC="${DOOM_WAD:-/home/ubuntu/wads/doom1.wad}"
if [[ -f "$WAD_SRC" ]]; then
    cp "$WAD_SRC" "$JAR_DIR/doom1.wad"
    echo "  bundled doom1.wad ($(stat -c%s "$WAD_SRC") bytes)"
else
    echo "  WARNING: $WAD_SRC missing; jar will not contain doom1.wad"
fi

JAR_OUT="$OUT/Doom.jar"
( cd "$JAR_DIR" && zip -q -r -X "$JAR_OUT" META-INF . )

echo "[4/4] writing JAD..."
JAR_SIZE=$(stat -c%s "$JAR_OUT")
sed "s/__JAR_SIZE__/$JAR_SIZE/" "$ROOT/res/Doom.jad.template" > "$OUT/Doom.jad"

echo "OK: $JAR_OUT ($JAR_SIZE bytes)"
echo "    $OUT/Doom.jad"
