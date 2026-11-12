#!/bin/bash
# run_lang.sh <outdir> <apk> <lang> <prefix> : survey + extras in one hold
S=$(dirname "$0"); cd /Users/rob/Developer/olymp-pico/.claude/worktrees/polish-qa-b2293c
A=( $(python3 $S/gen2.py $3 $4 $S 2>/dev/null) $(python3 $S/gen_extras.py $3 $4 $S) )
echo "batches: ${#A[@]}"
$S/qa_run.sh "$1" "$2" "${A[@]}" 2>&1 | grep --line-buffered -v waiting
