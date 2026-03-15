# Plan de Implementación: LinkedIn Clone

## Fase 1: Infraestructura Base y Configuración del Monorepo

- [x] 1. Configurar estructura del monorepo
  - Crear estructura de directorios: `backend/`, `frontend/`, `infrastructure/`, `docs/`
  - Configurar `.gitignore`, `README.md` raíz
  - Configurar Gradle multi-módulo para todos los microservicios backend
  - Crear `common-lib` con DTOs base, excepciones y utilidades compartidas
  - _Requisitos: todos_

- [x] 2. Configurar Docker Compose para desarrollo local
  - Definir servicios: MySQL (múltiples instancias), Redis, Kafka + Zookeeper, OpenSearch
  - Configurar redes y volúmenes persistentes
  - Agregar scripts de inicialización de bases de datos
  - Crear `Makefile` con comandos de conveniencia (`make up`, `make down`, `make logs`)
  - _Requisitos: todos_

- [x] 3. Configurar infraestructura AWS con Terraform
  - Módulos: VPC, EKS, RDS MySQL Multi-AZ, ElastiCache Redis, MSK Kafka, OpenSearch
  - Módulos: S3, CloudFront, Route 53, ALB, WAF, ECR, Secrets Manager
  - Configurar variables de entorno por ambiente (dev, staging, prod)
  - _Requisitos: R10, R15_

- [x] 4. Configurar manifiestos Kubernetes base
  - Namespaces, ConfigMaps, ServiceAccounts, RBAC
  - Configurar HPA para cada microservicio
  - Instalar Helm charts: Fluent Bit, OpenTelemetry Collector, KEDA, Argo Rollouts, External Secrets Operator
  - Configurar AWS App Mesh con sidecars Envoy
  - _Requisitos: R10, R15_

---

## Fase 2: API Gateway y Common Library

- [x] 5. Implementar common-lib
  - DTOs de respuesta estándar: `ApiResponse<T>`, `PageResponse<T>`, `ErrorResponse`
  - Excepciones base: `BusinessException`, `ResourceNotFoundException`, `UnauthorizedException`
  - Utilidades: `JwtUtils`, `DateUtils`, `PaginationUtils`
  - Configuración base de Kafka producer/consumer
  - _Requisitos: R1, R10_

- [x] 6. Implementar API Gateway (Spring Cloud Gateway)
  - Configurar rutas para todos los microservicios
  - Implementar `AuthenticationFilter` (validación JWT)
  - Implementar `RateLimitingFilter` con Redis (límites por endpoint)
  - Implementar `IdempotencyFilter` con Redis
  - Implementar `SecurityHeadersFilter` (CSP, HSTS, X-Frame-Options)
  - Configurar Circuit Breaker por ruta con fallbacks
  - Configurar CORS y CSRF protection
  - _Requisitos: R1, R10_

- [x] 7. Implementar BFF (Backend for Frontend)
  - Endpoint agregado de feed: posts + perfiles de autores + conteos de reacciones
  - Endpoint agregado de perfil: datos de usuario + conexiones + experiencia + habilidades
  - Endpoint agregado de home: feed + sugerencias de conexión + empleos recomendados
  - _Requisitos: R3, R2, R6_

---

## Fase 3: Auth Service

- [x] 8. Implementar Auth Service - Registro y Login
  - Esquema de base de datos: `users_auth`, `refresh_tokens`
  - Migraciones Flyway V1 y V2
  - `POST /auth/register` con validación de email único y contraseña segura
  - `POST /auth/login` con BCrypt password verification
  - Generación de JWT (access 15min) y refresh token (7 días) almacenado en Redis
  - Publicar evento `user.registered` a Kafka con Outbox Pattern
  - _Requisitos: R1_

- [x] 9. Implementar Auth Service - OAuth2 y Gestión de Tokens
  - `GET /auth/oauth2/callback/{provider}` para Google y GitHub (Authorization Code + PKCE)
  - `POST /auth/refresh` con validación de refresh token en Redis
  - `POST /auth/logout` con revocación de refresh token y blacklist de JWT en Redis
  - `POST /auth/validate-token` para uso interno del API Gateway
  - Audit log para LOGIN, LOGOUT, REGISTER, PASSWORD_CHANGE
  - _Requisitos: R1_

