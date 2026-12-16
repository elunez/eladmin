#!/usr/bin/env bash
# VPS 侧预览部署。由 GitHub Actions 推送到 /data/eladmin-pre/ 后执行。
# 原则：只动 eladmin-pre 这一套，绝不 restart 正式栈。
set -euo pipefail

PREVIEW_DIR="${PREVIEW_DIR:-/data/eladmin-pre}"
INCOMING="$PREVIEW_DIR/incoming"
ENV_FILE="$PREVIEW_DIR/preview.env"
COMPOSE="$PREVIEW_DIR/docker-compose.preview.yml"

# 正式栈启动命令里 jar 名是写死的，产物必须改成这个名字才能被加载
TARGET_JAR=eladmin-server.jar

[ -f "$ENV_FILE" ] || { echo "缺少 $ENV_FILE，先按 README 建立参数文件"; exit 1; }
# shellcheck disable=SC1090
set -a; . "$ENV_FILE"; set +a

for v in PREVIEW_WEB_PORT PREVIEW_DB_NAME MYSQL_CONTAINER MYSQL_ROOT_PASSWORD \
         PREVIEW_REDIS_PASS EXISTING_NETWORK_NAME; do
  [ -n "${!v:-}" ] || { echo "preview.env 缺少 $v"; exit 1; }
done

test -f "$COMPOSE" || { echo "缺少 $COMPOSE"; exit 1; }
docker network inspect "$EXISTING_NETWORK_NAME" >/dev/null 2>&1 || {
  echo "网络 $EXISTING_NETWORK_NAME 不存在，compose 起不来"; exit 1; }

cd "$PREVIEW_DIR"

# 1. 接收并校验产物
JAR_NAME="$(cat "$INCOMING/jar.name")"
[ -n "$JAR_NAME" ] || { echo "incoming/jar.name 为空"; exit 1; }
test -f "$INCOMING/$JAR_NAME" || { echo "找不到 $INCOMING/$JAR_NAME"; exit 1; }
test -f "$INCOMING/dist.tgz"  || { echo "找不到 $INCOMING/dist.tgz"; exit 1; }

# 2. 备份上一版，只留一份
#    web/ 被 pre-web 容器 bind mount：不能 mv / rm 目录本身，否则容器还挂在被删的旧 inode 上，
#    nginx 看到空目录报 403。必须原地清空内容再解包（目录 inode 保持不变）。
[ -f "jar/$TARGET_JAR" ] && cp -f "jar/$TARGET_JAR" "jar/$TARGET_JAR.prev"
mkdir -p web
if [ -n "$(ls -A web 2>/dev/null)" ]; then
  rm -rf web.prev
  cp -a web web.prev
  find web -mindepth 1 -maxdepth 1 -exec rm -rf {} +
fi

# 3. 落位：jar 改名，dist 铺平到 web/（实测正式栈是 ./web 直接作为 nginx root，无 dist 子目录）
mkdir -p jar
install -m 0644 "$INCOMING/$JAR_NAME" "jar/$TARGET_JAR"
tar -xzf "$INCOMING/dist.tgz" -C web --strip-components=1
test -f web/index.html || { echo "解包后 web/index.html 不存在，检查 dist 结构"; exit 1; }
echo "artifact: $JAR_NAME -> jar/$TARGET_JAR ($(du -h "jar/$TARGET_JAR" | cut -f1))"

# 3.5 从正式栈生成预览自己的 config（CONFIG-MODE=config）
#     只改三处：库名、连接池下限、nginx upstream。其余全部照抄，保证和正式环境同构（P10）。
PROD_CONFIG_DIR="${PROD_CONFIG_DIR:-/data/eladmin/config}"
test -f "$PROD_CONFIG_DIR/application-dev.yml" || {
  echo "找不到 $PROD_CONFIG_DIR/application-dev.yml"; exit 1; }
test -f "$PROD_CONFIG_DIR/nginx.conf" || {
  echo "找不到 $PROD_CONFIG_DIR/nginx.conf"; exit 1; }

