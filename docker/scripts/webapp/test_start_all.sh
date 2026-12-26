#!/usr/bin/env bash

set -euo pipefail

# Directory where background module PIDs are recorded, so the stop
## script (a separate process) can find and terminate them later.
WEBAPP_HOME="${WEBAPP_HOME:-/app}"
PID_DIR="${PID_DIR:-$(echo $HOME)/.pids}"
mkdir -p "$PID_DIR"

function compile_library(){
  echo "Compiling library: $1"
  mvn clean install -f "$WEBAPP_HOME/src/$1/pom.xml" \
    "-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository" \
    -Daether.installer.hardLink=false
}

function compile_module() {
  echo "Testing and Compiling module: $1"
  mvn clean install -f "$WEBAPP_HOME/src/$1/pom.xml" \
  "-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository" \
  -Dencrypt.key="$(cat /run/secrets/encrypt-key)" \
  -Dencrypt.salt="$(cat /run/secrets/encrypt-salt)" \
  "-Dspring.config.additional-location=$WEBAPP_HOME/API/,$WEBAPP_HOME/etc/" \
  -Daether.installer.hardLink=false
}

#VARIABLES
# $1: Name of module. For example: userKc, schema, messenger, company
# $2: Port of module. For example: 8081, 8082
function run(){
  echo "Running module: $1"
  java -ea "-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository" \
  -Dencrypt.key="$(cat /run/secrets/encrypt-key)" \
  -Dencrypt.salt="$(cat /run/secrets/encrypt-salt)" \
  "-Dspring.config.additional-location=$WEBAPP_HOME/API/,$WEBAPP_HOME/etc/" \
  -jar "$WEBAPP_HOME/.m2/repository/com/laetienda/$1/1.0-SNAPSHOT/$1-1.0-SNAPSHOT.jar" & \
  PID_THIS=$!

  # Record the PID so test_stop_all.sh can kill it later.
  echo "$PID_THIS" > "$PID_DIR/$1.pid"

  echo "Waiting module to become ready..."
  until curl --fail --silent "http://localhost:$2/actuator/health" > /dev/null; do
    if ! kill -0 "$PID_THIS" 2>/dev/null; then
      echo "module $1 exited before becoming ready" >&2
      rm -f "$PID_DIR/$1.pid"
      exit 1
    fi
    sleep 5
  done
  echo "Module is up and ready!"
}

compile_library "library"
compile_library "model"
compile_library "utils"

#Start user module
compile_module "userKc"
run "userKc" "$PORT_USUARIO"

#start schema module
compile_module "schema"
run "schema" "$PORT_SCHEMA"

#start messenger module
compile_module "messenger"
run "messenger" "$PORT_MESSENGER"

#start company module
compile_module "company"
run "company" "$PORT_COMPANY"

echo "All modules started successfully!!!"
exit 0