#!/usr/bin/env bash
# Runs the characterization tests against a throw-away MySQL 8 in docker.
# Usage: bin/src/test/run-characterization.sh [extra mvn args, e.g. -Dkara.golden.record=true]
set -euo pipefail
cd "$(dirname "$0")/../../.."
NAME=kara-characterization-db
PORT=${KARA_TEST_DB_PORT:-33061}
docker rm -f "$NAME" >/dev/null 2>&1 || true
docker run -d --name "$NAME" -e MYSQL_ROOT_PASSWORD=kara -p 127.0.0.1:$PORT:3306 mysql:8.0 \
  --default-authentication-plugin=mysql_native_password >/dev/null
trap 'docker rm -f "$NAME" >/dev/null 2>&1 || true' EXIT
echo "waiting for MySQL..."
until docker exec "$NAME" mysqladmin ping -uroot -pkara --silent >/dev/null 2>&1; do sleep 2; done
sleep 3
export KARA_TEST_DB_URL="jdbc:mysql://127.0.0.1:$PORT/kara?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true"
export KARA_TEST_DB_USER=root KARA_TEST_DB_PASSWORD=kara
mvn -B test "$@"
