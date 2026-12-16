#!/usr/bin/env bash
set -euo pipefail

MYSQL_CONTAINER="roastrush-test-mysql"
REDIS_CONTAINER="roastrush-test-redis"
MYSQL_PORT=3307
REDIS_PORT=6380

cleanup() {
  echo "[real-infra] Cleaning up ephemeral containers..."
  docker rm -f "$MYSQL_CONTAINER" "$REDIS_CONTAINER" >/dev/null 2>&1 || true
}
trap cleanup EXIT

echo "[real-infra] Starting MySQL 8.0 and Redis 7.4 containers..."
docker run -d --name "$MYSQL_CONTAINER" \
  -e MYSQL_ROOT_PASSWORD=root \
  -e MYSQL_DATABASE=roastrush_product_db \
  -e MYSQL_USER=roastrush_user \
  -e MYSQL_PASSWORD=roastrush_pass_2026 \
  -p "${MYSQL_PORT}:3306" \
  mysql:8.0 >/dev/null

docker run -d --name "$REDIS_CONTAINER" \
  -p "${REDIS_PORT}:6379" \
  redis:7.4-alpine --requirepass roastrush_redis_2026 >/dev/null

echo "[real-infra] Waiting for MySQL readiness..."
for i in $(seq 1 30); do
  if docker exec "$MYSQL_CONTAINER" mysqladmin ping -h 127.0.0.1 -uroot -proot --silent >/dev/null 2>&1; then
    break
  fi
  sleep 2
done

echo "[real-infra] Running ProductMysqlRedisRealInfraTest..."
cd "$(dirname "$0")/../../service"
SPRING_DATASOURCE_URL="jdbc:mysql://localhost:${MYSQL_PORT}/roastrush_product_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh" \
SPRING_DATASOURCE_USERNAME=roastrush_user \
SPRING_DATASOURCE_PASSWORD=roastrush_pass_2026 \
REDIS_HOST=localhost \
REDIS_PORT="$REDIS_PORT" \
REDIS_PASSWORD=roastrush_redis_2026 \
FLASHSALE_REDIS_ENABLED=true \
./mvnw -pl product-service test -Dgroups=real-infra -Dtest=ProductMysqlRedisRealInfraTest