mkdir -p config
# yml 含口令，权限收紧
umask 077
sed -E \
  -e "s#(jdbc:p6spy:mysql://[a-z0-9_-]+:3306/)[A-Za-z0-9_]+#\1${PREVIEW_DB_NAME}#" \
  -e "s#(jdbc:mysql://[a-z0-9_-]+:3306/)[A-Za-z0-9_]+#\1${PREVIEW_DB_NAME}#" \
  -e 's/^( *)initial-size: *[0-9]+/\1initial-size: 2/' \
  -e 's/^( *)min-idle: *[0-9]+/\1min-idle: 2/' \
  -e 's/^( *)max-active: *[0-9]+/\1max-active: 10/' \
  "$PROD_CONFIG_DIR/application-dev.yml" > config/application-dev.yml

# 生成后必须验：库名没换成功就等于连正式库，静默且致命
grep -q "3306/${PREVIEW_DB_NAME}" config/application-dev.yml || {
  echo "预览 yml 里没出现 3306/${PREVIEW_DB_NAME}，url 写法可能已变，中止部署"
  grep -nE 'url: *jdbc' config/application-dev.yml
  exit 1
}
grep -qE 'url: *jdbc:(p6spy:)?mysql://[^/]+/eladmin\?' config/application-dev.yml && {
  echo "仍有指向 eladmin 正式库的 url，中止"; grep -nE 'url: *jdbc' config/application-dev.yml; exit 1; }

# nginx upstream 必须指向 pre-backend，否则 18089 的 /api 会打到正式后端
sed -E 's#(proxy_pass[[:space:]]+http://)backend:8000#\1pre-backend:8000#' \
  "$PROD_CONFIG_DIR/nginx.conf" > config/nginx.conf
grep -q 'proxy_pass http://pre-backend:8000' config/nginx.conf || {
  echo "预览 nginx.conf 的 upstream 没改成 pre-backend，中止"
  grep -n 'proxy_pass' config/nginx.conf
  exit 1
}
chmod 600 config/application-dev.yml config/nginx.conf
echo "config 生成完成：db=${PREVIEW_DB_NAME}, upstream=pre-backend"

# 4. 预览库必须已存在（由 preview-seed.sh 建立），不存在就停，不静默建空库
if ! docker exec "$MYSQL_CONTAINER" mysql -uroot -p"$MYSQL_ROOT_PASSWORD" \
      -e "use \`$PREVIEW_DB_NAME\`;" >/dev/null 2>&1; then
  echo "预览库 $PREVIEW_DB_NAME 不存在，先跑 deploy/preview-seed.sh"
  exit 1
fi

# 5. 起预览三容器。compose 里没有 mysql/正式 redis，不会碰正式栈
#    pre-web 强制重建：确保它的 bind mount 指向当前 web/ 目录（自愈历史部署可能挂到旧 inode 的情况）
docker compose -f "$COMPOSE" up -d --force-recreate pre-web

# 6. 起来了才算成功（P4）
# 6a. nginx 静态页
for i in $(seq 1 30); do
  curl -fsS -o /dev/null --max-time 3 "http://127.0.0.1:${PREVIEW_WEB_PORT}/" && break
  sleep 2
done
curl -fsS -o /dev/null --max-time 3 "http://127.0.0.1:${PREVIEW_WEB_PORT}/" || {
  echo "预览页面 60s 内没起来"; docker compose -f "$COMPOSE" logs --tail 80 pre-web; exit 1; }

# 6b. 后端 Spring Boot 冷启动慢，单独等；探活走 nginx，同时验证 upstream 打到 pre-backend
#     只认 JSON 响应，防止 SPA 回退返回 index.html 被当成 200 假绿
api_ok=""
for i in $(seq 1 90); do
  for p in /auth/code /api/auth/code; do
    ct=$(curl -sS -o /dev/null -w '%{content_type}' --max-time 4 "http://127.0.0.1:${PREVIEW_WEB_PORT}${p}" 2>/dev/null || true)
    case "$ct" in *json*) api_ok="$p"; break 2;; esac
  done
  sleep 2
done

if [ -z "$api_ok" ]; then
  echo "页面正常，但 180s 内 /auth/code 未返回 JSON —— 检查 pre-backend 日志与 nginx upstream"
  docker compose -f "$COMPOSE" logs --tail 60 pre-backend pre-web
  exit 1
fi
echo "preview up on :${PREVIEW_WEB_PORT} (api probe ${api_ok})"
rm -rf "$INCOMING"/*
exit 0
