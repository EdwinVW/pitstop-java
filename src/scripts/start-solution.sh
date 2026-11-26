#!/usr/bin/env bash
#
# Starts all containers (infrastructure + services) in the background and then follows
# their logs, which feels like running in the foreground. Pressing Ctrl+C stops following
# the logs; the containers keep running.
#
# Usage:   scripts/start-solution.sh
#
# Changed something? Run scripts/rebuild-all-docker-images.sh first.
set -euo pipefail

cd "$(dirname "$0")/.."

docker compose up -d
docker compose logs -f