- [x] 10. Property tests de Auth Service (opcional)
  - Test: el mismo email no puede registrarse dos veces (Propiedad 1)
  - Test: token expirado siempre retorna 401 (Propiedad 2)
  - Test: refresh token revocado siempre retorna 401 (Propiedad 3)

---

## Fase 4: User Service

- [x] 11. Implementar User Service - Perfiles
  - Esquema de base de datos: `user_profiles`, `user_skills`, `user_experience`, `user_education`
  - Migraciones Flyway
  - Consumer Kafka para `user.registered` → crear perfil inicial
  - `GET /users/{userId}` con caché Redis (TTL 30 min, Cache-aside)
  - `PUT /users/{userId}` con invalidación de caché y evento `user.profile.updated`
  - `PUT /users/{userId}/skills` y `PUT /users/{userId}/experience`
  - Outbox Pattern para todos los eventos de usuario
  - _Requisitos: R2_

- [x] 12. Implementar User Service - Conexiones y Sugerencias
  - Esquema: `connections` con estados PENDING/ACCEPTED/BLOCKED
  - `POST /users/{userId}/connections/{targetId}` → Saga: publica `user.connection.requested`
  - `PUT /users/{userId}/connections/{connectionId}/accept` → publica `user.connection.accepted`
  - `DELETE /users/{userId}/connections/{targetId}` → publica `user.connection.removed`
  - `POST /users/{userId}/block/{targetId}`
  - `GET /users/{userId}/connections` con paginación
  - `GET /users/{userId}/suggestions` — algoritmo de amigos de amigos con caché 1h
  - Tabla `saga_failures` para compensaciones fallidas
  - _Requisitos: R2_

- [x] 13. Property tests de User Service (opcional)
  - Test: round-trip de perfil de usuario (Propiedad 4)
  - Test: sugerencias no incluyen al propio usuario ni conexiones existentes (Propiedad 5)
  - Test: sugerencias ordenadas por conexiones en común descendente (Propiedad 6)

---

## Fase 5: Post/Feed Service

- [x] 14. Implementar Post Service - CRUD de Posts
  - Esquema: `posts`, `reactions`, `comments`, `outbox_events`
  - Migraciones Flyway con índices en `author_id`, `created_at`, `deleted_at`
  - CQRS: `PostCommandService` (write DB) y `PostQueryService` (read replica + Redis)
  - `POST /posts` con Idempotency-Key, Outbox Pattern, publicar `post.created`
  - `GET /posts/{postId}` con caché Redis
  - `PUT /posts/{postId}` y `DELETE /posts/{postId}` (soft delete)
  - `POST /posts/{postId}/reactions` — máximo una reacción por usuario (upsert)
  - `POST /posts/{postId}/comments` con soporte de comentarios anidados
  - _Requisitos: R3_

- [x] 15. Implementar Feed Service
  - `GET /feed` — algoritmo Fan-out on Read con caché Redis (TTL 5 min)
  - `GET /feed/trending` — posts con más reacciones en últimas 24h
  - Consumer Kafka para `user.connection.accepted` → invalidar caché de feed
  - Consumer Kafka para `post.created` → invalidar caché de feed de seguidores
  - Keyset pagination (cursor-based) para feeds grandes
  - Filtrar posts de usuarios bloqueados
  - _Requisitos: R3_

- [x] 16. Property tests de Post/Feed Service (opcional)
  - Test: feed siempre ordenado por fecha descendente (Propiedad 7)
  - Test: feed nunca contiene posts de usuarios bloqueados (Propiedad 8)
  - Test: feed retorna exactamente min(size, disponibles) posts (Propiedad 9)
  - Test: un usuario tiene máximo una reacción por publicación (Propiedad 10)

---

## Fase 6: Messaging Service

- [x] 17. Implementar Messaging Service
  - Esquema: `conversations`, `conversation_participants`, `messages`
  - Particionamiento de `messages` por `conversation_id`
  - `GET /conversations` y `GET /conversations/{id}/messages` con paginación cursor
  - `POST /conversations/{id}/messages` con Idempotency-Key
  - `PUT /messages/{id}/read` y `DELETE /messages/{id}` (soft delete)
  - WebSocket endpoint `/ws/messaging` con autenticación JWT
  - Publicar `message.sent` a Kafka con Outbox Pattern
  - Solo participantes de conversación pueden acceder (HTTP 403 para otros)
  - _Requisitos: R4_

