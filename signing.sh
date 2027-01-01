#!/usr/bin/env bash
set -euo pipefail
: "${RELEASE_STORE_B64:?Missing release keystore}" "${RELEASE_PASSWORD:?Missing keystore password}" "${RELEASE_CERT_SHA256:?Missing release certificate fingerprint}" "${RELEASE_ALIAS:?Missing alias}"
umask 077
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
printf '%s' "$RELEASE_STORE_B64" | base64 --decode > "$work/release.jks"
apksigner sign --ks "$work/release.jks" --ks-key-alias "$RELEASE_ALIAS" --ks-pass env:RELEASE_PASSWORD --key-pass env:RELEASE_PASSWORD --out "$work/app.apk" "$1"
actual=$(apksigner verify --print-certs "$work/app.apk" | awk '/^Signer #1 certificate SHA-256 digest:/ {print $NF}')
test "$actual" = "$RELEASE_CERT_SHA256" || { echo 'Unexpected signing certificate' >&2; exit 1; }
mv "$work/app.apk" "$2"
