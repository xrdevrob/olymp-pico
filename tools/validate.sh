#!/usr/bin/env bash
# PICO's full workflow validation, with every app-owned brand color from design-spec.json.
#   tools/validate.sh [extra validate_workflow_and_build.sh flags]
set -euo pipefail
cd "$(dirname "$0")/.."
colors=()
while IFS= read -r c; do colors+=(--design-color "$c"); done < <(python3 -c "
import json
for k, v in json.load(open('.scratch/design-spec.json'))['theme']['brandColors'].items(): print(f'{k}={v}')")
exec bash .claude/skills/spatial-design-to-app/scripts/validate_workflow_and_build.sh . \
  --input-mode intent_only --generation-mode new_project --design-gate-result designer_passed "${colors[@]}" "$@"
