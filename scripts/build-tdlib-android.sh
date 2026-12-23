#!/usr/bin/env bash
set -euo pipefail

# Reproducible Android TDLib build using the official upstream Dockerfile.
# Override TDLIB_COMMIT only when intentionally upgrading the upstream pin.
TDLIB_COMMIT="${TDLIB_COMMIT:-efc8bd090f5e26358dab9019714202c79ce5723e}"
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WORK_DIR="${RUNNER_TEMP:-/tmp}/winkgram-tdlib-build"
SOURCE_DIR="$WORK_DIR/tdlib-source"
OUTPUT_DIR="$WORK_DIR/output"
EXTRACT_DIR="$WORK_DIR/extracted"

# Reuse a previously built, commit-matched TDLib installation (for example from Actions cache).
if [[ -s "$ROOT_DIR/app/src/main/java/org/drinkless/tdlib/Client.java" ]] &&
   [[ -s "$ROOT_DIR/app/src/main/java/org/drinkless/tdlib/TdApi.java" ]] &&
   [[ -s "$ROOT_DIR/app/src/main/assets/tdlib-build-info.txt" ]] &&
   grep -Fxq "Commit: $TDLIB_COMMIT" "$ROOT_DIR/app/src/main/assets/tdlib-build-info.txt" &&
   [[ -s "$ROOT_DIR/app/src/main/jniLibs/arm64-v8a/libtdjni.so" ]] &&
   [[ -s "$ROOT_DIR/app/src/main/jniLibs/armeabi-v7a/libtdjni.so" ]] &&
   [[ -s "$ROOT_DIR/app/src/main/jniLibs/x86_64/libtdjni.so" ]]; then
  echo "Reusing cached TDLib $TDLIB_COMMIT; skipping native rebuild."
  exit 0
fi

rm -rf "$WORK_DIR"
mkdir -p "$WORK_DIR" "$OUTPUT_DIR" "$EXTRACT_DIR"

echo "Fetching official TDLib source at $TDLIB_COMMIT"
git init "$SOURCE_DIR"
git -C "$SOURCE_DIR" remote add origin https://github.com/tdlib/td.git
git -C "$SOURCE_DIR" fetch --depth=1 origin "$TDLIB_COMMIT"
git -C "$SOURCE_DIR" checkout --detach FETCH_HEAD

echo "Building official TDLib Android Java/JNI artifacts"
# The upstream Dockerfile adds a GitHub API cache-buster URL. GitHub may rate-limit
# that unauthenticated endpoint; the source commit is already pinned above.
sed -i '/version.json/d' "$SOURCE_DIR/example/android/Dockerfile"
docker buildx build \
  --platform linux/amd64 \
  --build-arg "COMMIT_HASH=$TDLIB_COMMIT" \
  --build-arg "TDLIB_INTERFACE=Java" \
  --output "type=local,dest=$OUTPUT_DIR" \
  "$SOURCE_DIR/example/android"

ARCHIVE="$OUTPUT_DIR/tdlib.zip"
test -s "$ARCHIVE"
unzip -q "$ARCHIVE" -d "$EXTRACT_DIR"

TDLIB_ROOT="$EXTRACT_DIR/tdlib"
test -s "$TDLIB_ROOT/java/org/drinkless/tdlib/Client.java"
test -s "$TDLIB_ROOT/java/org/drinkless/tdlib/TdApi.java"

for abi in arm64-v8a armeabi-v7a x86_64; do
  test -s "$TDLIB_ROOT/libs/$abi/libtdjni.so"
done

mkdir -p "$ROOT_DIR/app/src/main/java/org/drinkless/tdlib"
mkdir -p "$ROOT_DIR/app/src/main/jniLibs"
cp -R "$TDLIB_ROOT/java/." "$ROOT_DIR/app/src/main/java/"
cp -R "$TDLIB_ROOT/libs/." "$ROOT_DIR/app/src/main/jniLibs/"

mkdir -p "$ROOT_DIR/app/src/main/assets"
cp "$SOURCE_DIR/LICENSE_1_0.txt" "$ROOT_DIR/app/src/main/assets/TDLIB-LICENSE-BOOST-1.0.txt"
cat > "$ROOT_DIR/app/src/main/assets/tdlib-build-info.txt" <<EOF
Upstream: https://github.com/tdlib/td
Commit: $TDLIB_COMMIT
Interface: Java + JNI
ABIs: arm64-v8a, armeabi-v7a, x86_64
EOF

echo "TDLib native libraries and Java bindings installed into app/src/main."
