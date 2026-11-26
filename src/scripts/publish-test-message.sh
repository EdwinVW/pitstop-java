#!/usr/bin/env bash
#
# Publishes a sample message to the Pitstop exchange, so you can verify a consuming service
# without running its peers. It takes contracts/samples/<MessageType>.json, gives it a fresh
# `messageId`, sets `messageType`, and publishes it through the RabbitMQ management HTTP API
# with the same topology the services use: fanout exchange `Pitstop`, routing key "",
# AMQP header `MessageType=<MessageType>`, content type application/json.
#
# Usage:   scripts/publish-test-message.sh <MessageType>
#   e.g.   scripts/publish-test-message.sh CustomerRegistered
#
# The date part of the date fields (`date`, `startTime`, `endTime`) is replaced with today's
# date (time of day is kept). NotificationService only reminds about jobs that start today, so
# with fixed sample dates the reminder flow would only work on the day the samples were written.
# Set SAMPLE_DATE=yyyy-MM-dd to use another date.
#
# Prints whether RabbitMQ routed the message (routed=true means at least one queue is bound
# to the exchange). Requires curl and jq, and a running RabbitMQ (scripts/start-infra.sh).
# The exchange only exists after a service has declared it (any service does at startup).
#
# Environment overrides (defaults are the demo values from docker-compose.yml):
#   RABBITMQ_API_URL   (http://localhost:15672/api)
#   RABBITMQ_USER      (rabbitmquser)
#   RABBITMQ_PASSWORD  (the demo password from rabbitmq/rabbitmq.conf)
#   SAMPLES_DIR        (contracts/samples, relative to the repository root)
#   SAMPLE_DATE        (today, yyyy-MM-dd): the date put into date/startTime/endTime
set -euo pipefail

cd "$(dirname "$0")/.."

rabbitmq_api_url="${RABBITMQ_API_URL:-http://localhost:15672/api}"
rabbitmq_user="${RABBITMQ_USER:-rabbitmquser}"
rabbitmq_password="${RABBITMQ_PASSWORD:-DEBmbwkSrzy9D1T9cJfa}"
samples_dir="${SAMPLES_DIR:-contracts/samples}"
sample_date="${SAMPLE_DATE:-$(date +%Y-%m-%d)}"
exchange="Pitstop"

if [[ $# -ne 1 ]]; then
    echo "Usage: $0 <MessageType>   (e.g. CustomerRegistered)" >&2
    exit 1
fi
message_type="$1"
sample_file="$samples_dir/$message_type.json"

for tool in curl jq; do
    if ! command -v "$tool" > /dev/null 2>&1; then
        echo "ERROR: '$tool' is required but not installed (macOS: brew install $tool)." >&2
        exit 1
    fi
done

if [[ ! -f "$sample_file" ]]; then
    echo "ERROR: sample file '$sample_file' not found. Available message types:" >&2
    for file in "$samples_dir"/*.json; do
        [[ -e "$file" ]] && echo "  $(basename "$file" .json)" >&2
    done
    exit 1
fi

# Prints a new random UUID in lowercase (the format Java's UUID.toString() produces).
new_uuid() {
    if command -v uuidgen > /dev/null 2>&1; then
        uuidgen | tr '[:upper:]' '[:lower:]'
    elif [[ -r /proc/sys/kernel/random/uuid ]]; then
        cat /proc/sys/kernel/random/uuid
    else
        python3 -c 'import uuid; print(uuid.uuid4())'
    fi
}
message_id="$(new_uuid)"

# The message itself: the sample with a fresh messageId, the requested messageType, and the
# date part (first 10 characters, yyyy-MM-dd) of any date field replaced with $sample_date.
if ! payload="$(jq -c --arg id "$message_id" --arg type "$message_type" --arg day "$sample_date" '
        .messageId = $id | .messageType = $type
        | reduce ("date", "startTime", "endTime") as $field (.;
            if has($field) then .[$field] = $day + (.[$field] | .[10:]) else . end)' \
        "$sample_file")"; then
    echo "ERROR: '$sample_file' is not valid JSON." >&2
    exit 1
fi

# The management API request. The payload is sent as a string; no delivery_mode is given, so
# the message is non-persistent, like the services publish it (known issue Q8).
request="$(jq -n --arg type "$message_type" --arg payload "$payload" '{
    properties: { headers: { MessageType: $type }, content_type: "application/json" },
    routing_key: "",
    payload: $payload,
    payload_encoding: "string"
}')"

# -w appends the HTTP status code on its own line, so we can split it from the body.
response="$(curl -sS -u "$rabbitmq_user:$rabbitmq_password" \
    -H "Content-Type: application/json" \
    -X POST --data-binary "$request" \
    -w $'\n%{http_code}' \
    "$rabbitmq_api_url/exchanges/%2F/$exchange/publish")"
http_status="${response##*$'\n'}"
response_body="${response%$'\n'*}"

if [[ "$http_status" == "404" ]]; then
    echo "ERROR: exchange '$exchange' does not exist yet. Start a service that declares it," >&2
    echo "       or create it in the RabbitMQ UI (type fanout, durable)." >&2
    exit 1
elif [[ "$http_status" != "200" ]]; then
    echo "ERROR: publish failed with HTTP $http_status: $response_body" >&2
    exit 1
fi

routed="$(echo "$response_body" | jq -r '.routed')"
echo "Published $message_type (messageId $message_id, dates set to $sample_date) to exchange '$exchange': routed=$routed"
if [[ "$routed" != "true" ]]; then
    echo "WARNING: no queue is bound to '$exchange', so the message was dropped." >&2
    echo "         Start the consuming service first (it declares and binds its queue)." >&2
fi
