#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
dir=app/src/main/assets
file="$dir/hand_landmarker.task"
digest=fbc2a30080c3c557093b5ddfc334698132eb341044ccee322ccf8bcf3607cde1
verify() { echo "$digest  $1" | sha256sum --check --status; }
if [[ -f "$file" ]] && verify "$file"; then exit 0; fi
mkdir -p "$dir"
stage=$(mktemp "$dir/.hand-model.XXXXXX")
trap 'rm -f "$stage"' EXIT
curl --fail --location --retry 3 --silent --show-error \
  https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/1/hand_landmarker.task -o "$stage"
verify "$stage"
mv "$stage" "$file"