- [x] 18. Property tests de Messaging Service (opcional)
  - Test: solo participantes de conversación pueden acceder a mensajes (Propiedad 11)

---

## Fase 7: Notification Service

- [x] 19. Implementar Notification Service
  - Esquema: `notifications`, `notification_preferences`
  - Consumers Kafka para todos los eventos de notificación:
    - `user.connection.requested`, `user.connection.accepted`
    - `post.reaction.added`, `post.comment.added`
    - `message.sent`, `job.application.received`
  - Dead Letter Queue (DLQ) para mensajes fallidos
  - Push de notificaciones via WebSocket/SSE al cliente React
  - `GET /notifications` con paginación y filtro de no leídas
  - `PUT /notifications/{id}/read` y `PUT /notifications/read-all`
  - `GET /notifications/preferences` y `PUT /notifications/preferences`
  - Respetar preferencias del usuario antes de crear notificación
  - _Requisitos: R5_

- [ ] 20. Property tests de Notification Service (opcional)
  - Test: notificaciones respetan preferencias del usuario (Propiedad 12)

---

## Fase 8: Job Service

- [x] 21. Implementar Job Service
  - Esquema: `jobs`, `job_applications` con constraint UNIQUE por (job_id, applicant_id)
  - Migraciones Flyway
  - `GET /jobs` con filtros (título, ubicación, remoto, tipo de empleo, salario)
  - `POST /jobs` (solo empresas verificadas), `PUT /jobs/{id}`, `DELETE /jobs/{id}`
  - `POST /jobs/{id}/apply` con Idempotency-Key — HTTP 409 si ya aplicó
  - `GET /jobs/{id}/applications` (solo reclutador de la empresa)
  - `GET /jobs/recommendations` — basado en habilidades del perfil del usuario
  - Publicar `job.created` y `job.application.submitted` a Kafka con Outbox Pattern
  - _Requisitos: R6_

- [x] 22. Property tests de Job Service (opcional)
  - Test: un usuario no puede aplicar dos veces a la misma oferta (Propiedad 13)

---

## Fase 9: Search Service

- [x] 23. Implementar Search Service
  - Configurar índices OpenSearch: `users_index`, `jobs_index`, `companies_index`, `posts_index`
  - Configurar Debezium CDC connectors para sincronización MySQL → Kafka → OpenSearch
  - `GET /search?q={query}&type={users|jobs|companies|posts}` con paginación
  - `GET /search/users?skills={skill}&location={loc}` con filtros combinados
  - `GET /search/jobs?title={title}&location={loc}&remote={bool}`
  - `GET /search/companies?industry={industry}`
  - Caché Redis para búsquedas frecuentes (TTL 2 min)
  - Consumers Kafka para actualizar índices en tiempo real
  - _Requisitos: R7_

- [x] 24. Property tests de Search Service (opcional)
  - Test: filtros de búsqueda son inclusivos y correctos (Propiedad 14)

---

## Fase 10: Company Service

- [x] 25. Implementar Company Service
  - Esquema: `companies`, `company_followers`, `company_employees`
  - `GET /companies/{id}`, `POST /companies`, `PUT /companies/{id}`
  - `POST /companies/{id}/follow`, `DELETE /companies/{id}/follow`
  - `GET /companies/{id}/followers` y `GET /companies/{id}/employees`
  - `POST /companies/{id}/employees/{userId}` (verificación de empleado)
  - Publicar eventos a Kafka para sincronización con Search Service
  - _Requisitos: R8_

---

## Fase 11: Media Service

- [x] 26. Implementar Media Service
  - Validación de MIME real con Apache Tika (no solo extensión)
  - Validación de tamaño: imágenes ≤ 10MB, videos ≤ 100MB
  - `POST /media/presigned-url` — generar URL pre-firmada S3 (expiración 15 min)
  - `POST /media/confirm` — confirmar subida y disparar Lambda de procesamiento
  - `DELETE /media/{mediaId}` — elimina
  r de S3 y base de datos
  - Integración con AWS Lambda para redimensionamiento de imágenes
  - Integración con GuardDuty Malware Protection via evento S3
  - Consumer Kafka para `media.malware.detected` → marcar como QUARANTINED
  - _Requisitos: R9_

