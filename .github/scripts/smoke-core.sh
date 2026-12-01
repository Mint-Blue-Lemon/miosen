#!/usr/bin/env bash
set -euo pipefail

if [[ ${GITHUB_ACTIONS:-} != true || ${RUNNER_ENVIRONMENT:-} != github-hosted ]]; then
  printf '%s\n' 'This script expects isolated GitHub-hosted CI services.' >&2
  exit 1
fi

if (( $# != 2 )); then
  printf 'Usage: %s BACKEND_ROOT FRONTEND_ROOT\n' "$0" >&2
  exit 2
fi
backend_root=$(cd -- "$1" && pwd -P)
frontend_root=$(cd -- "$2" && pwd -P)

work=$(mktemp -d)
pids=()
proxy=''
cleanup() {
  local status=$?
  if [[ -n $proxy ]]; then docker rm -f "$proxy" >/dev/null || true; fi
  if (( ${#pids[@]} )); then
    kill "${pids[@]}" 2>/dev/null || true
    wait "${pids[@]}" 2>/dev/null || true
  fi
  if (( status != 0 )); then
    for log in "$work"/*.log; do
      if [[ -f $log ]]; then tail -n 80 "$log"; fi
    done
  fi
}
trap cleanup EXIT

export CORE_DB_URL='jdbc:mysql://127.0.0.1:13306/miosen_core_ci?serverTimezone=UTC&characterEncoding=utf8&allowPublicKeyRetrieval=true&sslMode=DISABLED'
export CORE_DB_USER=core_ci CORE_DB_PASSWORD=ci-only-ephemeral-db CORE_REDIS_PORT=16379
CORE_JWT_SECRET=$(openssl rand -base64 32)
CORE_ADMIN_PASSWORD=$(openssl rand -hex 20)
export CORE_JWT_SECRET CORE_ADMIN_PASSWORD
export CORE_REGISTRATION_ENABLED=true CORE_TENANT_SELF_SERVICE_ENABLED=true
export CORE_UPLOAD_DIR="$work/uploads" CORE_UPLOAD_CHUNK_DIR="$work/chunks"
export CORE_E2E_URL=http://127.0.0.1:5186 CORE_E2E_EXPECT_TENANCY="$CORE_TENANCY_ENABLED"

wait_ready() {
  local url=$1 pattern=$2 pid=${3:-}
  for (( n=0; n<90; n++ )); do
    if curl -fsS --max-time 2 "$url" 2>/dev/null | grep -q "$pattern"; then return; fi
    if [[ -n $pid ]] && ! kill -0 "$pid" 2>/dev/null; then break; fi
    sleep 2
  done
  printf 'Not ready: %s\n' "$url" >&2
  return 1
}

start() {
  local module=$1 port=$2 context=$3
  java -jar "$backend_root/$module/target/$module-1.0-SNAPSHOT.jar" >"$work/$module.log" 2>&1 &
  pids+=("$!")
  wait_ready "http://127.0.0.1:$port$context/actuator/health/readiness" '"status":"UP"' "$!"
}

start system 18093 /management
start auth 18092 /common
start Messaging 18094 /messaging
start Gateway 18091 ''

proxy=$(docker run --detach --network host \
  --mount "type=bind,source=$frontend_root/deploy/nginx/core.conf,target=/etc/nginx/conf.d/default.conf,readonly" \
  --mount "type=bind,source=$frontend_root/dist,target=/usr/share/nginx/html,readonly" \
  nginx:1.30.8-alpine)
wait_ready "$CORE_E2E_URL/login" '<div id="app">'
[[ $(curl -sS -o /dev/null -w '%{http_code}' "$CORE_E2E_URL/assets/not-built.js") == 404 ]]
npm --prefix "$frontend_root" run test:e2e
