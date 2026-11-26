#!/usr/bin/env bash
#
# Removes dangling images (untagged layers left behind by rebuilding images).
# Uses `docker image prune`, which, unlike `docker rmi $(docker images -f dangling=true -q)`,
# does not fail when there is nothing to remove.
#
# Usage:   scripts/remove-unused-images.sh
set -euo pipefail

docker image prune --force
