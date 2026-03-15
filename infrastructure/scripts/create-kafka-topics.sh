#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# LinkedIn Clone — Crear topics de Kafka
# Retención: 7 días (604800000 ms)
# ─────────────────────────────────────────────────────────────────────────────

set -euo pipefail

KAFKA_BROKER="${KAFKA_BROKER:-localhost:9092}"
RETENTION_MS=604800000   # 7 días
PARTITIONS=3
REPLICATION=1

echo "Conectando a Kafka en: $KAFKA_BROKER"
echo "Esperando a que Kafka esté disponible..."

# Esperar a que Kafka esté listo
until kafka-topics.sh --bootstrap-server "$KAFKA_BROKER" --list &>/dev/null; do
  echo "  Kafka no disponible aún, reintentando en 5s..."
  sleep 5
done

echo "Kafka disponible. Creando topics..."

create_topic() {
  local topic="$1"
  local partitions="${2:-$PARTITIONS}"

  if kafka-topics.sh --bootstrap-server "$KAFKA_BROKER" --describe --topic "$topic" &>/dev/null; then
    echo "  [SKIP] Topic ya existe: $topic"
  else
    kafka-topics.sh \
      --bootstrap-server "$KAFKA_BROKER" \
      --create \
      --topic "$topic" \
      --partitions "$partitions" \
      --replication-factor "$REPLICATION" \
      --config retention.ms="$RETENTION_MS" \
      --config cleanup.policy=delete
    echo "  [OK]   Topic creado: $topic"
  fi
}

# ─────────────────────────────────────────────
# User events
# ─────────────────────────────────────────────
create_topic "user.registered"
create_topic "user.connection.requested"
create_topic "user.connection.accepted"
create_topic "user.connection.removed"
create_topic "user.profile.updated"
create_topic "user.account.deleted"
create_topic "user.data.purged"

# ─────────────────────────────────────────────
# Post events
# ─────────────────────────────────────────────
create_topic "post.created"
create_topic "post.reaction.added"
create_topic "post.comment.added"

# ─────────────────────────────────────────────
# Messaging events
# ─────────────────────────────────────────────
create_topic "message.sent"

# ─────────────────────────────────────────────
# Job events
# ─────────────────────────────────────────────
create_topic "job.created"
create_topic "job.application.submitted"

# ─────────────────────────────────────────────
# Media events
# ─────────────────────────────────────────────
create_topic "media.processed"
create_topic "media.malware.detected"

# ─────────────────────────────────────────────
# Dead Letter Queues (DLQ)
# ─────────────────────────────────────────────
create_topic "post.created.DLQ"                    1
create_topic "message.sent.DLQ"                    1
create_topic "user.connection.requested.DLQ"       1
create_topic "job.application.submitted.DLQ"       1

# ─────────────────────────────────────────────
# Debezium internal topics (CDC / Outbox)
# ─────────────────────────────────────────────
create_topic "debezium_connect_configs"  1
create_topic "debezium_connect_offsets"  1
create_topic "debezium_connect_statuses" 1

echo ""
echo "Todos los topics han sido creados correctamente."
kafka-topics.sh --bootstrap-server "$KAFKA_BROKER" --list
