#!/usr/bin/env bash
# Runs the characterization tests against a throw-away MySQL and Mosquitto broker in docker.
# MySQL version: KARA_TEST_MYSQL (default 9.7, the version production runs).
# Usage: bin/src/test/run-characterization.sh [extra mvn args, e.g. -Dkara.golden.record=true]
set -euo pipefail
cd "$(dirname "$0")/../../.."
NAME=kara-characterization-db
PORT=${KARA_TEST_DB_PORT:-33061}
docker rm -f "$NAME" >/dev/null 2>&1 || true
MQTT_NAME=kara-characterization-mqtt
MQTT_PORT=${KARA_TEST_MQTT_PORT:-18831}
docker rm -f "$MQTT_NAME" >/dev/null 2>&1 || true
docker run -d --name "$NAME" -e MYSQL_ROOT_PASSWORD=kara -p 127.0.0.1:$PORT:3306 "mysql:${KARA_TEST_MYSQL:-9.7}" >/dev/null
docker run -d --name "$MQTT_NAME" -p 127.0.0.1:$MQTT_PORT:1883 eclipse-mosquitto:2 \
  sh -c "printf 'listener 1883\nallow_anonymous true\n' > /tmp/m.conf && mosquitto -c /tmp/m.conf" >/dev/null
trap 'docker rm -f "$NAME" "$MQTT_NAME" >/dev/null 2>&1 || true' EXIT
echo "waiting for MySQL..."
until docker exec "$NAME" mysqladmin ping -uroot -pkara --silent >/dev/null 2>&1; do sleep 2; done
sleep 3
export KARA_TEST_DB_URL="jdbc:mysql://127.0.0.1:$PORT/kara?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true"
export KARA_TEST_DB_USER=root KARA_TEST_DB_PASSWORD=kara
export KARA_TEST_MQTT_URL="tcp://127.0.0.1:$MQTT_PORT"
mvn -B test "$@"
