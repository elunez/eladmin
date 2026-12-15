#!/usr/bin/env bash
# P9 销毁：MR 合并/关闭后清掉预览环境。只动 eladmin-pre，绝不碰正式栈。
set -euo pipefail

PREVIEW_DIR="${PREVIEW_DIR:-/data/eladmin-pre}"
ENV_FILE="$PREVIEW_DIR/preview.env"
[ -f "$ENV_FILE" ] || { echo "缺少 $ENV_FILE"; exit 1; }
# shellcheck disable=SC1090
set -a; . "$ENV_FILE"; set +a

: "$MYSQL_CONTAINER"
: "$PREVIEW_DB_NAME"
: "$MYSQL_ROOT_PASSWORD"

# 防呆：脚本里有 rm -rf，路径没锚死就绝不执行
case "$PREVIEW_DIR" in
  /data/eladmin-pre) ;;
  *) echo "PREVIEW_DIR=$PREVIEW_DIR 不是 /data/eladmin-pre，拒绝执行"; exit 1;;
esac

# 防呆：预览库名若和正式库同名，DROP 就是删生产
[ "${PREVIEW_DB_NAME:-}" = "eladmin" ] && { echo "PREVIEW_DB_NAME=eladmin，拒绝执行"; exit 1; }
case "$PREVIEW_DB_NAME" in *_pre|*-pre) ;; *) echo "预览库名 $PREVIEW_DB_NAME 不符合 *_pre 约定，拒绝"; exit 1;; esac

cd "$PREVIEW_DIR"

# 只 down 预览项目的容器；正式栈不在本项目里，不会被牵连
docker compose -f docker-compose.preview.yml down --remove-orphans

docker exec -i "$MYSQL_CONTAINER" mysql -uroot -p"$MYSQL_ROOT_PASSWORD" \
  -e "DROP DATABASE IF EXISTS \`$PREVIEW_DB_NAME\`;"

rm -rf "$PREVIEW_DIR"/redis-data/*
rm -rf "$PREVIEW_DIR"/jar/* "$PREVIEW_DIR"/web/* "$PREVIEW_DIR"/incoming/*
rm -f "$PREVIEW_DIR"/config/application-dev.yml   # 含 DB 口令，不留

echo "预览环境已销毁：$PREVIEW_DB_NAME"
echo "seed 快照仍保留在 $PREVIEW_DIR/seed-*.sql.gz，确认不要了再手动删"
