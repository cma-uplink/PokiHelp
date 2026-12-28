#!/usr/bin/env bash
# bash tools/boards/run.sh <name> <test filter>... [-- <board id or folder prefix>...]: draws the boards, then the sheets.
# <name> is this worktree's Gradle registry name. Waits for one of three machine-wide slots.
cd "$(dirname "$0")/../.."; WT="$(pwd -W 2>/dev/null || pwd)"; N="$1"; shift; T=(); while [ $# -gt 0 ] && [ "$1" != "--" ]; do T+=(--tests "$1"); shift; done; shift
LOG="app/build/boards-run.log"; mkdir -p app/build
bash C:/Users/Administrator/AppData/Local/Temp/claude/s/964607959542/scratchpad/gradle-slot.sh "$WT" "$N" :app:testDebugUnitTest "${T[@]}" :app:recordRoborazziDebug -Pboards -PtestForks=2 --continue > "$LOG" 2>&1; echo "gradle exit $?"
grep -E "^e: |FAILED|went wrong|Exception" "$LOG" | cut -c1-300 | head -30
python -I tools/boards/boards.py sheet "$@"
