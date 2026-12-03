#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if [[ $# -eq 0 ]]; then set -- assembleDebug; fi
if [[ -x ./gradlew ]]; then exec ./gradlew "$@"; fi
exec gradle "$@"
