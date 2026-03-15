# Guía para correr el proyecto

## Requisitos previos

| Herramienta | Versión mínima |
|---|---|
| Java (JDK) | 21 |
| Gradle | 9.x (incluido via wrapper) |
| Node.js | 20 LTS |
| npm | 10+ |
| Docker + Docker Compose | 24+ |

---

## 1. Levantar la infraestructura local (Docker)

Todos los servicios de soporte (MySQL, Redis, Kafka, Zookeeper, OpenSearch) corren en Docker.

```bash
# Desde la raíz del proyecto
docker compose up -d
```

Espera ~30 segundos a que todos los contenedores estén healthy. Puedes verificar con:

```bash
docker compose ps
```

Para detener todo:

```bash
docker compose down
```

Para detener y borrar volúmenes (reset completo de datos):

```bash
docker compose down -v
```

---

## 2. Backend (Spring Boot — Gradle multi-módulo)

### Variables de entorno

Cada microservicio lee variables de entorno con valores por defecto para desarrollo local. No necesitas configurar nada extra si usas Docker Compose con los valores por defecto.

Variables clave (con sus defaults):

| Variable | Default | Descripción |
|---|---|---|
| `DB_HOST` | `localhost` | Host de MySQL |
| `DB_PORT` | `3306` | Puerto de MySQL |
| `DB_PASSWORD` | `root` | Contraseña de MySQL |
| `REDIS_HOST` | `localhost` | Host de Redis |
| `REDIS_PORT` | `6379` | Puerto de Redis |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka brokers |
| `JWT_SECRET` | `change-me-in-production-must-be-at-least-256-bits-long` | Secreto JWT (cambiar en prod) |

### Compilar todos los módulos

```bash
# Desde la raíz del proyecto
./gradlew build -x test
```

### Correr cada microservicio

Abre una terminal por servicio (o usa un process manager). El orden recomendado es:

```bash
# 1. Auth Service (puerto 8081)
./gradlew :backend:auth-service:bootRun

# 2. User Service (puerto 8082)
./gradlew :backend:user-service:bootRun

# 3. Post Service (puerto 8083)
./gradlew :backend:post-service:bootRun

# 4. Messaging Service (puerto 8084)
./gradlew :backend:messaging-service:bootRun

# 5. Notification Service (puerto 8085)
./gradlew :backend:notification-service:bootRun

# 6. Job Service (puerto 8086)
./gradlew :backend:job-service:bootRun

# 7. Search Service (puerto 8087)
./gradlew :backend:search-service:bootRun

# 8. Company Service (puerto 8089)
./gradlew :backend:company-service:bootRun

# 9. Media Service (puerto 8088)
./gradlew :backend:media-service:bootRun

# 10. BFF (puerto 8090)
./gradlew :backend:bff:bootRun

# 11. API Gateway (puerto 8080) — levantar último
./gradlew :backend:api-gateway:bootRun
```

> El API Gateway en `localhost:8080` es el único punto de entrada para el frontend.

### Correr tests

```bash
# Todos los tests (requiere Docker para Testcontainers)
./gradlew test

# Tests de un módulo específico
./gradlew :backend:auth-service:test

# Solo property tests (jqwik)
./gradlew :backend:post-service:test --tests "*.property.*"
```

---

## 3. Frontend (React + Vite)

### Instalar dependencias

```bash
cd frontend
npm install
```

### Variables de entorno

El archivo `frontend/.env` ya está configurado para desarrollo local:

```env
VITE_API_URL=/api
VITE_WS_URL=ws://localhost:8080
```

El proxy de Vite redirige `/api/*` → `http://localhost:8080/*` automáticamente en desarrollo.

Para producción, copia `.env.example` a `.env.production` y ajusta las URLs.

### Correr en modo desarrollo

```bash
cd frontend
npm run dev
```

La app estará disponible en: **http://localhost:3000**

### Build de producción

```bash
cd frontend
npm run build
```

Los archivos estáticos se generan en `frontend/dist/`.

### Preview del build de producción

```bash
cd frontend
npm run preview
```

---

## 4. Flujo completo de desarrollo local

```
Docker Compose (MySQL, Redis, Kafka, OpenSearch)
        ↓
Microservicios Spring Boot (puertos 8081–8090)
        ↓
API Gateway (puerto 8080)
        ↓
Frontend Vite dev server (puerto 3000) → proxy → :8080
```

Orden de arranque recomendado:

1. `docker compose up -d`
2. Esperar que los contenedores estén healthy
3. Levantar los microservicios (en cualquier orden, el Gateway al final)
4. `cd frontend && npm run dev`
5. Abrir http://localhost:3000

---

## 5. Comandos útiles (Makefile)

```bash
make up        # docker compose up -d
make down      # docker compose down
make logs      # docker compose logs -f
make build     # ./gradlew build -x test
make test      # ./gradlew test
```

---

## 6. Puertos de referencia

| Servicio | Puerto |
|---|---|
| API Gateway | 8080 |
| Auth Service | 8081 |
| User Service | 8082 |
| Post Service | 8083 |
| Messaging Service | 8084 |
| Notification Service | 8085 |
| Job Service | 8086 |
| Search Service | 8087 |
| Company Service | 8089 |
| Media Service | 8088 |
| BFF | 8090 |
| Frontend (dev) | 3000 |
| MySQL | 3306 |
| Redis | 6379 |
| Kafka | 9092 |
| OpenSearch | 9200 |

---

## 7. Solución de problemas comunes

**Error: `Connection refused` al arrancar un servicio**
- Verifica que Docker Compose esté corriendo: `docker compose ps`
- Espera a que MySQL esté healthy antes de arrancar servicios con JPA

**Error: `Flyway migration failed`**
- La base de datos puede tener un estado inconsistente. Resetea con: `docker compose down -v && docker compose up -d`

**Error: `JWT_SECRET too short`**
- El secreto por defecto es suficiente para desarrollo. En producción usa una cadena de al menos 32 caracteres aleatorios.

**Frontend: `CORS error`**
- Asegúrate de que el API Gateway esté corriendo en el puerto 8080
- El proxy de Vite solo funciona con `npm run dev`, no con el build de producción

**Frontend: módulos no encontrados después de clonar**
- Ejecuta `npm install` dentro del directorio `frontend/`
