#!/bin/sh
# sign.sh IN.apk OUT.apk KEY.jks: signs a built app for a release. The passphrase is in PASS. Refuses a key other than the one whose certificate is in tools/key.sha256: phones would not take the update
set -e; cd "$(dirname "$0")/.."; . tools/env.sh; B=$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -1); export PASS
"${B}apksigner" sign --ks "$3" --ks-key-alias "${ALIAS:-onemony}" --ks-pass env:PASS --key-pass env:PASS --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false --out "$2" "$1"
HAS=$("${B}apksigner" verify --print-certs "$2" | sed -n 's/.*certificate SHA-256 digest: //p' | sort -u); WANT=$(tr -d ':\n' < tools/key.sha256 | tr A-F a-f)
[ "$HAS" = "$WANT" ] || { rm -f "$2"; echo "signed with another key than tools/key.sha256 names: $HAS" >&2; exit 1; }
"${B}zipalign" -c 4 "$2"; ! "${B}aapt2" dump badging "$2" | grep -q application-debuggable || { rm -f "$2"; echo "a debug build is not for others" >&2; exit 1; }
echo "signed: $2"
