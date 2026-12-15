#!/usr/bin/env bash
# VPS 侧预览部署。由 GitHub Actions 推送到 /data/eladmin-pre/ 后执行。
# 原则：只动 eladmin-pre 这一套，绝不 restart 18088 正式栈。
set -euo pipefail

PREVIEW_DIR="${PREVIEW_DIR:-/data/eladmin-pre}"
INCOMING="$PREVIEW_DIR/incoming"
ENV_FILE="$PREVIEW_DIR/preview.env"

[ -f "$ENV_FILE" ] || { echo "缺少 $ENV_FILE，先按 README 建立参数文件"; exit 1; }
# shellcheck disable=SC1090
set -a; . "$ENV_FILE"; set +a

# 必填参数缺失就停，不用默认值蒙
for v in PREVIEW_WEB_PORT PREVIEW_DB_NAME PREVIEW_REDIS_DB MYSQL_CONTAINER BACKEND_CONTAINER WEB_CONTAINER; do
  [ -n "${!v:-}" ] || { echo "preview.env 缺少 $v"; exit 1; }
done

cd "$PREVIEW_DIR"

# 1. 接收产物
JAR_NAME="$(cat "$INCOMING/jar.name")"
[ -n "$JAR_NAME" ] || { echo "incoming/jar.name 为空"; exit 1; }
test -f "$INCOMING/$JAR_NAME" || { echo "找不到 $INCOMING/$JAR_NAME"; exit 1; }
test -f "$INCOMING/dist.tgz"   || { echo "找不到 $INCOMING/dist.tgz"; exit 1; }

# 2. 备份上一版，失败可回滚（只留一份，避免堆盘）
if [ -f "$PREVIEW_DIR/jar/$JAR_NAME" ]; then
  cp -f "$PREVIEW_DIR/jar/$JAR_NAME" "$PREVIEW_DIR/jar/$JAR_NAME.prev"
fi
if [ -d "$PREVIEW_DIR/web/dist" ]; then
  rm -rf "$PREVIEW_DIR/web/dist.prev"
  mv "$PREVIEW_DIR/web/dist" "$PREVIEW_DIR/web/dist.prev"
fi

install -m 0644 "$INCOMING/$JAR_NAME" "$PREVIEW_DIR/jar/$JAR_NAME"
mkdir -p "$PREVIEW_DIR/web"
tar -xzf "$INCOMING/dist.tgz" -C "$PREVIEW_DIR/web"
test -f "$PREVIEW_DIR/web/dist/index.html" || { echo "dist 解包后没有 index.html"; exit 1; }

# 3. 预览库不存在则初始化（P5 首次快照由 preview-seed.sh 做，这里只兜底建库）
if ! docker exec "$MYSQL_CONTAINER" mysql -uroot -p"$MYSQL_ROOT_PASSWORD" \
      -e "use \`$PREVIEW_DB_NAME\`;" >/dev/null 2>&1; then
  echo "预览库 $PREVIEW_DB_NAME 不存在，先跑 deploy/preview-seed.sh"
  exit 1
fi

# 4. 只重启预览这两个应用容器，DB/Redis 不动
docker compose -f "$PREVIEW_DIR/docker-compose.preview.yml" up -d --no-deps backend web

# 5. 起不来就红，别把坏环境交给人点（P4）
for i in $(seq 1 30); do
  if curl -fsS -o /dev/null "http://127.0.0.1:${PREVIEW_WEB_PORT}/"; then
    echo "preview up on :${PREVIEW_WEB_PORT}"
    rm -rf "$INCOMING"/*
    exit 0
  fi
  sleep 2
done

echo "预览端口 ${PREVIEW_WEB_PORT} 60s 内没起来，最后 80 行日志："
docker compose -f "$PREVIEW_DIR/docker-compose.preview.yml" logs --tail 80 backend web
exit 1
