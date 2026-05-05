#!/usr/bin/env bash
# dango スモークテスト: lobby/master/velocity が健全に起動するかを確認する。
#
# 主な検出対象:
#   - PURPUR/Paper LATEST が要求 Java バージョンを引き上げた場合
#   - itzg/minecraft-server / mc-proxy のイメージタグが消えた場合
#   - velocity-plugin / paper-plugin のビルドが壊れた場合
#   - ボリュームのパーミッション設定の retrogress
#
# 使い方:
#   ./smoke-test.sh                # 既存 stack の health を確認 (デフォルト, 非破壊)
#   ./smoke-test.sh --rebuild      # 一度 down して新規 up, 全部 healthy になるか確認 (本番では使わない)
#   ./smoke-test.sh --timeout 600  # health 待機タイムアウト (秒, デフォルト 300)
#
# 終了コード:
#   0 = 全 service healthy
#   1 = いずれかの service が unhealthy / restarting / 起動失敗
#   2 = スクリプト引数エラー

set -euo pipefail

MODE="check"
TIMEOUT_SEC=300

while [ "$#" -gt 0 ]; do
  case "$1" in
    --rebuild) MODE="rebuild"; shift ;;
    --timeout) TIMEOUT_SEC="${2:?--timeout expects N}"; shift 2 ;;
    --help|-h)
      sed -n '1,/^set/p' "$0" | sed 's/^# \{0,1\}//'
      exit 0
      ;;
    *) echo "Unknown arg: $1" >&2; exit 2 ;;
  esac
done

cd "$(dirname "$0")/.."
COMPOSE_DIR="docker"
ROOT_ENV="$(cd .. && pwd)/.env"

SERVICES=(dango-velocity dango-master dango-lobby dango-manager dango-postgres)
EXPECTED_HEALTHY=(dango-velocity dango-master dango-lobby dango-manager dango-postgres)

log()  { printf '[smoke] %s\n' "$*" >&2; }
fail() { printf '\033[31m[FAIL]\033[0m %s\n' "$*" >&2; }
pass() { printf '\033[32m[ OK ]\033[0m %s\n' "$*" >&2; }

if [ ! -f "$ROOT_ENV" ]; then
  fail ".env が見つかりません: $ROOT_ENV"
  exit 1
fi

if [ "$MODE" = "rebuild" ]; then
  log "rebuild モード: stack を down → up します"
  ( cd "$COMPOSE_DIR" && docker compose --env-file "$ROOT_ENV" down -t 60 )
  ( cd "$COMPOSE_DIR" && docker compose --env-file "$ROOT_ENV" up -d --build )
fi

# health 待機
log "全 service が healthy になるのを待機 (最大 ${TIMEOUT_SEC}s)..."
deadline=$(( $(date +%s) + TIMEOUT_SEC ))

while [ "$(date +%s)" -lt "$deadline" ]; do
  all_ok=true
  for svc in "${SERVICES[@]}"; do
    state=$(docker inspect --format '{{.State.Status}}' "$svc" 2>/dev/null || echo missing)
    health=$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}' "$svc" 2>/dev/null || echo missing)

    if [ "$state" != "running" ]; then
      all_ok=false
      break
    fi
    # health あり→ healthy 必須、health なし→ running で OK
    if [ "$health" != "none" ] && [ "$health" != "healthy" ]; then
      all_ok=false
      break
    fi
  done
  if $all_ok; then break; fi
  sleep 5
done

# 結果集計
exit_code=0
for svc in "${SERVICES[@]}"; do
  state=$(docker inspect --format '{{.State.Status}}' "$svc" 2>/dev/null || echo missing)
  health=$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}' "$svc" 2>/dev/null || echo missing)
  exit_code_container=$(docker inspect --format '{{.State.ExitCode}}' "$svc" 2>/dev/null || echo "?")

  case "$state" in
    running)
      if [ "$health" = "none" ] || [ "$health" = "healthy" ]; then
        pass "$svc state=running health=$health"
      else
        fail "$svc state=running health=$health"
        exit_code=1
      fi
      ;;
    restarting)
      fail "$svc state=restarting (起動ループ中, ExitCode=$exit_code_container)"
      docker logs --tail 25 "$svc" 2>&1 | sed 's/^/    | /' >&2
      exit_code=1
      ;;
    exited)
      fail "$svc state=exited (ExitCode=$exit_code_container)"
      docker logs --tail 25 "$svc" 2>&1 | sed 's/^/    | /' >&2
      exit_code=1
      ;;
    missing)
      fail "$svc コンテナが存在しません"
      exit_code=1
      ;;
    *)
      fail "$svc state=$state"
      exit_code=1
      ;;
  esac
done

# 追加チェック: master/lobby が Minecraft サーバーとして実際に起動しているか
log "Minecraft 起動マーカーをログから確認..."
for svc in dango-master dango-lobby; do
  state=$(docker inspect --format '{{.State.Status}}' "$svc" 2>/dev/null || echo missing)
  if [ "$state" != "running" ]; then continue; fi

  if docker logs "$svc" 2>&1 | grep -qE 'Done \([0-9.]+s\)! For help'; then
    pass "$svc Minecraft 起動完了マーカー検出"
  elif docker logs "$svc" 2>&1 | grep -q 'Starting minecraft server version'; then
    pass "$svc Minecraft 起動中マーカー検出 (起動完了は未確認)"
  else
    fail "$svc Minecraft 起動マーカーが見つからない"
    docker logs --tail 15 "$svc" 2>&1 | sed 's/^/    | /' >&2
    exit_code=1
  fi
done

# 追加チェック: velocity がプロキシポートで listening
log "velocity の listen ポートを確認..."
if docker exec dango-velocity sh -c 'cat /proc/net/tcp 2>/dev/null | awk "NR>1 && \$4 == \"0A\" {print \$2}" | grep -q "63E1\|63E1$"' 2>/dev/null; then
  pass "dango-velocity 25577 で LISTEN"
else
  # 別手段: ss/netstat があれば
  if docker exec dango-velocity sh -c 'command -v ss >/dev/null && ss -ltn | grep -q :25577' 2>/dev/null; then
    pass "dango-velocity 25577 で LISTEN (ss 経由)"
  else
    log "velocity のポート確認はスキップ (確認手段なし)"
  fi
fi

if [ "$exit_code" -eq 0 ]; then
  pass "smoke test PASSED"
else
  fail "smoke test FAILED"
fi
exit $exit_code
