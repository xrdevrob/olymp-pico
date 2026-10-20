#!/usr/bin/env bash
# PICO's full workflow validation, with every app-owned brand color from design-spec.json.
#   tools/validate.sh [extra validate_workflow_and_build.sh flags]
#
# The validator runs on the app module (its documented "module inside a Gradle root" mode), not
# the repo root: its design-style step scans <target>/src/main/java and otherwise falls back to
# the whole target, which would lint PICO's own example code under .claude/skills. The module
# sees the shared receipts through app/.scratch -> ../.scratch. The architecture checker only
# finds Main.kt from the repo root (its A1 size rule), so that check also runs on the root first.
set -euo pipefail
cd "$(dirname "$0")/.."
SCRIPTS=.claude/skills/spatial-design-to-app/scripts
[ -L app/.scratch ] || ln -s ../.scratch app/.scratch
colors=()
while IFS= read -r c; do colors+=(--design-color "$c"); done < <(python3 -c "
import json
for k, v in json.load(open('.scratch/design-spec.json'))['theme']['brandColors'].items(): print(f'{k}={v}')")
echo "[validate.sh] architecture conventions on the repo root (Main.kt size rule)"
python3 "$SCRIPTS/check_architecture.py" --target .
exec bash "$SCRIPTS/validate_workflow_and_build.sh" app \
  --input-mode intent_only --generation-mode new_project --design-gate-result designer_passed "${colors[@]}" "$@"
