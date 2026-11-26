#!/usr/bin/env bash
#
# Shows the messages in a RabbitMQ queue WITHOUT consuming them, so you can check what a
# producer published. Uses the RabbitMQ management HTTP API with ackmode=ack_requeue_true:
# the messages are put back in the queue (RabbitMQ marks them as redelivered).
#
# Usage:   scripts/peek-queue.sh <queue> [count]
#   queue   e.g. Auditlog, Notifications, Invoicing, WorkshopManagement
#   count   maximum number of messages to show (default 10)
#   e.g.    scripts/peek-queue.sh Invoicing 5
#
# Prints, per message, the AMQP properties (incl. the MessageType header) and the payload
# (pretty-printed when it is JSON). Requires curl, jq and a running RabbitMQ.
#
# Environment overrides: RABBITMQ_API_URL, RABBITMQ_USER, RABBITMQ_PASSWORD
# (see publish-test-message.sh).
set -euo pipefail

rabbitmq_api_url="${RABBITMQ_API_URL:-http://localhost:15672/api}"
rabbitmq_user="${RABBITMQ_USER:-rabbitmquser}"
rabbitmq_password="${RABBITMQ_PASSWORD:-DEBmbwkSrzy9D1T9cJfa}"

if [[ $# -lt 1 || $# -gt 2 ]]; then
    echo "Usage: $0 <queue> [count]   (e.g. Auditlog 5)" >&2
    exit 1
fi
queue="$1"
count="${2:-10}"
if ! [[ "$count" =~ ^[1-9][0-9]*$ ]]; then
    echo "ERROR: count must be a positive number, got '$count'." >&2
    exit 1
fi

for tool in curl jq; do
    if ! command -v "$tool" > /dev/null 2>&1; then
        echo "ERROR: '$tool' is required but not installed (macOS: brew install $tool)." >&2
        exit 1
    fi
done

encoded_queue="$(jq -rn --arg queue "$queue" '$queue | @uri')"
request="$(jq -n --argjson count "$count" \
    '{ count: $count, ackmode: "ack_requeue_true", encoding: "auto" }')"

# -w appends the HTTP status code on its own line, so we can split it from the body.
response="$(curl -sS -u "$rabbitmq_user:$rabbitmq_password" \
    -H "Content-Type: application/json" \
    -X POST --data-binary "$request" \
    -w $'\n%{http_code}' \
    "$rabbitmq_api_url/queues/%2F/$encoded_queue/get")"
http_status="${response##*$'\n'}"
response_body="${response%$'\n'*}"

if [[ "$http_status" == "404" ]]; then
    echo "ERROR: queue '$queue' does not exist (it is declared by its consuming service)." >&2
    exit 1
elif [[ "$http_status" != "200" ]]; then
    echo "ERROR: reading queue '$queue' failed with HTTP $http_status: $response_body" >&2
    exit 1
fi

message_total="$(echo "$response_body" | jq 'length')"
if [[ "$message_total" == "0" ]]; then
    echo "Queue '$queue' is empty."
    exit 0
fi

echo "Queue '$queue': showing $message_total message(s); they stay in the queue."
# jq -r prints the strings (titles) raw and pretty-prints the JSON values. With encoding
# "auto" the payload is a string when it is valid UTF-8, and base64 otherwise.
echo "$response_body" | jq -r 'to_entries[] |
    "\n=== Message \(.key + 1) (redelivered: \(.value.redelivered))",
    "Properties:",
    .value.properties,
    "Payload:",
    (if .value.payload_encoding == "string"
        then (.value.payload | fromjson? // .)
        else "(base64) \(.value.payload)" end)'
