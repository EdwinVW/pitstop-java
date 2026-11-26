#!/usr/bin/env bash
#
# Stops and removes all containers of the Pitstop stack (and its network).
# Container data in .containerdata/ is kept; delete that folder for a clean start.
#
# Usage:   scripts/stop-and-remove-all-containers.sh
#
# Deliberately not `docker stop/rm $(docker ps -a -q)`, which removes EVERY container on the
# machine, also ones that have nothing to do with Pitstop. This script only touches the
# containers of this Compose project (including orphans of services that were removed from the compose file).
set -euo pipefail

cd "$(dirname "$0")/.."

docker compose -f docker-compose.yml -f docker-compose.local.yml down --remove-orphans