- [x] 27. Property tests de Media Service (opcional)
  - Test: validación de tipo MIME rechaza archivos no permitidos (Propiedad 15)
  - Test: validación de tamaño rechaza archivos que exceden el límite (Propiedad 16)

---

## Fase 12: Frontend React + TypeScript

- [x] 28. Configurar proyecto Frontend
  - Crear proyecto Vite + React 18 + TypeScript
  - Configurar Tailwind CSS con paleta de colores LinkedIn (#0077B5)
  - Configurar Redux Toolkit + RTK Query
  - Configurar React Router v6 con lazy loading de rutas
  - Configurar i18next con `es.json` y `en.json` completos
  - Configurar Axios con interceptores JWT y CSRF
  - Configurar PWA con `vite-plugin-pwa`
  - _Requisitos: R12_

- [x] 29. Implementar páginas de autenticación
  - `LoginPage.tsx` — formulario email/password + botones OAuth2 (Google, GitHub)
  - `RegisterPage.tsx` — formulario de registro con validación
  - `OnboardingPage.tsx` — completar perfil post-registro (foto, headline, skills)
  - Selector de idioma (ES/EN) en header de páginas de auth
  - _Requisitos: R1, R12_

- [x] 30. Implementar Navbar y Layout principal
  - `Navbar.tsx` — logo, búsqueda, iconos de navegación, avatar, selector de idioma
  - `Sidebar.tsx` — resumen de perfil del usuario actual
  - `RightPanel.tsx` — sugerencias de conexión, noticias
  - Layout responsivo similar a LinkedIn
  - _Requisitos: R12_

- [x] 31. Implementar HomePage y Feed
  - `HomePage.tsx` con `Sidebar`, `Feed` y `RightPanel`
  - `CreatePostModal.tsx` — editor de texto, subida de media, selector de visibilidad
  - `FeedPost.tsx` — post con autor, contenido, media, `ReactionBar`, comentarios
  - `ReactionBar.tsx` — 6 tipos de reacción con animación hover
  - Infinite scroll con `useInfiniteScroll` hook
  - Optimistic UI updates para reacciones
  - `ErrorBoundary` wrapping del feed
  - _Requisitos: R3, R12_

- [x] 32. Implementar ProfilePage
  - `ProfileHeader.tsx` — foto, banner, nombre, headline, botones Conectar/Mensaje/Seguir
  - `ExperienceSection.tsx` — lista de experiencias laborales con edición inline
  - `SkillsSection.tsx` — habilidades con endorsements
  - `EducationSection.tsx`
  - Vista propia (editable) vs vista de otro usuario
  - _Requisitos: R2, R12_

- [x] 33. Implementar MessagingPage
  - `ConversationList.tsx` — lista de conversaciones con último mensaje y badge de no leídos
  - `MessageThread.tsx` — historial de mensajes con scroll infinito
  - `MessageInput.tsx` — input con soporte de Enter para enviar
  - WebSocket con `useWebSocket` hook para mensajes en tiempo real
  - _Requisitos: R4, R12_

- [x] 34. Implementar JobsPage y SearchPage
  - `JobsPage.tsx` — lista de empleos con `JobFilters.tsx` (ubicación, remoto, tipo)
  - `JobCard.tsx` y `JobDetail.tsx` con botón de aplicación
  - `SearchPage.tsx` — resultados tabulados por tipo (personas, empleos, empresas, posts)
  - Filtros avanzados por categoría
  - _Requisitos: R6, R7, R12_

- [x] 35. Implementar NotificationsPage y CompanyPage
  - `NotificationsPage.tsx` — lista de notificaciones con marcar como leída
  - Badge de notificaciones no leídas en Navbar (WebSocket)
  - `CompanyPage.tsx` — página de empresa con descripción, empleados, empleos activos
  - Botón de seguir empresa
  - _Requisitos: R5, R8, R12_

---

## Fase 13: Observabilidad y Monitoreo

- [x] 36. Configurar OpenTelemetry y logs centralizados
  - Agregar OpenTelemetry Java Agent a todos los microservicios
  - Configurar Logback con `LogstashEncoder` para logs JSON estructurados
  - Configurar Fluent Bit DaemonSet para recolección de logs en EKS
  - Configurar OpenTelemetry Collector para exportar trazas a AWS X-Ray
  - Configurar correlación de logs con `traceId` y `spanId` en MDC
  - _Requisitos: R11_

- [x] 37. Configurar health checks y alertas CloudWatch
  - Configurar Spring Boot Actuator con liveness y readiness probes en todos los servicios
  - Configurar Kubernetes liveness/readiness probes en todos los deployments
  - Crear dashboards CloudWatch por servicio (latencia p99, error rate, throughput)
  - Configurar alarmas CloudWatch con notificaciones SNS → Slack
  - Configurar métricas Prometheus expuestas via `/actuator/prometheus`
  - _Requisitos: R11_

---

## Fase 14: DevOps y CI/CD

- [x] 38. Configurar pipeline CI/CD con GitHub Actions
  - Workflow de CI: build, unit tests, integration tests (Testcontainers), property tests (jqwik)
  - Docker build y push a Amazon ECR
  - Vulnerability scanning con Trivy (falla en CRITICAL/HIGH)
  - Deploy a EKS staging con smoke tests automáticos
  - Deploy a EKS producción con Canary 10% via Argo Rollouts
  - Rollback automático si métricas degradan
  - _Requisitos: R15_

- [x] 39. Configurar gestión de secrets y rotación
  - Configurar External Secrets Operator con ClusterSecretStore apuntando a AWS Secrets Manager
  - Crear ExternalSecret manifests para cada microservicio
  - Configurar rotación automática de secrets cada hora
  - Configurar Canary Rollout con AnalysisTemplate de error rate
  - _Requisitos: R15_

---

## Fase 15: Compliance, Backup y Disaster Recovery

- [x] 40. Implementar compliance GDPR y retención de datos
  - `DataRetentionScheduler` — purga diaria de datos de usuarios eliminados hace >30 días
  - `AuditLogService` — registro inmutable de acciones sensibles
  - Endpoint `DELETE /users/{id}` con soft delete y publicación de `user.account.deleted`
  - Endpoint `GET /users/{id}/data-export` para derecho de portabilidad de datos
  - Permisos de base de datos: sin UPDATE/DELETE en tabla `audit_log`
  - _Requisitos: R13_

- [x] 41. Implementar feature flags y analytics
  - `FeatureFlagService` integrado con AWS AppConfig
  - Aplicar feature flags en: video-posts, ai-job-recommendations, premium-accounts
  - `analyticsService.ts` en frontend con AWS Kinesis Data Streams
  - Tracking de eventos: POST_VIEWED, JOB_CLICKED, PROFILE_VISITED, SEARCH_PERFORMED
  - _Requisitos: R14_

- [x] 42. Configurar backup y documentar runbooks de DR
  - Configurar RDS automated backups (cada hora, retención 7 días) y snapshots diarios (30 días)
  - Configurar ElastiCache snapshots diarios
  - Configurar S3 versioning y cross-region replication para media
  - Configurar OpenSearch snapshots diarios a S3
  - Documentar runbooks de DR para: falla de DB, falla de Kafka, falla de región
  - Ejecutar load tests con k6 simulando 1,000 usuarios concurrentes
  - _Requisitos: R15_

---

## Checkpoints de Validación

- [x] CP1. Checkpoint Fase 1-2: Infraestructura local funcional, API Gateway enruta correctamente, rate limiting activo
- [x] CP2. Checkpoint Fase 3-4: Registro, login, OAuth2 y perfiles funcionando end-to-end
- [x] CP3. Checkpoint Fase 5-8: Feed, mensajería, notificaciones y empleos funcionando con Kafka
- [x] CP4. Checkpoint Fase 9-12: Frontend completo conectado a todos los microservicios
- [x] CP5. Checkpoint Fase 13-15: Sistema desplegado en AWS con observabilidad, CI/CD y DR validados
