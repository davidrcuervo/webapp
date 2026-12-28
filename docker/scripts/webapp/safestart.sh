#!/bin/bash

WEBAPP_HOME="${WEBAPP_HOME:-/webapp}"
DIR="$WEBAPP_HOME/src"

function safestart() {
  if "$WEBAPP_HOME/bin/test.sh" "$1"; then
    echo "INFO: Test completed successfully."
    $WEBAPP_HOME/bin/start.sh "$1" "$2"
  else
    echo "ERROR: Test failed."
    exit 1
  fi
}

if [ -z "$1" ]; then
  echo "ERROR: Missing package name to compile"
  exit 1
fi

DIR="$DIR/$1"

echo "INFO: Application folder to compile: $DIR"

safestart "$1" "$2"