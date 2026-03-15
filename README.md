# LinkedIn Clone

Clon funcional de LinkedIn construido con arquitectura de microservicios.

## Stack Tecnológico

- **Backend**: Java 21 + Spring Boot 3.x (microservicios)
- **Frontend**: React 18 + TypeScript + Vite
- **Mensajería**: Apache Kafka
- **Caché**: Redis
- **Bases de datos**: MySQL (por servicio), OpenSearch
- **Infraestructura**: AWS (EKS, RDS, MSK, ElastiCache, S3, CloudFront)
- **IaC**: Terraform

## Estructura del Proyecto

```
linkedin-clone/
├── backend/
│   ├── api-gateway/
│   ├── auth-service/
│   ├── user-service/
│   ├── post-service/
│   ├── messaging-service/
│   ├── notification-service/
│   ├── job-service/
│   ├── search-service/
│   ├── company-service/
│   ├── media-service/
│   └── common-lib/
├── frontend/
├── infrastructure/
│   └── terraform/
└── docs/
```

## Requisitos Previos

- Java 21
- Node.js 20+
- Docker & Docker Compose
- Terraform 1.6+

## Desarrollo Local

### Levantar infraestructura local

```bash
make up
```

### Compilar todos los microservicios

```bash
./gradlew build
```

### Compilar un servicio específico

```bash
./gradlew :auth-service:build
```

### Ejecutar tests

```bash
./gradlew test
```

### Frontend

```bash
cd frontend
npm install
npm run dev
```

## Microservicios

| Servicio | Puerto | Descripción |
|---|---|---|
| api-gateway | 8080 | Punto de entrada único, JWT auth, rate limiting |
| auth-service | 8081 | Registro, login, OAuth2, tokens |
| user-service | 8082 | Perfiles, conexiones, sugerencias |
| post-service | 8083 | Posts, reacciones, comentarios, feed |
| messaging-service | 8084 | Mensajería directa, WebSocket |
| notification-service | 8085 | Notificaciones en tiempo real |
| job-service | 8086 | Ofertas de trabajo, aplicaciones |
| search-service | 8087 | Búsqueda full-text con OpenSearch |
| company-service | 8088 | Páginas de empresa |
| media-service | 8089 | Subida de archivos a S3 |
