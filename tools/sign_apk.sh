#!/usr/bin/env bash
# Signs an APK in place with the permanent key from SIGNING_KEY (a base64 PKCS #12 file) and
# SIGNING_PASSWORD. Without them it leaves the APK as it is, signed with a debug key.
set -euo pipefail
apk=$1

# Pasting can add line breaks.
SIGNING_KEY=$(printf %s "${SIGNING_KEY:-}" | tr -d '[:space:]')
SIGNING_PASSWORD=$(printf %s "${SIGNING_PASSWORD:-}" | tr -d '[:space:]')
export SIGNING_PASSWORD

if [ -z "$SIGNING_KEY" ] && [ -z "$SIGNING_PASSWORD" ]; then
  echo "::notice::No signing key is set, so this build keeps its debug key and can't update an installed app."
  exit 0
fi
if [ -z "$SIGNING_KEY" ] || [ -z "$SIGNING_PASSWORD" ]; then
  echo "::error::Only one of the secrets SIGNING_KEY and SIGNING_PASSWORD is set. Both are needed."
  exit 1
fi

sdk=${ANDROID_HOME//\\//}
apksigner=$(ls -d "$sdk"/build-tools/*/lib/apksigner.jar | sort -V | tail -1)

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
if ! printf %s "$SIGNING_KEY" | base64 -d > "$work/key.p12"; then
  echo "::error::The secret SIGNING_KEY is not complete. Paste it again."
  exit 1
fi

java -jar "$apksigner" sign --ks "$work/key.p12" --ks-type PKCS12 --ks-pass env:SIGNING_PASSWORD "$apk"
java -jar "$apksigner" verify --print-certs "$apk"
