#!/bin/sh
# Lokaler Linux-Bau im Container (für Tests auf dem PC). Freigegeben wird der Bau aus GitHub Actions (Ubuntu 22.04,
# ältere glibc). Ergebnis: natives/out/linux-x86_64/
set -eu
cd "$(dirname "$0")"
docker build -q -t sdb-natives-bau - <<'DOCKER'
FROM debian:trixie
RUN apt-get update && apt-get install -y --no-install-recommends cmake ninja-build g++ libvulkan-dev glslc spirv-headers ca-certificates && rm -rf /var/lib/apt/lists/*
DOCKER
docker run --rm -u "$(id -u):$(id -g)" -v "$PWD:/src" -w /src sdb-natives-bau sh -c '
  cmake -S . -B build/linux -G Ninja -DCMAKE_BUILD_TYPE=Release >/dev/null &&
  cmake --build build/linux -j"$(nproc)" &&
  rm -rf out/linux-x86_64 && mkdir -p out/linux-x86_64 &&
  find build/linux -name "*.so*" -exec cp -P {} out/linux-x86_64/ \; &&
  ls -la out/linux-x86_64'
