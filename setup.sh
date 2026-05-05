#!/usr/bin/env bash
# Dango Hosting - 初回構築スクリプト
#
# 前提:
#   - docker compose v2 が利用可能
#   - .env を作成済み (.env.sample をコピーして編集)
#   - world/lobby/ に lobby ワールドを配置済み
#
# 使い方: ./setup.sh

set -euo pipefail

cd "$(dirname "$0")"

ERR=0

# 1. docker compose v2
if ! docker compose version >/dev/null 2>&1; then
  echo "[エラー] docker compose v2 が必要です" >&2
  ERR=1
fi

# 2. .env
if [ ! -f ".env" ]; then
  echo "[エラー] .env がありません。.env.sample をコピーして編集してください:" >&2
  echo "        cp .env.sample .env && \$EDITOR .env" >&2
  ERR=1
fi

# 3. lobby ワールド
if [ ! -d "world/lobby" ]; then
  echo "[エラー] world/lobby/ が見つかりません。README の『lobby ワールドの追加方法』を参照してください" >&2
  ERR=1
fi

[ "$ERR" -ne 0 ] && exit 1

# ビルド + 起動
cd docker
docker compose up -d --build

cat <<'EOF'

=== セットアップ完了 ===
  Minecraft プロキシ : localhost:25565
  Manager API       : http://localhost:3015
  Web ダッシュボード : http://localhost:3016

ログ確認: cd docker && docker compose logs -f
停止    : cd docker && docker compose down
EOF
