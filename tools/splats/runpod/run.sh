#!/usr/bin/env bash
# Runs on the Mac: sends panoramas to the pod over SSH, converts, brings the splats back.
#   POD="root@<ip> -p <port> -i ~/.ssh/id_ed25519" tools/splats/runpod/run.sh <hike> [<hike> ...]
# Panoramas are read from assets-src/raw/worlds/<hike>/pano.jpg; results land in
# assets-src/raw/worlds/<hike>/spag4d/. Then convert with place_world.py --source spag4d.
set -euo pipefail
: "${POD:?set POD to the SSH target of the pod, e.g. root@1.2.3.4 -p 22022 -i ~/.ssh/id_ed25519}"
ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
HERE="$(cd "$(dirname "$0")" && pwd)"
read -r -a SSH <<<"$POD"
host=${SSH[0]}; opts=("${SSH[@]:1}")
port=22; key=()
for ((i=0; i<${#opts[@]}; i++)); do
  case ${opts[$i]} in -p) port=${opts[$((i+1))]} ;; -i) key=(-i "${opts[$((i+1))]}") ;; esac
done
ssh_() { ssh -p "$port" "${key[@]}" -o StrictHostKeyChecking=accept-new "$host" "$@"; }
scp_() { scp -P "$port" "${key[@]}" -o StrictHostKeyChecking=accept-new "$@"; }

ssh_ "mkdir -p /workspace/in /workspace/out"
scp_ "$HERE/setup.sh" "$HERE/convert.sh" "$host:/workspace/"
for hike in "$@"; do scp_ "$ROOT/assets-src/raw/worlds/$hike/pano.jpg" "$host:/workspace/in/$hike.jpg"; done
ssh_ "test -d /workspace/SPAG4d/.venv || bash /workspace/setup.sh"
ssh_ "cd /workspace && GENERATORS='${GENERATORS:-da360 sharp360}' STRIDE='${STRIDE:-1}' bash convert.sh"
for hike in "$@"; do
  mkdir -p "$ROOT/assets-src/raw/worlds/$hike/spag4d"
  scp_ "$host:/workspace/out/$hike-*.ply" "$ROOT/assets-src/raw/worlds/$hike/spag4d/"
done
echo "done; remember to stop the pod (billing runs while it is up)"
