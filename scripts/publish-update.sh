#!/usr/bin/env bash
set -euo pipefail
tag="proton-$PROTON_BUILD_NUMBER"
last_tag=$(gh api --paginate "repos/$GITHUB_REPOSITORY/releases?per_page=100" --jq '.[] | select(.draft == false and .prerelease == false) | .tag_name' | sed -n 's/^proton-\([0-9]*\)$/\1/p' | sort -nr | head -1)
if [[ -n "$last_tag" ]] && ((last_tag >= PROTON_BUILD_NUMBER)); then
  echo "Build $last_tag is already published. Leaving the newer or equal feed in place."
  exit 0
fi
mkdir -p dist
/usr/bin/python3 scripts/sign-update.py candidate/proton-unsigned.apk dist/CORNOL-GEXOR.apk > "$RUNNER_TEMP/sign-report"
signer=$(tail -1 "$RUNNER_TEMP/sign-report")
if [[ -n "$last_tag" ]]; then
  gh release download "proton-$last_tag" -p proton.json -O "$RUNNER_TEMP/previous.json"
  [[ "$(jq -r .signer "$RUNNER_TEMP/previous.json")" == "$signer" ]] || { echo "Signing identity changed; publication stopped."; exit 1; }
fi
notes=$(git log -1 --format=%s "$GITHUB_SHA")
hindi=""
if [[ -z "$last_tag" ]] || ! git diff --quiet "proton-$last_tag" "$GITHUB_SHA" -- update-notes.json; then
  notes=$(jq -er '.en | strings | select(length > 0)' update-notes.json)
  hindi=$(jq -r '.hi // ""' update-notes.json)
fi
jq -n --argjson code "$PROTON_BUILD_NUMBER" --arg notes "${notes:0:320}" --arg hi "${hindi:0:320}" \
  --arg signer "$signer" --arg sha "$(sha256sum dist/CORNOL-GEXOR.apk | cut -d' ' -f1)" \
  --argjson bytes "$(stat -c '%s' dist/CORNOL-GEXOR.apk)" \
  '{package:"com.gexor.proton",code:$code,notes:$notes,hi:$hi,sha256:$sha,bytes:$bytes,signer:$signer}' > dist/proton.json
if ! gh release view "$tag" >/dev/null 2>&1; then
  gh release create "$tag" --draft --target "$GITHUB_SHA" --title "CORNOL GEXOR · build $PROTON_BUILD_NUMBER" --notes "$notes"
fi
[[ "$(gh release view "$tag" --json isDraft --jq .isDraft)" == true ]]
gh release upload "$tag" dist/CORNOL-GEXOR.apk dist/proton.json --clobber
gh release edit "$tag" --draft=false --latest
