#!/usr/bin/env bash

set -euo pipefail
umask 077

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
source "${ROOT_DIR}/scripts/lib/mcp.sh"

if [[ "$(uname -s)" == 'Linux' && -z "${DISPLAY:-}" ]]; then
  printf '%s\n' \
    'Offline UI verification requires a real X display for the pinned GTK2 ScritchUI backend.' \
    'No emulator was started. Run this lane in a graphical session; do not use a virtual X server.' >&2
  exit 69
fi

MCP_PORT="$(mcp_pick_port)"
WORK_DIR="$(mktemp -d "${TMPDIR:-/tmp}/telegrammicro-ui-smoke.XXXXXX")"
ARTIFACT_DIR="${TELEGRAM_MICRO_UI_ARTIFACT_DIR:-${ROOT_DIR}/artifacts/ui-smoke/$(date -u +%Y%m%dT%H%M%SZ)-$$}"
STATE_DIR="${WORK_DIR}/state"
LOG_FILE="${ARTIFACT_DIR}/emulator.log"
SNAPSHOT_FILE="${WORK_DIR}/snapshot.json"
SCREENSHOT_RESPONSE_FILE="${WORK_DIR}/screenshot.json"
SCREENSHOT_FILE="${ARTIFACT_DIR}/first-install.png"
RUNNER_PID=''

cleanup() {
  if [[ -n "${RUNNER_PID}" ]] && kill -0 "${RUNNER_PID}" >/dev/null 2>&1; then
    kill "${RUNNER_PID}" >/dev/null 2>&1 || true
    wait "${RUNNER_PID}" >/dev/null 2>&1 || true
  fi
  "${ROOT_DIR}/scripts/stop-emulator.sh" "${MCP_PORT}" >/dev/null 2>&1 || true
  case "${WORK_DIR}" in
    "${TMPDIR:-/tmp}"/telegrammicro-ui-smoke.*) rm -rf "${WORK_DIR}" ;;
  esac
}
trap cleanup EXIT

mkdir -p "${ARTIFACT_DIR}" "${STATE_DIR}"

SQUIRRELJME_MCP_PORT="${MCP_PORT}" \
TELEGRAM_MICRO_EMULATOR_STATE_DIR="${STATE_DIR}" \
SQUIRRELJME_VM_ARGS='-Xemulator:hosted' \
  "${ROOT_DIR}/scripts/run.sh" >"${LOG_FILE}" 2>&1 &
RUNNER_PID=$!

mcp_wait_until_ready "${MCP_PORT}" telegrammicro-ui-smoke 120

for ((attempt = 0; attempt < 30; ++attempt)); do
  if grep -q 'ENTROPY REQUIRED: network startup deferred.' "${LOG_FILE}"; then
    break
  fi
  kill -0 "${RUNNER_PID}" >/dev/null 2>&1 || break
  sleep 1
done
if ! grep -q 'ENTROPY REQUIRED: network startup deferred.' "${LOG_FILE}"; then
  printf 'The first-install entropy gate was not observed. See %s.\n' "${LOG_FILE}" >&2
  exit 1
fi
if grep -Eq 'BOOTSTRAP READY:|RECONNECT START:' "${LOG_FILE}"; then
  printf 'Network startup occurred before first-install entropy collection.\n' >&2
  exit 1
fi

if ! mcp_wait_for_surface_capture "${MCP_PORT}" "${SNAPSHOT_FILE}" \
  "${SCREENSHOT_RESPONSE_FILE}" "${SCREENSHOT_FILE}"; then
  printf 'The MCP capture did not contain a rendered application screen. See %s.\n' \
    "${LOG_FILE}" >&2
  exit 1
fi
if grep -Eq 'BOOTSTRAP READY:|RECONNECT START:|INCOMPLETE CODE|Exception in thread|VMException' "${LOG_FILE}"; then
  printf 'Unexpected startup or emulator failure during the entropy gate. See %s.\n' "${LOG_FILE}" >&2
  exit 1
fi

printf 'Offline first-install UI smoke passed.\n'
printf 'screenshot=%s\nlog=%s\n' "${SCREENSHOT_FILE}" "${LOG_FILE}"
