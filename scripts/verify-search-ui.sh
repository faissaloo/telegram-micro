#!/usr/bin/env bash

set -euo pipefail
umask 077

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
source "${ROOT_DIR}/scripts/common.sh"
source "${ROOT_DIR}/scripts/lib/mcp.sh"

if [[ "$(uname -s)" == 'Linux' && -z "${DISPLAY:-}" ]]; then
  printf '%s\n' \
    'Offline search UI verification requires a real X display for the pinned GTK2 ScritchUI backend.' \
    'No emulator was started. Run this lane in a graphical session; do not use a virtual X server.' >&2
  exit 69
fi

MCP_PORT="$(mcp_pick_port)"
WORK_DIR="$(mktemp -d "${TMPDIR:-/tmp}/telegrammicro-search-ui.XXXXXX")"
ARTIFACT_DIR="${TELEGRAM_MICRO_UI_ARTIFACT_DIR:-${ROOT_DIR}/artifacts/ui-smoke/$(date -u +%Y%m%dT%H%M%SZ)-search-$$}"
STATE_DIR="${WORK_DIR}/state"
LOG_FILE="${ARTIFACT_DIR}/emulator.log"
SNAPSHOT_FILE="${WORK_DIR}/snapshot.json"
SCREENSHOT_RESPONSE_FILE="${WORK_DIR}/screenshot.json"
SCREENSHOT_FILE="${ARTIFACT_DIR}/message-search-results.png"
HISTORY_SCREENSHOT_FILE="${ARTIFACT_DIR}/message-search-context.png"
RUNNER_PID=''

cleanup() {
  if [[ -n "${RUNNER_PID}" ]] && kill -0 "${RUNNER_PID}" >/dev/null 2>&1; then
    kill "${RUNNER_PID}" >/dev/null 2>&1 || true
    wait "${RUNNER_PID}" >/dev/null 2>&1 || true
  fi
  "${ROOT_DIR}/scripts/stop-emulator.sh" "${MCP_PORT}" >/dev/null 2>&1 || true
  case "${WORK_DIR}" in
    "${TMPDIR:-/tmp}"/telegrammicro-search-ui.*) rm -rf "${WORK_DIR}" ;;
  esac
}
trap cleanup EXIT

mkdir -p "${ARTIFACT_DIR}" "${STATE_DIR}"
build_test_suite >/dev/null

SQUIRRELJME_MCP_PORT="${MCP_PORT}" \
TELEGRAM_MICRO_EMULATOR_STATE_DIR="${STATE_DIR}" \
SQUIRRELJME_VM_ARGS='-Xemulator:hosted' \
  run_built_suite SearchFixture "${TEST_JAR}" >"${LOG_FILE}" 2>&1 &
RUNNER_PID=$!

mcp_wait_until_ready "${MCP_PORT}" telegrammicro-search-ui 120

for ((attempt = 0; attempt < 30; ++attempt)); do
  if grep -q 'SEARCH FIXTURE READY:' "${LOG_FILE}"; then
    break
  fi
  kill -0 "${RUNNER_PID}" >/dev/null 2>&1 || break
  sleep 1
done
if ! grep -q 'SEARCH FIXTURE READY: Bob scoped query clock; 3 of 17 bounded results.' "${LOG_FILE}"; then
  printf 'The deterministic search fixture was not observed. See %s.\n' "${LOG_FILE}" >&2
  exit 1
fi
if ! mcp_wait_for_surface_capture "${MCP_PORT}" "${SNAPSHOT_FILE}" \
  "${SCREENSHOT_RESPONSE_FILE}" "${SCREENSHOT_FILE}" '248,215,131' 500; then
  printf 'The search fixture capture did not contain its selected result card. See %s.\n' \
    "${LOG_FILE}" >&2
  exit 1
fi

activate_search_command() {
  local label="$1"
  local control_id

  for _ in 1 2 3 4 5; do
    mcp_call "${MCP_PORT}" \
      '{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"scritch.snapshot","arguments":{}}}' \
      >"${SNAPSHOT_FILE}"
    control_id="$(node -e '
      const response = JSON.parse(require("fs").readFileSync(process.argv[1], "utf8"));
      const controls = JSON.parse(response.result.content[0].text).controls;
      const byId = new Map(controls.map(control => [control.id, control]));
      const window = controls.find(control => control.kind === "window" && control.visible);
      const queue = window ? window.children.map(id => byId.get(id))
        .filter(control => control?.kind === "menu-bar") : [];
      for (let i = 0; i < queue.length; i++) {
        const control = queue[i];
        if (control.label === process.argv[2] && control.actions?.includes("activate")) {
          process.stdout.write(control.id);
          break;
        }
        queue.push(...control.children.map(id => byId.get(id)).filter(Boolean));
      }
    ' "${SNAPSHOT_FILE}" "${label}")"
    if [[ -n "${control_id}" ]]; then
      mcp_call "${MCP_PORT}" \
        "{\"jsonrpc\":\"2.0\",\"id\":5,\"method\":\"tools/call\",\"params\":{\"name\":\"scritch.activate\",\"arguments\":{\"id\":\"${control_id}\"}}}" | \
        node -e 'const result = JSON.parse(require("fs").readFileSync(0, "utf8")).result;
          if (!result || result.isError) process.exit(1);'
      return
    fi
    sleep 1
  done
  printf 'Search fixture command unavailable: %s. See %s.\n' "${label}" "${LOG_FILE}" >&2
  return 1
}

activate_search_command Open
activate_search_command 'Go to message'
if ! mcp_wait_for_surface_capture "${MCP_PORT}" "${SNAPSHOT_FILE}" \
  "${SCREENSHOT_RESPONSE_FILE}" "${HISTORY_SCREENSHOT_FILE}" '247,214,123' 500; then
  printf 'The search fixture did not render the selected history message. See %s.\n' \
    "${LOG_FILE}" >&2
  exit 1
fi
if grep -Eq 'INCOMPLETE CODE|Exception in thread|VMException' "${LOG_FILE}"; then
  printf 'The search fixture logged an emulator failure. See %s.\n' "${LOG_FILE}" >&2
  exit 1
fi

printf 'Offline bounded in-chat search UI smoke passed.\n'
printf 'screenshot=%s\nhistory_screenshot=%s\nlog=%s\n' \
  "${SCREENSHOT_FILE}" "${HISTORY_SCREENSHOT_FILE}" "${LOG_FILE}"
