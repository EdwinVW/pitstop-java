#!/usr/bin/env bash
#
# Starts only the infrastructure containers (RabbitMQ, PostgreSQL, MailDev, Seq) in the
# background and waits until they are up (and healthy, where a healthcheck is defined).
# Use this when you run one or more services from your IDE / `mvn spring-boot:run`.
#
# Usage:   scripts/start-infra.sh
#
# Afterwards: RabbitMQ UI http://localhost:15672, Seq http://localhost:5341,
#             MailDev http://localhost:4000, PostgreSQL localhost:5433.
set -euo pipefail

cd "$(dirname "$0")/.."

docker compose up -d --wait rabbitmq postgres mailserver logserver
docker compose ps
