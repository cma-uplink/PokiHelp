#!/usr/bin/env bash
# bash tools/boards/run.sh <name> <test filter>... [-- <board id or folder prefix>...]: draws the boards, then the sheets.
# <name> is this worktree's Gradle registry name. GRADLE_SLOT: an optional script that queues Gradle runs.
cd "$(dirname "$0")/../.."; WT="$(pwd -W 2>/dev/null || pwd)"; N="$1"; shift; T=(); while [ $# -gt 0 ] && [ "$1" != "--" ]; do T+=(--tests "$1"); shift; done; shift
LOG="app/build/boards-run.log"; mkdir -p app/build
if [ -n "${GRADLE_SLOT:-}" ]; then RUN=(bash "$GRADLE_SLOT" "$WT" "$N"); else RUN=(./gradlew); fi
"${RUN[@]}" :app:testDebugUnitTest "${T[@]}" :app:recordRoborazziDebug -Pboards -PtestForks=2 --continue > "$LOG" 2>&1; echo "gradle exit $?"
grep -E "^e: |FAILED|went wrong|Exception" "$LOG" | cut -c1-300 | head -30
python -I tools/boards/boards.py sheet "$@"
