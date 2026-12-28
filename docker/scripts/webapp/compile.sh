#!/bin/bash

WEBAPP_HOME="${WEBAPP_HOME:-/webapp}"
REPO_LOCAL="${MAVEN_REPO_LOCAL:-$WEBAPP_HOME/.m2/repository}"

echo "Compiling starting..."

function compile() {
  mvn clean "-Dmaven.repo.local=$REPO_LOCAL" \
  -Pcontainer -Dcontainer.target.dir=$OUTPUT_DIR \
  -f "$POM"

  if mvn install -DskipTests \
  "-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository" \
  -Pcontainer "-Dcontainer.target.dir=$OUTPUT_DIR" \
  -f "$POM"; then
    echo "INFO: Compiling finished successfully!!!"
  else
    echo "ERROR: Compiling failed. Sorry."
    exit 1
  fi
}

function copy_dependencies() {
    if mvn dependency:copy-dependencies \
    "-Dmaven.repo.local=$REPO_LOCAL" \
    "-DoutputDirectory=$WEBAPP_HOME/lib" \
    -f "$POM"; then
      echo "INFO: Dependencies copied successfully!!!"
    else
      echo "ERROR: Dependencies failed to copy. Sorry."
      exit 1
    fi
}

if [ -z "$1" ]; then
  echo "ERROR: Missing package name to compile"
  exit 1
fi

OUTPUT_DIR="$WEBAPP_HOME/target/$1"
POM="$WEBAPP_HOME/src/$1/pom.xml"

compile
copy_dependencies