#!/usr/bin/env bash
set -euo pipefail

if [[ ${GITHUB_ACTIONS:-} != true || ${RUNNER_ENVIRONMENT:-} != github-hosted ]]; then
  printf '%s\n' 'This script expects isolated GitHub-hosted CI services.' >&2
  exit 1
fi

if (( $# < 1 || $# > 2 )); then
  printf 'Usage: %s BACKEND_ROOT [FRONTEND_ROOT]\n' "$0" >&2
  exit 2
fi
backend_root=$(cd -- "$1" && pwd -P)
frontend_root=''
if (( $# == 2 )); then frontend_root=$(cd -- "$2" && pwd -P); fi
if [[ ! ${CORE_TENANCY_ENABLED:-} =~ ^(true|false)$ ]]; then
  printf '%s\n' 'Set CORE_TENANCY_ENABLED to true or false.' >&2
  exit 2
fi

umask 077
work=$(mktemp -d)
export COMPOSE_DISABLE_ENV_FILE=1
infra=(docker compose --project-name core-smoke-infra -f "$backend_root/deploy/docker/compose.yml")
nacos=(docker compose --project-name core-smoke-nacos -f "$backend_root/deploy/docker/nacos.yml")
pids=()
proxy=''
nacos_started=false
cleanup() {
  local status=$?
  if [[ -n $proxy ]]; then docker rm -f "$proxy" >/dev/null || true; fi
  if (( ${#pids[@]} )); then
    kill "${pids[@]}" 2>/dev/null || true
    wait "${pids[@]}" 2>/dev/null || true
  fi
  if [[ $nacos_started == true ]]; then "${nacos[@]}" down --volumes >/dev/null || true; fi
  "${infra[@]}" down --volumes >/dev/null || true
  if (( status != 0 )); then
    for log in "$work"/*.log; do
      if [[ -f $log ]]; then tail -n 80 "$log"; fi
    done
  fi
}
trap cleanup EXIT

export CORE_MYSQL_PORT=13306 CORE_REDIS_PORT=16379
export CORE_DB_URL="jdbc:mysql://127.0.0.1:$CORE_MYSQL_PORT/miosen_core?serverTimezone=UTC&characterEncoding=utf8"
export CORE_DB_USER=miosen_core
CORE_DB_PASSWORD=$(openssl rand -hex 20)
CORE_REDIS_PASSWORD=$(openssl rand -hex 20)
CORE_JWT_SECRET=$(openssl rand -base64 32)
CORE_ADMIN_PASSWORD=$(openssl rand -hex 20)
export CORE_DB_PASSWORD CORE_REDIS_PASSWORD CORE_JWT_SECRET CORE_ADMIN_PASSWORD
printf '::add-mask::%s\n' "$CORE_DB_PASSWORD" "$CORE_REDIS_PASSWORD" "$CORE_JWT_SECRET" "$CORE_ADMIN_PASSWORD"
"${infra[@]}" up -d --wait --wait-timeout 150
export CORE_REGISTRATION_ENABLED=true CORE_TENANT_SELF_SERVICE_ENABLED=true
export CORE_UPLOAD_DIR="$work/uploads" CORE_UPLOAD_CHUNK_DIR="$work/chunks"
export CORE_E2E_URL=http://127.0.0.1:5186 CORE_E2E_EXPECT_TENANCY="$CORE_TENANCY_ENABLED"
api=http://127.0.0.1:18091
user_agent='Mozilla/5.0 (X11; Linux x86_64) Chrome/140.0.0.0'

wait_ready() {
  local url=$1 pattern=$2 pid=${3:-}
  for (( n=0; n<90; n++ )); do
    if curl -fsS --max-time 2 "$url" 2>/dev/null | grep "$pattern" >/dev/null; then return; fi
    if [[ -n $pid ]] && ! kill -0 "$pid" 2>/dev/null; then break; fi
    sleep 2
  done
  printf 'Not ready: %s\n' "$url" >&2
  return 1
}

start() {
  local module=$1 port=$2 context=$3 classifier=${4:-}
  local launch=(java -jar "$backend_root/$module/target/$module-1.0-SNAPSHOT$classifier.jar")
  if [[ ${CORE_SERVICE_DISCOVERY:-static} == nacos ]]; then
    # 证明数据库、缓存和签名密钥确实来自远程配置，而非终端残留。
    launch=(env -u CORE_DB_URL -u CORE_DB_USER -u CORE_DB_PASSWORD
      -u CORE_REDIS_HOST -u CORE_REDIS_PORT -u CORE_REDIS_PASSWORD -u CORE_REDIS_DATABASE
      -u CORE_JWT_SECRET -u CORE_TENANCY_ENABLED -u CORE_REGISTRATION_ENABLED
      -u CORE_TENANT_SELF_SERVICE_ENABLED -u CORE_UPLOAD_DIR -u CORE_UPLOAD_CHUNK_DIR "${launch[@]}")
  fi
  "${launch[@]}" >"$work/$module.log" 2>&1 &
  pids+=("$!")
  wait_ready "http://127.0.0.1:$port$context/actuator/health/readiness" '"status":"UP"' "$!"
}

if [[ ${CORE_SERVICE_DISCOVERY:-static} == nacos ]]; then
  CORE_NACOS_AUTH_TOKEN=$(openssl rand -base64 32)
  CORE_NACOS_IDENTITY_VALUE=$(openssl rand -hex 32)
  CORE_NACOS_PASSWORD=$(openssl rand -hex 20)
  export CORE_NACOS_AUTH_TOKEN CORE_NACOS_IDENTITY_VALUE CORE_NACOS_PASSWORD
  printf '::add-mask::%s\n' "$CORE_NACOS_AUTH_TOKEN" "$CORE_NACOS_IDENTITY_VALUE" "$CORE_NACOS_PASSWORD"
  nacos_started=true
  "${nacos[@]}" up -d
  wait_ready http://127.0.0.1:8080/ '<html'
  export CORE_NACOS_USERNAME=nacos
  export CORE_NACOS_SERVER_ADDR=127.0.0.1:8848 CORE_NACOS_CONSOLE_ADDR=http://127.0.0.1:8080
  export CORE_NACOS_NAMESPACE=core-ci CORE_NACOS_GROUP=MIOSEN_CORE
  printf '%s' "$CORE_NACOS_PASSWORD" >"$work/nacos-password"
  curl -fsS --max-time 15 -X POST --data-urlencode "password@$work/nacos-password" \
    http://127.0.0.1:8080/v3/auth/user/admin >"$work/nacos-init.json"
  jq -e '.code == 0' "$work/nacos-init.json" >/dev/null
  for (( n=0; n<20; n++ )); do
    if curl -fsS --max-time 5 -X POST --data-urlencode username=nacos \
      --data-urlencode "password@$work/nacos-password" http://127.0.0.1:8080/v3/auth/user/login \
      >"$work/nacos-login.json" 2>/dev/null && jq -e '.accessToken // .data.accessToken' "$work/nacos-login.json" >/dev/null; then break; fi
    sleep 2
  done
  jq -e '.accessToken // .data.accessToken' "$work/nacos-login.json" >/dev/null
  if [[ ${CORE_BACKEND_MODE:-standalone} == standalone && $CORE_TENANCY_ENABLED == false ]]; then
    status=0
    timeout 60s java -jar "$backend_root/standalone/target/standalone-1.0-SNAPSHOT.jar" \
      --spring.profiles.active=nacos >"$work/nacos-missing.log" 2>&1 || status=$?
    [[ $status == 1 ]]
    grep -Eq 'Nacos 配置缺失|nacos:miosen-core-common.yml.*does not exist' "$work/nacos-missing.log"
    printf '%s\n' 'Missing Nacos configuration prevents startup.'
  fi
  python3 "$backend_root/scripts/nacos_config.py" render --directory "$work/config"
  python3 "$backend_root/scripts/nacos_config.py" apply --directory "$work/config" --create-namespace
  python3 "$backend_root/scripts/nacos_config.py" check --directory "$work/config"
  export SPRING_PROFILES_ACTIVE=nacos
  export CORE_AUTH_URI=http://127.0.0.1:1 CORE_SYSTEM_URI=http://127.0.0.1:1 CORE_MESSAGING_URI=http://127.0.0.1:1
fi

case ${CORE_BACKEND_MODE:-standalone} in
  standalone)
    start standalone 18091 ''
    [[ -z $(ss -H -ltn '( sport = :18092 or sport = :18093 or sport = :18094 )') ]]
    ;;
  gateway)
    start system 18093 /management -exec
    start auth 18092 /common -exec
    start Messaging 18094 /messaging -exec
    start Gateway 18091 ''
    ;;
  *) printf '%s\n' 'Unknown CORE_BACKEND_MODE.' >&2; exit 2 ;;
esac

curl -fsS --max-time 10 "$api/management/user/login" |
  jq -e --argjson tenant "$CORE_TENANCY_ENABLED" '.code == 200 and .data.tenantEnabled == $tenant' >/dev/null
for path in /management/user/page /common/oss/policy /management/oss/policy; do
  status=$(curl -sS --max-time 10 -o /dev/null -w '%{http_code}' "$api$path")
  if [[ $status != 401 ]]; then
    printf 'Anonymous API %s returned HTTP %s (expected 401).\n' "$path" "$status" >&2
    exit 1
  fi
done
jq -nc --arg password "$CORE_ADMIN_PASSWORD" --argjson tenant "$CORE_TENANCY_ENABLED" \
  '{username:"admin", password:$password, codeType:0} + (if $tenant then {tenantCode:"PLATFORM"} else {} end)' |
  curl -fsS --max-time 10 -H 'Content-Type: application/json' -A "$user_agent" \
    --data-binary @- "$api/management/user/login" >"$work/login.json"
token=$(jq -er 'select(.code == 200) | .data.token | strings | select(length > 0)' "$work/login.json")
printf '::add-mask::%s\n' "$token"
for path in /management/user/getUserMenus /management/user/page /messaging/notification/list; do
  if ! curl -fsS --max-time 10 -A "$user_agent" -H "Authorization: Bearer $token" "$api$path" |
      jq -e '.code == 200' >/dev/null; then
    printf 'Authenticated API failed: %s\n' "$path" >&2
    exit 1
  fi
done
for path in /common/oss/policy /management/oss/policy; do
  if ! curl -fsS --max-time 10 -A "$user_agent" -H "Authorization: Bearer $token" "$api$path" |
      jq -e '.code == 400' >/dev/null; then
    printf 'Authenticated OSS policy did not reach the default local storage handler: %s\n' "$path" >&2
    exit 1
  fi
done
printf '%s\n' 'Backend readiness, login and permissions passed.'

if [[ ${CORE_SERVICE_DISCOVERY:-static} == nacos ]]; then
  curl -fsS --max-time 15 -A "$user_agent" -H "Authorization: Bearer $token" "$api/management/monitor/nacos/configs" |
    jq -e '.code == 200 and .data.totalCount == 6
           and any(.data.pageItems[]; .dataId == "miosen-core-common.yml")
           and all(.data.pageItems[]; has("content") == false and has("encryptedDataKey") == false)' >/dev/null
  curl -fsS --max-time 15 -A "$user_agent" -H "Authorization: Bearer $token" "$api/management/monitor/nacos/cluster" |
    jq -e '.code == 200 and .data != null' >/dev/null
  curl -fsS --max-time 15 -A "$user_agent" -H "Authorization: Bearer $token" \
    "$api/management/monitor/nacos/services" >"$work/nacos-services.json"
  if [[ ${CORE_BACKEND_MODE:-standalone} == gateway ]]; then
    jq -e '.code == 200 and ([.data.pageItems[].name] | sort) == ["auth","gateway","messaging","system"]' "$work/nacos-services.json" >/dev/null
  else
    jq -e '.code == 200 and .data.totalCount == 0' "$work/nacos-services.json" >/dev/null
  fi
  printf '%s\n' 'Nacos configuration, service registration and monitoring passed.'
fi

if [[ -z $frontend_root ]]; then exit 0; fi

proxy=$(docker run --detach --network host \
  --mount "type=bind,source=$frontend_root/deploy/nginx/core.conf,target=/etc/nginx/conf.d/default.conf,readonly" \
  --mount "type=bind,source=$frontend_root/dist,target=/usr/share/nginx/html,readonly" \
  nginx:1.30.8-alpine)
wait_ready "$CORE_E2E_URL/login" '<div id="app">'
[[ $(curl -sS -o /dev/null -w '%{http_code}' "$CORE_E2E_URL/assets/not-built.js") == 404 ]]
npm --prefix "$frontend_root" run test:e2e
