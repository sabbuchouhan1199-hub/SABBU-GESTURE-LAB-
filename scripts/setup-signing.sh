#!/usr/bin/env bash
# Run from a trusted checkout with GitHub CLI authenticated as the repository owner.
set -euo pipefail
umask 077
repo=sabbuchouhan1199-hub/SABBU-GESTURE-LAB-
existing=$(gh secret list -R "$repo" --json name --jq '.[].name')
if grep -Fxq PROTON_SIGNING_KEY <<< "$existing"; then
  echo "Proton already has a signing secret. Keep the existing identity."; exit 1
fi
key="${1:?Pass a private backup path outside the checkout, e.g. ~/proton-signing.pem}"
if [[ ! -e "$key" ]]; then
  (set -o noclobber; openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 > "$key")
fi
gh secret set PROTON_SIGNING_KEY --repo "$repo" < "$key"
echo "Proton signing configured. Keep the private backup in a secure owner-controlled location."
