#!/bin/sh
# secrets.sh: gives GitHub Actions the key that releases are signed with (docs/releasing.md). Reads the key and the passphrase's file that local.env names; both go to GitHub encrypted and cannot be read there again
set -e; cd "$(dirname "$0")/.."; . tools/env.sh; need "the key" "$ONEMONY_KEY"; need "the passphrase's file" "$ONEMONY_KEY_PASS_FILE"
base64 < "$ONEMONY_KEY" | tr -d '\n' | gh secret set ONEMONY_KEY; tr -d '\n' < "$ONEMONY_KEY_PASS_FILE" | gh secret set ONEMONY_KEY_PASS; gh secret list
