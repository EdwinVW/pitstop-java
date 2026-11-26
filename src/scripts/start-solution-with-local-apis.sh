#!/usr/bin/env bash
#
# Starts all containers in the foreground and also exposes the API services on the host
# (VehicleManagementAPI :5000, CustomerManagementAPI :5100, WorkshopManagementAPI :5200),
# via the docker-compose.local.yml override. Ctrl+C stops the containers.
#
# Usage:   scripts/start-solution-with-local-apis.sh
#
# Changed something? Run scripts/rebuild-all-docker-images.sh first.
set -euo pipefail

cd "$(dirname "$0")/.."

docker compose -f docker-compose.yml -f docker-compose.local.yml up
