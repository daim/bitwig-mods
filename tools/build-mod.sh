#!/bin/sh
# tools/build-mod.sh <mod folder>: builds a Patchbay mod into out/<mod-id>/ and out/<mod-id>-<version>.zip
set -eu
MOD_DIR=${1:?usage: tools/build-mod.sh <mod folder>}
MOD_DIR=$(cd "$MOD_DIR" && pwd)
: "${BML:?set BML to Patchbay's install folder}"
: "${BITWIG_JAVA:?set BITWIG_JAVA to Bitwig's Contents/Java folder}"
JBIN=${JAVA_HOME:+$JAVA_HOME/bin/}
ROOT=$(cd "$(dirname "$0")/.." && pwd)
OUT="$ROOT/out"; mkdir -p "$OUT"
ID=$(sed -n 's/.*"id": *"\([^"]*\)".*/\1/p' "$MOD_DIR/mod.json" | head -n 1)
VERSION=$(sed -n 's/.*"version": *"\([^"]*\)".*/\1/p' "$MOD_DIR/mod.json" | head -n 1)
# compile-only stubs of Bitwig's classes, made once
[ -f "$OUT/compile.jar" ] || "${JBIN}java" -jar "$BML/modkit/bml-modkit.jar" compile-jar "$BITWIG_JAVA/bitwig.jar" "$OUT/compile.jar"
CP="$OUT/compile.jar:$BITWIG_JAVA/libs.jar:$BML/modkit/bml-api.jar"
set --
for fw in $(sed -n 's/.*"classpath_mods": *\[\(.*\)\].*/\1/p' "$MOD_DIR/build.json" | tr -d '" ' | tr ',' ' '); do
  fid=${fw%@*}; CP="$CP:$BML/mods/$fid/helper.jar"; set -- "$@" "$BML/mods/$fid/helper.jar"
done
CLS="$OUT/$ID-classes"; rm -rf "$CLS"; mkdir -p "$CLS"
find "$MOD_DIR/src" -name '*.java' > "$OUT/$ID-sources.txt"
"${JBIN}javac" --release 21 -nowarn -d "$CLS" -cp "$CP" @"$OUT/$ID-sources.txt"
"${JBIN}java" -jar "$BML/modkit/bml-modkit.jar" finish "$CLS" "$OUT/$ID-hooks.json" "$BITWIG_JAVA/bitwig.jar" "$BITWIG_JAVA/libs.jar" "$@"
DEST="$OUT/$ID"; rm -rf "$DEST"; mkdir -p "$DEST"
(cd "$CLS" && "${JBIN}jar" --create --file "$DEST/helper.jar" .)
cp "$MOD_DIR/mod.json" "$MOD_DIR/README.md" "$DEST/"
[ -d "$MOD_DIR/package" ] && cp -R "$MOD_DIR/package/." "$DEST/"
[ -d "$MOD_DIR/images" ] && cp -R "$MOD_DIR/images" "$DEST/"
mkdir -p "$DEST/src" && cp -R "$MOD_DIR/src/." "$DEST/src/"
(cd "$DEST" && find . -type f ! -name SHA256SUMS.txt | sed 's|^\./||' | LC_ALL=C sort | while read -r f; do shasum -a 256 "$f"; done > SHA256SUMS.txt)
rm -f "$OUT/$ID-$VERSION.zip"; (cd "$OUT" && zip -qrX "$ID-$VERSION.zip" "$ID")
echo "built $OUT/$ID-$VERSION.zip"
