#!/usr/bin/env bash
#
# Builds the Java base images and (re)builds the images of all services in docker-compose.yml.
#
# Usage:   scripts/rebuild-all-docker-images.sh [--no-cache]
#   --no-cache   build all images without the Docker layer cache
#
# Order matters: the service images build FROM pitstop-java-sdk-base:1.0 (which contains the
# messaging library) and pitstop-java-runtime-base:1.0, so those are built first.
# To (re)build a single service afterwards: `docker compose build <servicename>` in src/.
set -euo pipefail

cd "$(dirname "$0")/.."

# Empty, or "yes" when --no-cache is passed. Expanded as ${no_cache:+--no-cache} below, so an
# empty value adds no argument at all (this also works with the bash 3.2 that macOS ships).
no_cache=""
if [[ "${1:-}" == "--no-cache" ]]; then
    no_cache="yes"
    echo "Building images without cache."
fi

# The JDK + Maven image with the messaging library installed in its local Maven repository.
docker build ${no_cache:+--no-cache} -t pitstop-java-sdk-base:1.0 -f docker/java-sdk-base.Dockerfile .

# The JRE image (+ curl for health checks) that every service runs on.
docker build ${no_cache:+--no-cache} -t pitstop-java-runtime-base:1.0 -f docker/java-runtime-base.Dockerfile .

# Rebuild all services that have changes.
docker compose build ${no_cache:+--no-cache}
