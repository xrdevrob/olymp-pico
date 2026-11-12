#!/bin/bash
# run_extras.sh <outdir> <apk> <lang> <prefix>
S=$(dirname "$0"); cd /Users/rob/Developer/olymp-pico/.claude/worktrees/polish-qa-b2293c
A=( $(python3 $S/gen_extras.py $3 $4 $S) )
$S/qa_run.sh "$1" "$2" "${A[@]}" 2>&1 | grep --line-buffered -v waiting
