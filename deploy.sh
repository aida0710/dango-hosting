#!/usr/bin/env bash
# Dango Hosting - 運用更新スクリプト
# 前提: 事前に `git pull` 等で最新コードを取得済み

set -euo pipefail
cd "$(dirname "$0")"

# 1. 動的サーバ (mc-*) を停止
mc_containers=$(docker ps -q --filter "name=^mc-" || true)
if [ -n "$mc_containers" ]; then
  echo "動的サーバを停止します..."
  echo "$mc_containers" | xargs docker stop
fi

# 2. compose down → up --build
cd docker
echo "コンテナを停止..."
docker compose down

echo "再ビルドして起動..."
docker compose up -d --build

echo "更新完了"
