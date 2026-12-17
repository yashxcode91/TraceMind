#!/usr/bin/env bash
set -uo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PYTHON_BIN="${PYTHON_BIN:-python3}"
if [[ "$PYTHON_BIN" == */* && "$PYTHON_BIN" != /* ]]; then
  PYTHON_BIN="$ROOT_DIR/$PYTHON_BIN"
fi
FAILED=0

run() {
  local label="$1"
  shift
  printf '\n== %s ==\n' "$label"
  if "$@"; then
    printf 'PASS: %s\n' "$label"
  else
    printf 'FAIL: %s\n' "$label"
    FAILED=1
  fi
}

run_in() {
  local directory="$1"
  local label="$2"
  shift 2
  run "$label" bash -c 'cd "$1" && shift && exec "$@"' _ "$directory" "$@"
}

run_in "$ROOT_DIR/anomaly-detector" "anomaly-detector Python tests" \
  "$PYTHON_BIN" -m unittest discover -s tests -v
run_in "$ROOT_DIR/rca-agent" "rca-agent Python tests" \
  "$PYTHON_BIN" -m unittest discover -s tests -v
run_in "$ROOT_DIR" "project configuration tests" \
  "$PYTHON_BIN" -m unittest discover -s tests -v

if command -v mvn >/dev/null 2>&1; then
  for service in order-service inventory-service payment-service notification-service; do
    run "${service} Maven tests" mvn -B -f "$ROOT_DIR/services/$service/pom.xml" test
  done
else
  printf '\nFAIL: Java tests require Maven (mvn was not found).\n'
  FAILED=1
fi

run_in "$ROOT_DIR/dashboard" "dashboard Node tests" npm test

if [[ "$FAILED" -ne 0 ]]; then
  printf '\nOne or more test suites failed.\n' >&2
  exit 1
fi

printf '\nAll test suites passed.\n'
