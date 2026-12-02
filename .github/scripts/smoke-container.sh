#!/usr/bin/env bash
set -euo pipefail

if [[ ${GITHUB_ACTIONS:-} != true || ${RUNNER_ENVIRONMENT:-} != github-hosted || $# -gt 1 ]]; then
  printf 'Usage on an isolated GitHub-hosted runner: %s [FRONTEND_ROOT]\n' "$0" >&2
  exit 2
fi

root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd -P)
export COMPOSE_DISABLE_ENV_FILE=1
export CORE_WEB_PORT=5186 CORE_TENANCY_ENABLED=${CORE_TENANCY_ENABLED:-false}
export CORE_REGISTRATION_ENABLED=$CORE_TENANCY_ENABLED CORE_TENANT_SELF_SERVICE_ENABLED=$CORE_TENANCY_ENABLED
unset CORE_ADMIN_PASSWORD CORE_DB_PASSWORD CORE_REDIS_PASSWORD CORE_JWT_SECRET CORE_NOTIFY_MASTER_KEY
if [[ ! $CORE_TENANCY_ENABLED =~ ^(true|false)$ ]]; then exit 2; fi

compose=(docker compose -f "$root/deploy/docker/standalone.yml")
base=http://127.0.0.1:18091
services=(backend)
frontend=''
unset CORE_FRONTEND_DIR
if (( $# == 1 )); then
  frontend=$(cd -- "$1" && pwd -P)
  if [[ $frontend != "$(dirname -- "$root")/miosen-vue" ]]; then
    export CORE_FRONTEND_DIR=$frontend
  fi
  base="http://127.0.0.1:$CORE_WEB_PORT"
  services=()
fi

cleanup() {
  local status=$?
  if (( status != 0 )); then
    "${compose[@]}" ps -a || true
    "${compose[@]}" logs --tail=80 || true
  fi
  "${compose[@]}" down --volumes
}
trap cleanup EXIT

api() {
  local args=(--silent --show-error --max-time 30 -A 'Miosen Core Container Smoke' "$@")
  if [[ -n $frontend ]]; then
    curl "${args[@]}"
  else
    "${compose[@]}" exec -T backend curl "${args[@]}"
  fi
}

login() {
  jq -nc --arg password "$1" --argjson tenant "$CORE_TENANCY_ENABLED" \
    '{username:"admin", password:$password, codeType:0} + (if $tenant then {tenantCode:"PLATFORM"} else {} end)' |
    api --fail --header 'Content-Type: application/json' --data-binary @- "$base/management/user/login" |
    jq -er 'select(.code == 200) | .data.token | select(type == "string" and length > 0)'
}

check_config() {
  api --fail "$base/management/user/login" | jq -e --argjson tenancy "$CORE_TENANCY_ENABLED" \
    '.code == 200 and .data.tenantEnabled == $tenancy and .data.passwordRegistrationEnabled == $tenancy' >/dev/null
  [[ $(api --output /dev/null --write-out '%{http_code}' "$base/management/user/page") == 401 ]]
}

"${compose[@]}" up -d --build --wait --wait-timeout 300 "${services[@]}"
check_config
seed=$("${compose[@]}" exec -T backend cat /run/miosen/credentials/CORE_ADMIN_PASSWORD)
[[ $seed =~ ^[A-Za-z0-9+/]{43}=$ ]]
printf '::add-mask::%s\n' "$seed"
token=$(login "$seed")
printf '::add-mask::%s\n' "$token"
probe=container-persistence-probe
download=$(printf '%s' "$probe" | api --fail --header "Authorization: Bearer $token" \
  --form 'file=@-;filename=persistence.txt;type=text/plain' "$base/common/file/upload")
[[ $download =~ ^/common/file/download/[a-f0-9]+\.txt$ ]]
[[ $(api --fail "$base$download") == "$probe" ]]

if [[ -n $frontend ]]; then
  [[ $(api --output /dev/null --write-out '%{http_code}' "$base/assets/not-built.js") == 404 ]]
  CORE_ADMIN_PASSWORD="$seed" CORE_E2E_URL="$base" CORE_E2E_EXPECT_TENANCY="$CORE_TENANCY_ENABLED" \
    CORE_E2E_EXPECT_REGISTRATION="$CORE_REGISTRATION_ENABLED" npm --prefix "$frontend" run test:e2e
fi

new_password=$(openssl rand -hex 20)
printf '::add-mask::%s\n' "$new_password"
jq -nc --arg oldPassword "$seed" --arg newPassword "$new_password" '{oldPassword:$oldPassword,newPassword:$newPassword}' |
  api --fail --header "Authorization: Bearer $token" --header 'Content-Type: application/json' \
    --data-binary @- "$base/management/user/password" | jq -e '.code == 200' >/dev/null
"${compose[@]}" run --rm --no-deps -T bootstrap retire-admin

"${compose[@]}" down
"${compose[@]}" up -d --no-build --wait --wait-timeout 300 "${services[@]}"
"${compose[@]}" exec -T backend test ! -e /run/miosen/credentials/CORE_ADMIN_PASSWORD
check_config
token=$(login "$new_password")
printf '::add-mask::%s\n' "$token"
api --fail --header "Authorization: Bearer $token" "$base/management/user/page" |
  jq -e '.code == 200 and any(.data.records[]; .username == "admin")' >/dev/null
[[ $(api --fail "$base$download") == "$probe" ]]
printf '%s\n' 'Container install, initial administrator, access policy and persistence checks passed.'
