#!/usr/bin/env bash

set -euo pipefail

WEBAPP_HOME="${WEBAPP_HOME:-/webapp}"
R="$WEBAPP_HOME/.m2/repository"

JAVA_OPTS=()

if [ -f /run/secrets/encrypt-key ]; then
  JAVA_OPTS+=("-Dwebapp.encrypt.key=$(cat /run/secrets/encrypt-key)")
fi

if [ -f /run/secrets/encrypt-salt ]; then
  JAVA_OPTS+=("-Dwebapp.encrypt.salt=$(cat /run/secrets/encrypt-salt)")
fi

exec java "${JAVA_OPTS[@]}" -cp "$R/com/laetienda/library/1.0-SNAPSHOT/library-1.0-SNAPSHOT.jar:\
$R/info/picocli/picocli/4.7.7/picocli-4.7.7.jar:\
$R/org/springframework/cloud/spring-cloud-context/5.1.0/spring-cloud-context-5.1.0.jar:\
$R/org/springframework/security/spring-security-crypto/7.2.0/spring-security-crypto-7.2.0.jar" \
com.laetienda.bin.Cipher "$@"