#!/usr/bin/env bash
# Runs ON the pod: every panorama in $WORK/in/*.jpg -> splats with each generator.
#   bash convert.sh                      # da360 + sharp360, stride 1
#   GENERATORS="da360" STRIDE=2 bash convert.sh
set -euo pipefail
WORK=${WORK:-/workspace}
GENERATORS=${GENERATORS:-"da360 sharp360"}
STRIDE=${STRIDE:-1}
cd "$WORK/SPAG4d" && source .venv/bin/activate
mkdir -p "$WORK/out"
for pano in "$WORK"/in/*.jpg; do
  name=$(basename "$pano" .jpg)
  for gen in $GENERATORS; do
    out="$WORK/out/$name-$gen.ply"
    echo "== $name / $gen"
    case $gen in
      sharp360) python -m spag4d convert "$pano" "$out" --generator sharp360 --side-count 8 ;;
      *)        python -m spag4d convert "$pano" "$out" --generator "$gen" --stride "$STRIDE" ;;
    esac
    ls -la "$out"
  done
done
