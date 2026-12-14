#!/bin/bash

WEBAPP_HOME="${WEBAPP_HOME:-/webapp}"
ENCRYPT_KEY=$(cat /run/secrets/encrypt-key)
ENCRYPT_SALT=$(cat /run/secrets/encrypt-salt)

function test_with_junitStandalone() {
  echo "INFO: Application folder to test: $DIR"
  java -cp $WEBAPP_HOME/lib/junit-platform-console-standalone-6.0.3.jar:$DIR/classes:$DIR/test-classes:$WEBAPP_HOME/lib/* \
  "-Dencrypt.key=$ENCRYPT_KEY" \
  "-Dencrypt.salt=$ENCRYPT_SALT" \
  "-Dspring.config.additional-location=$WEBAPP_HOME/API/,$WEBAPP_HOME/etc/" \
  org.junit.platform.console.ConsoleLauncher execute \
  --scan-classpath
}

function test_with_maven() {
  mvn -o surefire:test -f "$WEBAPP_HOME/src/$1/pom.xml" \
      -Pcontainer "-Dcontainer.target.dir=$WEBAPP_HOME/target/$1" \
      "-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository" \
      "-Dencrypt.key=$ENCRYPT_KEY" "-Dencrypt.salt=$ENCRYPT_SALT" \
      "-Dspring.config.additional-location=$WEBAPP_HOME/API/,$WEBAPP_HOME/etc/"
}

if [ -z "$1" ]; then
  echo "ERROR: Missing package name to test"
  exit 1
fi

DIR="$WEBAPP_HOME/target/$1"

test_with_junitStandalone
#test_with_maven "$1"