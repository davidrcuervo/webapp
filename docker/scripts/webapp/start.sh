#!/bin/bash
ENCRYPT_KEY=$(cat /run/secrets/encrypt-key)
ENCRYPT_SALT=$(cat /run/secrets/encrypt-salt)
WEBAPP_HOME="${WEBAPP_HOME:-/webapp}"

function arret(){
  echo "Stopping container process..."
  echo "$1"
  curl -X POST http://127.0.0.1:$1/actuator/shutdown
  echo "God bye!!!"
  exit 0
}

function start() {
  java -ea "-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository" \
  "-Dencrypt.key=$ENCRYPT_KEY" \
  "-Dencrypt.salt=$ENCRYPT_SALT" \
  "-Dspring.config.additional-location=$WEBAPP_HOME/API/,$WEBAPP_HOME/etc/" \
  -jar "$JAR_FILE"
}

if [ -z "$1" ]; then
  echo "ERROR. Missing package name to execute." >&2
  exit 1
fi

if [ -z "$2" ]; then
  echo "ERROR. close command missing." >&2
  exit 1
fi

if [ -z "$ENCRYPT_KEY" ]; then
  echo "ERROR. Encrypt password is unset." >&2
  exit 1
fi

if [ -z "$ENCRYPT_SALT" ]; then
  echo "ERROR. Encrypt salt is unset." >&2
  exit 1
fi


JAR_FILE="$WEBAPP_HOME/.m2/repository/com/laetienda/$1/1.0-SNAPSHOT/$1-1.0-SNAPSHOT.jar"
echo "INFO: Jar file is: $JAR_FILE"
echo "INFO: Service will run on port: $2"
trap 'arret "$2"' SIGTERM SIGINT SIGQUIT SIGHUP
start $1 &
CHILD_PID=$!
wait "$CHILD_PID"
