#!/bin/sh
# Gradle im Container (auf dem PC ist kein Java installiert). Beispiel: ./gradlew-docker.sh build
exec docker run --rm -u "$(id -u):$(id -g)" -e HOME=/tmp/h -e GRADLE_USER_HOME=/cache \
  -v "$HOME/.cache/sag-den-block/gradle:/cache" -v "$PWD:/p" -w /p eclipse-temurin:21-jdk ./gradlew --console=plain "$@"
