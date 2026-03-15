# ─────────────────────────────────────────────────────────────────────────────
# LinkedIn Clone — Makefile de conveniencia para desarrollo local
# ─────────────────────────────────────────────────────────────────────────────

.PHONY: up down logs clean kafka-topics status help

COMPOSE = docker compose
KAFKA_CONTAINER = linkedin_kafka

## Levantar todos los servicios de infraestructura
up:
	@echo "Levantando servicios..."
	$(COMPOSE) up -d
	@echo ""
	@echo "Servicios disponibles:"
	@echo "  MySQL          → localhost:3306"
	@echo "  Redis          → localhost:6379"
	@echo "  Kafka          → localhost:9092"
	@echo "  Kafka UI       → http://localhost:9000"
	@echo "  OpenSearch     → http://localhost:9200"
	@echo "  OS Dashboards  → http://localhost:5601"
	@echo "  Debezium       → http://localhost:8083"

## Bajar todos los servicios (conserva volúmenes)
down:
	@echo "Bajando servicios..."
	$(COMPOSE) down

## Ver logs en tiempo real (Ctrl+C para salir)
logs:
	$(COMPOSE) logs -f

## Ver logs de un servicio específico: make logs-service SERVICE=kafka
logs-service:
	$(COMPOSE) logs -f $(SERVICE)

## Bajar servicios y eliminar volúmenes (reset completo)
clean:
	@echo "Bajando servicios y eliminando volúmenes..."
	$(COMPOSE) down -v --remove-orphans
	@echo "Limpieza completada."

## Crear todos los topics de Kafka necesarios
kafka-topics:
	@echo "Creando topics de Kafka..."
	@docker exec $(KAFKA_CONTAINER) bash -c "\
		KAFKA_BROKER=localhost:9092 \
		bash /dev/stdin" < infrastructure/scripts/create-kafka-topics.sh
	@echo "Topics creados."

## Ver estado de los contenedores
status:
	$(COMPOSE) ps

## Mostrar esta ayuda
help:
	@echo ""
	@echo "Comandos disponibles:"
	@echo "  make up            Levantar todos los servicios"
	@echo "  make down          Bajar todos los servicios"
	@echo "  make logs          Ver logs en tiempo real"
	@echo "  make logs-service  Ver logs de un servicio (SERVICE=nombre)"
	@echo "  make clean         Bajar y eliminar volúmenes (reset completo)"
	@echo "  make kafka-topics  Crear topics de Kafka"
	@echo "  make status        Ver estado de los contenedores"
	@echo ""
