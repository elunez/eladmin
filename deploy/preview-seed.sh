#!/usr/bin/env bash
# 首次建立预览库：从 18088 正式库导快照灌进独立库（P5）。
# 只在 VPS 上手动跑一次，或每次想重置预览数据时跑。
set -euo pipefail

PREVIEW_DIR="${PREVIEW_DIR:-/data/eladmin-pre}"
ENV_FILE="$PREVIEW_DIR/preview.env"
[ -f "$ENV_FILE" ] || { echo "缺少 $ENV_FILE"; exit 1; }
# shellcheck disable=SC1090
set -a; . "$ENV_FILE"; set +a

: "$MYSQL_CONTAINER"
: "$SOURCE_DB_NAME"
: "$PREVIEW_DB_NAME"
: "$MYSQL_ROOT_PASSWORD"

[ "$SOURCE_DB_NAME" != "$PREVIEW_DB_NAME" ] || { echo "源库和预览库同名，拒绝执行"; exit 1; }

STAMP="$(date +%Y%m%d-%H%M%S)"
DUMP="$PREVIEW_DIR/seed-$STAMP.sql.gz"

docker exec "$MYSQL_CONTAINER" mysqldump \
  -uroot -p"$MYSQL_ROOT_PASSWORD" \
  --single-transaction --routines --triggers --set-gtid-purged=OFF \
  "$SOURCE_DB_NAME" | gzip > "$DUMP"

test -s "$DUMP" || { echo "dump 为空，中止"; exit 1; }
echo "快照: $DUMP ($(du -h "$DUMP" | cut -f1))"

docker exec -i "$MYSQL_CONTAINER" mysql -uroot -p"$MYSQL_ROOT_PASSWORD" \
  -e "DROP DATABASE IF EXISTS \`$PREVIEW_DB_NAME\`;
      CREATE DATABASE \`$PREVIEW_DB_NAME\` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"

gunzip -c "$DUMP" | docker exec -i "$MYSQL_CONTAINER" mysql \
  -uroot -p"$MYSQL_ROOT_PASSWORD" "$PREVIEW_DB_NAME"

# 清掉预览 redis 的缓存，避免沿用正式环境写下的 token（P6 已改为独立 redis 容器）
# 只碰 eladmin-pre-redis，绝不 FLUSH 正式那个
if docker ps --format '{{.Names}}' | grep -qx "${PREVIEW_REDIS_CONTAINER:-eladmin-pre-redis}"; then
  docker exec "${PREVIEW_REDIS_CONTAINER:-eladmin-pre-redis}" \
    redis-cli -a "$PREVIEW_REDIS_PASS" --no-auth-warning FLUSHALL
  echo "预览 redis 已清空"
else
  echo "预览 redis 容器未运行，跳过 flush（首次 seed 时正常）"
fi

echo "预览库 $PREVIEW_DB_NAME 已就绪"
