# Documento de Diseño: LinkedIn Clone

## Descripción General

Esta aplicación es un clon funcional de LinkedIn construido con arquitectura de microservicios. El sistema soporta perfiles profesionales, publicaciones, mensajería directa, ofertas de trabajo, búsqueda y notificaciones en tiempo real. Está diseñado para escalar a ~1,000 usuarios diarios con capacidad de crecimiento horizontal, usando Spring Boot + Java 21 en el backend, React.js + TypeScript en el frontend, y desplegado en AWS.

La arquitectura aplica los principales patrones de microservicios: CQRS, Event Sourcing, Saga, Circuit Breaker, Outbox Pattern, BFF, Bulkhead, Sidecar, Service Discovery y API Gateway, garantizando resiliencia, consistencia eventual y alta disponibilidad.

El sistema está diseñado con seguridad como principio central: JWT + OAuth2 para autenticación/autorización, comunicación cifrada TLS, y separación de responsabilidades entre servicios.

---

## 1. Arquitectura General del Sistema

```mermaid
graph TD
    subgraph Clientes
        WEB[React.js + TypeScript]
        MOB[Mobile Browser]
    end

    subgraph AWS_Edge["AWS Edge Layer"]
        CF[CloudFront CDN]
        WAF[AWS WAF]
        R53[Route 53]
    end

    subgraph BFF_Layer["BFF Layer"]
        BFF_WEB[BFF Web - Spring Boot]
    end

    subgraph Gateway["API Gateway Layer"]
        AGW[API Gateway - Spring Cloud Gateway]
        RL[Rate Limiter - Redis]
        AUTH_FILTER[JWT Auth Filter]
    end

    subgraph Services["Microservicios"]
        AUTH[Auth Service]
        USER[User Service]
        POST[Post/Feed Service]
        MSG[Messaging Service]
        NOTIF[Notification Service]
        JOB[Job Service]
        SEARCH[Search Service]
        COMPANY[Company Service]
        MEDIA[Media Service]
    end

    subgraph Messaging["Mensajería Asíncrona"]
        KAFKA[Apache Kafka]
    end

    subgraph Cache["Caché"]
        REDIS[Redis Cluster]
    end

    subgraph Databases["Bases de Datos"]
        MYSQL_USER[(MySQL - Users)]
        MYSQL_POST[(MySQL - Posts)]
        MYSQL_MSG[(MySQL - Messages)]
        MYSQL_JOB[(MySQL - Jobs)]
        MYSQL_COMPANY[(MySQL - Companies)]
        ES[OpenSearch - Search]
    end

    subgraph Infra["Infraestructura AWS"]
        EKS[Amazon EKS]
        RDS[Amazon RDS MySQL]
        MSK[Amazon MSK Kafka]
        ELASTICACHE[ElastiCache Redis]
        S3[Amazon S3]
        OPENSEARCH[Amazon OpenSearch]
    end

    WEB --> CF
    MOB --> CF
    CF --> WAF
    WAF --> R53
    R53 --> BFF_WEB
    BFF_WEB --> AGW
    AGW --> RL
    AGW --> AUTH_FILTER
    AGW --> AUTH
    AGW --> USER
    AGW --> POST
    AGW --> MSG
    AGW --> NOTIF
    AGW --> JOB
    AGW --> SEARCH
    AGW --> COMPANY
    AGW --> MEDIA
    AUTH --> REDIS
    USER --> MYSQL_USER
    POST --> MYSQL_POST
    POST --> KAFKA
    MSG --> MYSQL_MSG
    MSG --> KAFKA
    NOTIF --> KAFKA
    JOB --> MYSQL_JOB
    SEARCH --> ES
    COMPANY --> MYSQL_COMPANY
    MEDIA --> S3
    KAFKA --> MSK
    REDIS --> ELASTICACHE
    MYSQL_USER --> RDS
```


---

## 2. Patrones de Microservicios Aplicados

### 2.1 API Gateway
Punto de entrada único. Maneja autenticación JWT, rate limiting, routing y load balancing. Implementado con Spring Cloud Gateway.

### 2.2 BFF (Backend for Frontend)
Capa intermedia entre el cliente React y el API Gateway. Agrega respuestas de múltiples servicios para optimizar las llamadas del frontend (ej: feed = posts + usuarios + reacciones en una sola llamada).

### 2.3 CQRS (Command Query Responsibility Segregation)
Separación de operaciones de escritura (Commands) y lectura (Queries) en Post/Feed Service y User Service. Las queries leen desde réplicas de lectura o caché Redis; los commands escriben en la base de datos principal y publican eventos a Kafka.

### 2.4 Event Sourcing
El estado de entidades críticas (posts, conexiones, mensajes) se reconstruye a partir de una secuencia inmutable de eventos almacenados en Kafka. Permite auditoría completa y replay de eventos.

### 2.5 Saga Pattern (Coreografía)
Para flujos distribuidos como "crear conexión entre usuarios": cada servicio escucha eventos de Kafka y ejecuta su paso local. Si falla, publica un evento de compensación.

```mermaid
sequenceDiagram
    participant US as User Service
    participant KAFKA as Kafka
    participant NS as Notification Service
    participant SS as Search Service

    US->>KAFKA: ConnectionRequestedEvent
    KAFKA->>NS: ConnectionRequestedEvent
    NS->>NS: Enviar notificación al receptor
    KAFKA->>SS: ConnectionRequestedEvent
    SS->>SS: Actualizar índice de conexiones
    US->>KAFKA: ConnectionAcceptedEvent
    KAFKA->>NS: ConnectionAcceptedEvent
    NS->>NS: Notificar a ambos usuarios
```

### 2.6 Outbox Pattern
Garantiza consistencia entre escritura en base de datos y publicación de eventos Kafka. Cada servicio escribe en su tabla `outbox` dentro de la misma transacción DB, y un proceso separado (Debezium CDC) lee y publica a Kafka.

### 2.7 Circuit Breaker (Resilience4j)
Cada microservicio tiene un Circuit Breaker configurado para llamadas síncronas entre servicios. Si un servicio falla repetidamente, el circuito se abre y retorna un fallback.

### 2.8 Bulkhead
Pools de threads separados por servicio destino. Si el Search Service se satura, no afecta los threads del User Service.

### 2.9 Retry Pattern
Reintentos con backoff exponencial para llamadas a servicios externos (OAuth2 providers, S3, OpenSearch).

### 2.10 Service Discovery
Spring Cloud con Eureka o AWS Cloud Map para registro y descubrimiento dinámico de instancias de servicios en EKS.

### 2.11 Sidecar Pattern
Cada pod en EKS incluye un sidecar de Envoy Proxy (service mesh con AWS App Mesh) para: observabilidad, mTLS entre servicios, y circuit breaking a nivel de red.

### 2.12 Strangler Fig
Aplicable si se migra desde un monolito existente. No aplica en este caso (greenfield), pero la arquitectura está preparada para extraer servicios incrementalmente.

---

## 3. Microservicios: Diseño Detallado

### 3.1 Auth Service

**Responsabilidades**: Registro, login, OAuth2 (Google/GitHub), emisión y validación de JWT, refresh tokens, logout.

```mermaid
graph LR
    CLIENT --> AUTH_SVC[Auth Service]
    AUTH_SVC --> MYSQL_AUTH[(MySQL - auth_db)]
    AUTH_SVC --> REDIS_TOKENS[(Redis - tokens)]
    AUTH_SVC --> OAUTH2[OAuth2 Providers]
    AUTH_SVC --> KAFKA_AUTH[Kafka - user.registered]
```

**Endpoints principales**:
```
POST /auth/register
POST /auth/login
POST /auth/refresh
POST /auth/logout
GET  /auth/oauth2/callback/{provider}
POST /auth/validate-token
```

**Modelo de datos**:
```sql
CREATE TABLE users_auth (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    email       VARCHAR(255) UNIQUE NOT NULL,
    password    VARCHAR(255),
    provider    ENUM('LOCAL','GOOGLE','GITHUB'),
    provider_id VARCHAR(255),
    enabled     BOOLEAN DEFAULT TRUE,
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE refresh_tokens (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id     BIGINT NOT NULL,
    token       VARCHAR(512) UNIQUE NOT NULL,
    expires_at  TIMESTAMP NOT NULL,
    revoked     BOOLEAN DEFAULT FALSE
);
```


### 3.2 User Service

**Responsabilidades**: Perfiles de usuario, conexiones, seguidores, habilidades, experiencia laboral.

```mermaid
graph LR
    AGW --> USER_SVC[User Service]
    USER_SVC --> MYSQL_USER[(MySQL - user_db)]
    USER_SVC --> REDIS_PROFILE[(Redis - profile cache)]
    USER_SVC --> KAFKA_USER[Kafka - user.events]
    USER_SVC --> MEDIA_SVC[Media Service]
```

**Endpoints principales**:
```
GET    /users/{userId}
PUT    /users/{userId}
GET    /users/{userId}/connections
POST   /users/{userId}/connections/{targetId}
DELETE /users/{userId}/connections/{targetId}
GET    /users/{userId}/feed-suggestions
PUT    /users/{userId}/skills
PUT    /users/{userId}/experience
```

**Modelo de datos**:
```sql
CREATE TABLE user_profiles (
    id              BIGINT PRIMARY KEY,
    full_name       VARCHAR(255) NOT NULL,
    headline        VARCHAR(220),
    summary         TEXT,
    location        VARCHAR(255),
    profile_pic_url VARCHAR(512),
    banner_url      VARCHAR(512),
    public_url      VARCHAR(100) UNIQUE,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP
);

CREATE TABLE connections (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    requester_id BIGINT NOT NULL,
    receiver_id  BIGINT NOT NULL,
    status      ENUM('PENDING','ACCEPTED','BLOCKED') DEFAULT 'PENDING',
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_connection (requester_id, receiver_id)
);

CREATE TABLE user_skills (
    id       BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id  BIGINT NOT NULL,
    skill    VARCHAR(100) NOT NULL
);

CREATE TABLE user_experience (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id     BIGINT NOT NULL,
    company_id  BIGINT,
    title       VARCHAR(255) NOT NULL,
    start_date  DATE NOT NULL,
    end_date    DATE,
    description TEXT
);
```

### 3.3 Post/Feed Service

**Responsabilidades**: Crear/editar/eliminar publicaciones, reacciones, comentarios, generación de feed personalizado.

**Patrón CQRS aplicado**:

```mermaid
graph TD
    subgraph Commands
        CREATE_POST[CreatePostCommand]
        REACT[ReactToPostCommand]
        COMMENT[AddCommentCommand]
    end
    subgraph Queries
        GET_FEED[GetFeedQuery]
        GET_POST[GetPostQuery]
    end
    subgraph Write_Side
        POST_CMD_HANDLER[Command Handler]
        MYSQL_WRITE[(MySQL - posts_write)]
        OUTBOX[(Outbox Table)]
    end
    subgraph Read_Side
        POST_QUERY_HANDLER[Query Handler]
        REDIS_FEED[(Redis - feed cache)]
        MYSQL_READ[(MySQL - posts_read replica)]
    end

    CREATE_POST --> POST_CMD_HANDLER
    POST_CMD_HANDLER --> MYSQL_WRITE
    POST_CMD_HANDLER --> OUTBOX
    OUTBOX --> KAFKA[Kafka]
    KAFKA --> POST_QUERY_HANDLER
    POST_QUERY_HANDLER --> REDIS_FEED
    GET_FEED --> POST_QUERY_HANDLER
    POST_QUERY_HANDLER --> MYSQL_READ
```

**Endpoints principales**:
```
POST   /posts
GET    /posts/{postId}
PUT    /posts/{postId}
DELETE /posts/{postId}
POST   /posts/{postId}/reactions
GET    /posts/{postId}/comments
POST   /posts/{postId}/comments
GET    /feed
GET    /feed/trending
```

**Modelo de datos**:
```sql
CREATE TABLE posts (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    author_id   BIGINT NOT NULL,
    content     TEXT NOT NULL,
    media_urls  JSON,
    visibility  ENUM('PUBLIC','CONNECTIONS','PRIVATE') DEFAULT 'PUBLIC',
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP,
    deleted_at  TIMESTAMP
);

CREATE TABLE reactions (
    id       BIGINT PRIMARY KEY AUTO_INCREMENT,
    post_id  BIGINT NOT NULL,
    user_id  BIGINT NOT NULL,
    type     ENUM('LIKE','CELEBRATE','SUPPORT','LOVE','INSIGHTFUL','FUNNY'),
    UNIQUE KEY uq_reaction (post_id, user_id)
);

CREATE TABLE comments (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    post_id     BIGINT NOT NULL,
    author_id   BIGINT NOT NULL,
    parent_id   BIGINT,
    content     TEXT NOT NULL,
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE outbox_events (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    aggregate_type VARCHAR(100) NOT NULL,
    aggregate_id   BIGINT NOT NULL,
    event_type     VARCHAR(100) NOT NULL,
    payload        JSON NOT NULL,
    published      BOOLEAN DEFAULT FALSE,
    created_at     TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```


### 3.4 Messaging Service

**Responsabilidades**: Mensajes directos entre usuarios, conversaciones, estado de lectura, WebSocket para tiempo real.

```mermaid
sequenceDiagram
    participant U1 as Usuario A (React)
    participant WS as WebSocket Gateway
    participant MSG as Messaging Service
    participant KAFKA as Kafka
    participant U2 as Usuario B (React)

    U1->>WS: CONNECT (JWT)
    WS->>MSG: Autenticar conexión
    U1->>WS: SEND_MESSAGE {to: userId, content}
    WS->>MSG: saveMessage()
    MSG->>KAFKA: MessageSentEvent
    KAFKA->>WS: MessageSentEvent
    WS->>U2: PUSH message (WebSocket)
    MSG->>KAFKA: NotificationEvent
```

**Endpoints principales**:
```
GET    /conversations
GET    /conversations/{conversationId}/messages
POST   /conversations/{conversationId}/messages
PUT    /messages/{messageId}/read
DELETE /messages/{messageId}
WS     /ws/messaging (WebSocket)
```

**Modelo de datos**:
```sql
CREATE TABLE conversations (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE conversation_participants (
    conversation_id BIGINT NOT NULL,
    user_id         BIGINT NOT NULL,
    PRIMARY KEY (conversation_id, user_id)
);

CREATE TABLE messages (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    conversation_id BIGINT NOT NULL,
    sender_id       BIGINT NOT NULL,
    content         TEXT NOT NULL,
    media_url       VARCHAR(512),
    read_at         TIMESTAMP,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted_at      TIMESTAMP
);
```

### 3.5 Notification Service

**Responsabilidades**: Notificaciones en tiempo real (conexiones, likes, comentarios, mensajes, empleos), SSE/WebSocket push, preferencias de notificación.

**Flujo de eventos Kafka**:
```
user.connection.requested  → Notificar al receptor
user.connection.accepted   → Notificar al solicitante
post.reaction.added        → Notificar al autor del post
post.comment.added         → Notificar al autor del post
message.sent               → Notificar al receptor
job.application.received   → Notificar al reclutador
```

**Modelo de datos**:
```sql
CREATE TABLE notifications (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id     BIGINT NOT NULL,
    type        VARCHAR(100) NOT NULL,
    title       VARCHAR(255) NOT NULL,
    body        TEXT,
    reference_id BIGINT,
    reference_type VARCHAR(100),
    read_at     TIMESTAMP,
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE notification_preferences (
    user_id     BIGINT PRIMARY KEY,
    email_enabled BOOLEAN DEFAULT TRUE,
    push_enabled  BOOLEAN DEFAULT TRUE,
    connection_notifs BOOLEAN DEFAULT TRUE,
    message_notifs    BOOLEAN DEFAULT TRUE,
    job_notifs        BOOLEAN DEFAULT TRUE
);
```

### 3.6 Job Service

**Responsabilidades**: Publicación de ofertas de trabajo, aplicaciones, búsqueda de empleos, recomendaciones.

**Endpoints principales**:
```
GET    /jobs
GET    /jobs/{jobId}
POST   /jobs
PUT    /jobs/{jobId}
DELETE /jobs/{jobId}
POST   /jobs/{jobId}/apply
GET    /jobs/{jobId}/applications
GET    /jobs/recommendations
```

**Modelo de datos**:
```sql
CREATE TABLE jobs (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    company_id      BIGINT NOT NULL,
    posted_by       BIGINT NOT NULL,
    title           VARCHAR(255) NOT NULL,
    description     TEXT NOT NULL,
    location        VARCHAR(255),
    remote          BOOLEAN DEFAULT FALSE,
    salary_min      DECIMAL(10,2),
    salary_max      DECIMAL(10,2),
    employment_type ENUM('FULL_TIME','PART_TIME','CONTRACT','INTERNSHIP'),
    status          ENUM('OPEN','CLOSED','DRAFT') DEFAULT 'OPEN',
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expires_at      TIMESTAMP
);

CREATE TABLE job_applications (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    job_id      BIGINT NOT NULL,
    applicant_id BIGINT NOT NULL,
    resume_url  VARCHAR(512),
    cover_letter TEXT,
    status      ENUM('PENDING','REVIEWED','REJECTED','ACCEPTED') DEFAULT 'PENDING',
    applied_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_application (job_id, applicant_id)
);
```


### 3.7 Search Service

**Responsabilidades**: Búsqueda full-text de usuarios, empresas, empleos y publicaciones usando OpenSearch.

**Endpoints principales**:
```
GET /search?q={query}&type={users|jobs|companies|posts}
GET /search/users?skills={skill}&location={loc}
GET /search/jobs?title={title}&location={loc}&remote={bool}
GET /search/companies?industry={industry}
```

**Índices OpenSearch**:
- `users_index`: id, fullName, headline, skills, location
- `jobs_index`: id, title, description, location, companyName, skills
- `companies_index`: id, name, industry, location, size
- `posts_index`: id, content, authorName, createdAt

**Sincronización**: Debezium CDC lee cambios de MySQL y publica a Kafka → Search Service consume y actualiza índices OpenSearch.

### 3.8 Company Service

**Responsabilidades**: Páginas de empresa, empleados, seguidores, publicaciones de empresa.

**Modelo de datos**:
```sql
CREATE TABLE companies (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    name        VARCHAR(255) NOT NULL,
    description TEXT,
    industry    VARCHAR(100),
    size        ENUM('1_10','11_50','51_200','201_500','501_1000','1001_PLUS'),
    website     VARCHAR(512),
    logo_url    VARCHAR(512),
    banner_url  VARCHAR(512),
    location    VARCHAR(255),
    founded_year INT,
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE company_followers (
    company_id  BIGINT NOT NULL,
    user_id     BIGINT NOT NULL,
    followed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (company_id, user_id)
);

CREATE TABLE company_employees (
    company_id  BIGINT NOT NULL,
    user_id     BIGINT NOT NULL,
    role        VARCHAR(100),
    verified    BOOLEAN DEFAULT FALSE,
    PRIMARY KEY (company_id, user_id)
);
```

### 3.9 Media Service

**Responsabilidades**: Subida de imágenes y videos, generación de URLs pre-firmadas S3, redimensionamiento de imágenes.

**Flujo de subida**:
```mermaid
sequenceDiagram
    participant CLIENT as React Client
    participant MEDIA as Media Service
    participant S3 as Amazon S3
    participant CF as CloudFront

    CLIENT->>MEDIA: POST /media/presigned-url {type, size}
    MEDIA->>S3: generatePresignedUrl()
    S3-->>MEDIA: presignedUrl + objectKey
    MEDIA-->>CLIENT: {uploadUrl, objectKey, cdnUrl}
    CLIENT->>S3: PUT {file} (directo a S3)
    S3-->>CLIENT: 200 OK
    CLIENT->>MEDIA: POST /media/confirm {objectKey}
    MEDIA->>S3: triggerProcessing (Lambda)
    MEDIA-->>CLIENT: {finalUrl}
```

**Endpoints principales**:
```
POST /media/presigned-url
POST /media/confirm
DELETE /media/{mediaId}
GET  /media/{mediaId}
```

---

## 4. Estrategia de Comunicación

### 4.1 Comunicación Síncrona (REST/HTTP)
Usada para operaciones que requieren respuesta inmediata:
- Cliente → BFF → API Gateway → Servicios
- Auth Service → validación de tokens
- Media Service → generación de URLs pre-firmadas

### 4.2 Comunicación Asíncrona (Kafka)
Usada para eventos y operaciones que no requieren respuesta inmediata:

| Topic Kafka | Productor | Consumidores |
|---|---|---|
| `user.registered` | Auth Service | User Service, Notification Service |
| `user.connection.requested` | User Service | Notification Service, Search Service |
| `user.connection.accepted` | User Service | Notification Service, Search Service, Feed Service |
| `post.created` | Post Service | Notification Service, Search Service, Feed Service |
| `post.reaction.added` | Post Service | Notification Service |
| `post.comment.added` | Post Service | Notification Service |
| `message.sent` | Messaging Service | Notification Service |
| `job.created` | Job Service | Search Service, Notification Service |
| `job.application.submitted` | Job Service | Notification Service |
| `media.processed` | Media Service | Post Service, User Service |


---

## 5. Estrategia de Seguridad

### 5.1 Autenticación y Autorización

```mermaid
sequenceDiagram
    participant CLIENT as React Client
    participant AGW as API Gateway
    participant AUTH as Auth Service
    participant SVC as Microservicio

    CLIENT->>AGW: POST /auth/login {email, password}
    AGW->>AUTH: forward request
    AUTH->>AUTH: validar credenciales
    AUTH-->>CLIENT: {accessToken (15min), refreshToken (7d)}
    CLIENT->>AGW: GET /users/me (Bearer accessToken)
    AGW->>AGW: validar JWT (firma + expiración)
    AGW->>SVC: forward + X-User-Id header
    SVC-->>CLIENT: respuesta
    CLIENT->>AGW: POST /auth/refresh {refreshToken}
    AGW->>AUTH: validar refreshToken en Redis
    AUTH-->>CLIENT: nuevo accessToken
```

**JWT Claims**:
```json
{
  "sub": "userId",
  "email": "user@example.com",
  "roles": ["ROLE_USER"],
  "iat": 1700000000,
  "exp": 1700000900
}
```

### 5.2 OAuth2 (Google / GitHub)
- Flujo Authorization Code con PKCE
- El Auth Service actúa como OAuth2 Client
- Al recibir el callback, crea o vincula la cuenta local y emite JWT propio

### 5.3 Seguridad entre Servicios
- mTLS entre pods via Envoy Sidecar (AWS App Mesh)
- El API Gateway inyecta `X-User-Id` y `X-User-Roles` headers tras validar JWT
- Los microservicios confían en estos headers (no re-validan JWT)
- Secrets gestionados con AWS Secrets Manager

### 5.4 Rate Limiting
```
- /auth/login: 5 req/min por IP
- /auth/register: 3 req/min por IP
- /api/*: 100 req/min por usuario autenticado
- /media/presigned-url: 20 req/min por usuario
```
Implementado con Redis + Spring Cloud Gateway `RequestRateLimiter`.

### 5.5 Otras Medidas
- AWS WAF: protección contra SQLi, XSS, DDoS
- HTTPS/TLS 1.3 en todos los endpoints
- CORS configurado solo para dominios permitidos
- Validación de input con Bean Validation (Jakarta)
- Sanitización de contenido HTML en posts/comentarios

---

## 6. Diseño de Bajo Nivel: Estructuras de Código

### 6.1 Estructura de Proyecto (Monorepo)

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
│   └── common-lib/          # DTOs, excepciones, utilidades compartidas
├── frontend/
│   ├── src/
│   │   ├── components/
│   │   ├── pages/
│   │   ├── hooks/
│   │   ├── store/           # Redux Toolkit
│   │   ├── services/        # API clients
│   │   ├── i18n/            # en.json, es.json
│   │   └── types/
│   └── public/
├── infrastructure/
│   ├── terraform/           # IaC AWS
│   ├── k8s/                 # Manifiestos Kubernetes
│   └── docker-compose.yml   # Desarrollo local
└── docs/
```

### 6.2 Estructura de cada Microservicio (Spring Boot)

```
{service-name}/
├── src/main/java/com/linkedinclone/{service}/
│   ├── config/
│   │   ├── SecurityConfig.java
│   │   ├── KafkaConfig.java
│   │   └── RedisConfig.java
│   ├── controller/
│   │   └── {Entity}Controller.java
│   ├── service/
│   │   ├── command/          # CQRS - Commands
│   │   │   └── {Entity}CommandService.java
│   │   └── query/            # CQRS - Queries
│   │       └── {Entity}QueryService.java
│   ├── domain/
│   │   ├── model/
│   │   │   └── {Entity}.java
│   │   └── event/
│   │       └── {Entity}Event.java
│   ├── repository/
│   │   └── {Entity}Repository.java
│   ├── kafka/
│   │   ├── producer/
│   │   │   └── {Entity}EventProducer.java
│   │   └── consumer/
│   │       └── {Entity}EventConsumer.java
│   ├── dto/
│   │   ├── request/
│   │   └── response/
│   └── exception/
│       └── GlobalExceptionHandler.java
└── src/main/resources/
    └── application.yml
```


### 6.3 Firmas de Métodos Clave

#### Auth Service

```java
// AuthController.java
@RestController
@RequestMapping("/auth")
public class AuthController {
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request);

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request);

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@RequestBody RefreshTokenRequest request);

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader("Authorization") String token);
}

// JwtService.java
@Service
public class JwtService {
    public String generateAccessToken(UserDetails user);
    public String generateRefreshToken(UserDetails user);
    public Claims extractClaims(String token);
    public boolean isTokenValid(String token, UserDetails user);
    public String extractUserId(String token);
}

// AuthCommandService.java
@Service
@Transactional
public class AuthCommandService {
    public AuthResponse register(RegisterRequest request);
    public AuthResponse login(LoginRequest request);
    public AuthResponse refreshToken(String refreshToken);
    public void logout(String userId);
    public AuthResponse handleOAuth2Callback(String provider, String code);
}
```

#### User Service

```java
// UserCommandService.java
@Service
@Transactional
public class UserCommandService {
    public UserProfileResponse updateProfile(Long userId, UpdateProfileRequest request);
    public ConnectionResponse sendConnectionRequest(Long requesterId, Long receiverId);
    public ConnectionResponse acceptConnection(Long userId, Long connectionId);
    public void removeConnection(Long userId, Long targetId);
    public void blockUser(Long userId, Long targetId);
}

// UserQueryService.java
@Service
@Transactional(readOnly = true)
public class UserQueryService {
    public UserProfileResponse getProfile(Long userId);
    public Page<ConnectionResponse> getConnections(Long userId, Pageable pageable);
    public List<UserSuggestionResponse> getSuggestedConnections(Long userId);
    public boolean areConnected(Long userId1, Long userId2);
}
```

#### Post Service

```java
// PostCommandService.java
@Service
@Transactional
public class PostCommandService {
    public PostResponse createPost(Long authorId, CreatePostRequest request);
    public PostResponse updatePost(Long postId, Long userId, UpdatePostRequest request);
    public void deletePost(Long postId, Long userId);
    public ReactionResponse addReaction(Long postId, Long userId, ReactionType type);
    public CommentResponse addComment(Long postId, Long userId, AddCommentRequest request);
}

// FeedQueryService.java
@Service
public class FeedQueryService {
    public Page<PostResponse> getFeed(Long userId, Pageable pageable);
    public Page<PostResponse> getTrendingPosts(Pageable pageable);
    public PostResponse getPost(Long postId);
    public Page<CommentResponse> getComments(Long postId, Pageable pageable);
}
```

#### Circuit Breaker (Resilience4j)

```java
// Ejemplo en User Service llamando a Post Service
@Service
public class UserFeedAggregator {

    @CircuitBreaker(name = "postService", fallbackMethod = "getFeedFallback")
    @Retry(name = "postService")
    @Bulkhead(name = "postService")
    public List<PostResponse> getUserFeed(Long userId) {
        return postServiceClient.getFeedForUser(userId);
    }

    public List<PostResponse> getFeedFallback(Long userId, Exception ex) {
        log.warn("Post service unavailable for user {}, returning cached feed", userId);
        return feedCacheService.getCachedFeed(userId);
    }
}
```

#### Outbox Pattern

```java
// OutboxEventPublisher.java
@Service
@Transactional
public class OutboxEventPublisher {
    public void publish(String aggregateType, Long aggregateId,
                        String eventType, Object payload) {
        OutboxEvent event = OutboxEvent.builder()
            .aggregateType(aggregateType)
            .aggregateId(aggregateId)
            .eventType(eventType)
            .payload(objectMapper.writeValueAsString(payload))
            .build();
        outboxRepository.save(event);
    }
}

// OutboxPoller.java (scheduled)
@Component
public class OutboxPoller {
    @Scheduled(fixedDelay = 1000)
    @Transactional
    public void pollAndPublish() {
        List<OutboxEvent> pending = outboxRepository.findByPublishedFalseOrderByCreatedAtAsc();
        pending.forEach(event -> {
            kafkaTemplate.send(event.getEventType(), event.getPayload());
            event.setPublished(true);
        });
        outboxRepository.saveAll(pending);
    }
}
```

### 6.4 Algoritmos Clave

#### Generación de Feed (Fan-out on Read)

```pascal
ALGORITHM generateFeed(userId, page, size)
INPUT: userId: Long, page: Int, size: Int
OUTPUT: List<PostResponse>

PRECONDITIONS:
  - userId es un usuario válido y autenticado
  - page >= 0, size > 0 AND size <= 50

BEGIN
  cacheKey ← "feed:" + userId + ":" + page

  // Intentar desde caché
  cachedFeed ← redis.get(cacheKey)
  IF cachedFeed IS NOT NULL THEN
    RETURN deserialize(cachedFeed)
  END IF

  // Obtener conexiones del usuario
  connectionIds ← userService.getConnectionIds(userId)
  followingIds  ← userService.getFollowingIds(userId)
  authorIds     ← UNION(connectionIds, followingIds, {userId})

  // Consultar posts recientes de autores relevantes
  posts ← postRepository.findByAuthorIdInAndDeletedAtIsNull(
    authorIds,
    PageRequest.of(page, size, Sort.by("createdAt").descending())
  )

  // Enriquecer con datos de autor y reacciones
  enrichedPosts ← []
  FOR each post IN posts DO
    author    ← userService.getProfileSummary(post.authorId)
    reactions ← reactionRepository.countByPostId(post.id)
    enrichedPosts.add(PostResponse.from(post, author, reactions))
  END FOR

  // Guardar en caché por 5 minutos
  redis.setex(cacheKey, 300, serialize(enrichedPosts))

  RETURN enrichedPosts
END

POSTCONDITIONS:
  - Retorna lista de posts ordenados por fecha descendente
  - Cada post incluye datos del autor y conteo de reacciones
  - Resultado cacheado para requests subsiguientes
```

#### Algoritmo de Sugerencias de Conexión

```pascal
ALGORITHM suggestConnections(userId, limit)
INPUT: userId: Long, limit: Int
OUTPUT: List<UserSuggestion>

PRECONDITIONS:
  - userId es válido
  - limit > 0 AND limit <= 20

BEGIN
  directConnections ← connectionRepository.findAcceptedConnectionIds(userId)
  
  // Amigos de amigos (2do grado)
  secondDegree ← {}
  FOR each connId IN directConnections DO
    theirConnections ← connectionRepository.findAcceptedConnectionIds(connId)
    FOR each candidate IN theirConnections DO
      IF candidate != userId AND candidate NOT IN directConnections THEN
        secondDegree[candidate] ← secondDegree.getOrDefault(candidate, 0) + 1
      END IF
    END FOR
  END FOR

  // Ordenar por número de conexiones en común (descendente)
  sorted ← secondDegree.entries().sortByValueDescending()
  topCandidates ← sorted.take(limit).map(entry => entry.key)

  // Enriquecer con perfil
  suggestions ← []
  FOR each candidateId IN topCandidates DO
    profile ← userService.getProfileSummary(candidateId)
    mutualCount ← secondDegree[candidateId]
    suggestions.add(UserSuggestion.from(profile, mutualCount))
  END FOR

  RETURN suggestions
END

POSTCONDITIONS:
  - Retorna usuarios no conectados ordenados por conexiones en común
  - Excluye al propio usuario y conexiones existentes
  - Máximo `limit` sugerencias
```


---

## 7. Frontend: React.js + TypeScript

### 7.1 Estructura de Componentes

```
src/
├── components/
│   ├── layout/
│   │   ├── Navbar.tsx
│   │   ├── Sidebar.tsx
│   │   └── RightPanel.tsx
│   ├── feed/
│   │   ├── FeedPost.tsx
│   │   ├── CreatePostModal.tsx
│   │   └── ReactionBar.tsx
│   ├── profile/
│   │   ├── ProfileHeader.tsx
│   │   ├── ExperienceSection.tsx
│   │   └── SkillsSection.tsx
│   ├── messaging/
│   │   ├── ConversationList.tsx
│   │   ├── MessageThread.tsx
│   │   └── MessageInput.tsx
│   ├── jobs/
│   │   ├── JobCard.tsx
│   │   ├── JobDetail.tsx
│   │   └── JobFilters.tsx
│   └── common/
│       ├── Avatar.tsx
│       ├── Button.tsx
│       └── LoadingSpinner.tsx
├── pages/
│   ├── HomePage.tsx
│   ├── ProfilePage.tsx
│   ├── MessagingPage.tsx
│   ├── JobsPage.tsx
│   ├── CompanyPage.tsx
│   ├── SearchPage.tsx
│   ├── LoginPage.tsx
│   └── RegisterPage.tsx
├── store/
│   ├── index.ts              # Redux store
│   ├── authSlice.ts
│   ├── feedSlice.ts
│   ├── messagingSlice.ts
│   └── notificationSlice.ts
├── services/
│   ├── api.ts                # Axios instance + interceptors
│   ├── authService.ts
│   ├── userService.ts
│   ├── postService.ts
│   └── messagingService.ts
├── hooks/
│   ├── useWebSocket.ts
│   ├── useInfiniteScroll.ts
│   └── useNotifications.ts
└── i18n/
    ├── index.ts              # i18next config
    ├── en.json
    └── es.json
```

### 7.2 Internacionalización (i18n)

```typescript
// i18n/index.ts
import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import en from './en.json';
import es from './es.json';

i18n.use(initReactI18next).init({
  resources: { en: { translation: en }, es: { translation: es } },
  lng: localStorage.getItem('language') || 'es',
  fallbackLng: 'en',
  interpolation: { escapeValue: false }
});

export default i18n;
```

```json
// i18n/es.json (muestra)
{
  "nav": {
    "home": "Inicio",
    "network": "Mi red",
    "jobs": "Empleos",
    "messaging": "Mensajería",
    "notifications": "Notificaciones"
  },
  "feed": {
    "createPost": "Empieza una publicación",
    "like": "Me gusta",
    "comment": "Comentar",
    "share": "Compartir"
  },
  "profile": {
    "connect": "Conectar",
    "message": "Mensaje",
    "follow": "Seguir",
    "editProfile": "Editar perfil"
  }
}
```

### 7.3 WebSocket para Notificaciones y Mensajería

```typescript
// hooks/useWebSocket.ts
export function useWebSocket(userId: string) {
  const dispatch = useAppDispatch();

  useEffect(() => {
    const ws = new WebSocket(`${WS_URL}/ws/messaging?token=${getAccessToken()}`);

    ws.onmessage = (event) => {
      const message = JSON.parse(event.data);
      switch (message.type) {
        case 'NEW_MESSAGE':
          dispatch(addMessage(message.payload));
          break;
        case 'NOTIFICATION':
          dispatch(addNotification(message.payload));
          break;
      }
    };

    return () => ws.close();
  }, [userId]);
}
```

---

## 8. Infraestructura AWS

### 8.1 Servicios AWS Recomendados

| Componente | Servicio AWS | Justificación |
|---|---|---|
| Contenedores | Amazon EKS | Kubernetes gestionado, autoscaling nativo |
| Base de datos | Amazon RDS MySQL Multi-AZ | Alta disponibilidad, backups automáticos |
| Caché | Amazon ElastiCache (Redis) | Baja latencia, cluster mode |
| Mensajería | Amazon MSK (Kafka) | Kafka gestionado, sin overhead operacional |
| Búsqueda | Amazon OpenSearch Service | OpenSearch gestionado, escalable |
| Almacenamiento | Amazon S3 + CloudFront | CDN global para media |
| DNS | Amazon Route 53 | Routing de latencia, health checks |
| CDN | Amazon CloudFront | Distribución global, caché de assets |
| WAF | AWS WAF | Protección contra ataques web |
| Secrets | AWS Secrets Manager | Gestión segura de credenciales |
| Monitoreo | Amazon CloudWatch + X-Ray | Logs, métricas, trazas distribuidas |
| CI/CD | AWS CodePipeline + CodeBuild | Pipeline automatizado |
| Registry | Amazon ECR | Registro de imágenes Docker |
| Load Balancer | AWS ALB | Balanceo de carga HTTP/WebSocket |
| Autoscaling | EKS HPA + KEDA | Escalado basado en métricas Kafka |
| Service Mesh | AWS App Mesh (Envoy) | mTLS, observabilidad entre servicios |

### 8.2 Diagrama de Infraestructura AWS

```mermaid
graph TD
    subgraph Internet
        USERS[Usuarios]
    end

    subgraph AWS_Global["AWS Global"]
        R53[Route 53]
        CF[CloudFront]
        WAF[AWS WAF]
    end

    subgraph VPC["VPC - us-east-1"]
        subgraph Public_Subnet["Subnets Públicas"]
            ALB[Application Load Balancer]
        end

        subgraph Private_Subnet["Subnets Privadas"]
            subgraph EKS_Cluster["Amazon EKS Cluster"]
                AGW_POD[API Gateway Pods]
                SVC_PODS[Microservice Pods]
                SIDECAR[Envoy Sidecars]
            end
            RDS[RDS MySQL Multi-AZ]
            ELASTICACHE[ElastiCache Redis]
            MSK[Amazon MSK Kafka]
            OPENSEARCH[OpenSearch Service]
        end
    end

    subgraph Storage["Almacenamiento"]
        S3[Amazon S3]
        ECR[Amazon ECR]
    end

    subgraph Observability["Observabilidad"]
        CW[CloudWatch]
        XRAY[X-Ray]
    end

    USERS --> R53
    R53 --> CF
    CF --> WAF
    WAF --> ALB
    ALB --> AGW_POD
    AGW_POD --> SVC_PODS
    SVC_PODS --> RDS
    SVC_PODS --> ELASTICACHE
    SVC_PODS --> MSK
    SVC_PODS --> OPENSEARCH
    SVC_PODS --> S3
    SVC_PODS --> CW
    SVC_PODS --> XRAY
```

### 8.3 Autoscaling

- **HPA (Horizontal Pod Autoscaler)**: Escala pods basado en CPU/memoria
- **KEDA**: Escala consumers de Kafka basado en lag del consumer group
- **RDS Read Replicas**: Agregar réplicas de lectura bajo alta carga
- **ElastiCache Cluster Mode**: Sharding automático de Redis


---

## 9. Estrategia de Testing

### 9.1 Testing por Capa

| Capa | Herramienta | Cobertura objetivo |
|---|---|---|
| Unit Tests | JUnit 5 + Mockito | 80% |
| Integration Tests | Spring Boot Test + Testcontainers | Flujos críticos |
| Contract Tests | Spring Cloud Contract | APIs entre servicios |
| Property-Based Tests | jqwik (Java) | Algoritmos de feed/sugerencias |
| E2E Tests | Playwright | Flujos de usuario principales |
| Load Tests | k6 | 1,000 usuarios concurrentes |

**Librería de Property-Based Testing**: jqwik

### 9.2 Propiedades de Corrección

**Feed Generation**:
- Para cualquier usuario válido, el feed nunca contiene posts de usuarios bloqueados
- Para cualquier página `p >= 0`, el feed retorna exactamente `min(size, available)` posts
- Los posts en el feed siempre están ordenados por `createdAt` descendente

**Connection Suggestions**:
- Las sugerencias nunca incluyen al propio usuario
- Las sugerencias nunca incluyen conexiones ya existentes
- El número de sugerencias es siempre `<= limit`

**Auth**:
- Un token expirado siempre retorna 401
- Un refresh token revocado siempre retorna 401
- El mismo email no puede registrarse dos veces

**Outbox Pattern**:
- Todo evento guardado en outbox eventualmente se publica a Kafka (at-least-once)
- No se publican eventos duplicados en condiciones normales

### 9.3 Ejemplo de Property Test (jqwik)

```java
@Property
void feedIsAlwaysOrderedByDateDescending(
    @ForAll @Size(min = 1, max = 50) List<@Positive Long> authorIds,
    @ForAll @IntRange(min = 0, max = 10) int page
) {
    List<PostResponse> feed = feedQueryService.getFeed(TEST_USER_ID, page, 10);
    
    for (int i = 0; i < feed.size() - 1; i++) {
        assertThat(feed.get(i).getCreatedAt())
            .isAfterOrEqualTo(feed.get(i + 1).getCreatedAt());
    }
}

@Property
void suggestionsNeverIncludeExistingConnections(
    @ForAll @Positive Long userId
) {
    Set<Long> existingConnections = connectionRepository
        .findAcceptedConnectionIds(userId);
    List<UserSuggestion> suggestions = userQueryService
        .getSuggestedConnections(userId);
    
    suggestions.forEach(suggestion ->
        assertThat(existingConnections).doesNotContain(suggestion.getUserId())
    );
}
```

---

## 10. Guías Técnicas de Implementación

### 10.1 Configuración de Kafka (application.yml)

```yaml
spring:
  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS}
    producer:
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.springframework.kafka.support.serializer.JsonSerializer
      acks: all
      retries: 3
      properties:
        enable.idempotence: true
    consumer:
      group-id: ${spring.application.name}
      auto-offset-reset: earliest
      key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
      value-deserializer: org.springframework.kafka.support.serializer.JsonDeserializer
      properties:
        spring.json.trusted.packages: "com.linkedinclone.*"
```

### 10.2 Configuración de Resilience4j

```yaml
resilience4j:
  circuitbreaker:
    instances:
      postService:
        slidingWindowSize: 10
        failureRateThreshold: 50
        waitDurationInOpenState: 10s
        permittedNumberOfCallsInHalfOpenState: 3
  retry:
    instances:
      postService:
        maxAttempts: 3
        waitDuration: 500ms
        exponentialBackoffMultiplier: 2
  bulkhead:
    instances:
      postService:
        maxConcurrentCalls: 20
        maxWaitDuration: 100ms
```

### 10.3 Configuración de Redis (Caché)

```java
@Configuration
@EnableCaching
public class RedisConfig {

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory factory) {
        RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofMinutes(5))
            .serializeValuesWith(
                RedisSerializationContext.SerializationPair
                    .fromSerializer(new GenericJackson2JsonRedisSerializer())
            );
        return RedisCacheManager.builder(factory)
            .cacheDefaults(config)
            .withCacheConfiguration("profiles", config.entryTtl(Duration.ofMinutes(30)))
            .withCacheConfiguration("feed", config.entryTtl(Duration.ofMinutes(5)))
            .build();
    }
}
```

### 10.4 API Gateway: Configuración de Rutas

```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: auth-service
          uri: lb://auth-service
          predicates:
            - Path=/auth/**
          filters:
            - name: RequestRateLimiter
              args:
                redis-rate-limiter.replenishRate: 5
                redis-rate-limiter.burstCapacity: 10

        - id: user-service
          uri: lb://user-service
          predicates:
            - Path=/users/**
          filters:
            - AuthenticationFilter
            - name: CircuitBreaker
              args:
                name: userService
                fallbackUri: forward:/fallback/users

        - id: post-service
          uri: lb://post-service
          predicates:
            - Path=/posts/**, /feed/**
          filters:
            - AuthenticationFilter
```

### 10.5 Debezium CDC para Outbox Pattern

```json
{
  "name": "post-service-outbox-connector",
  "config": {
    "connector.class": "io.debezium.connector.mysql.MySqlConnector",
    "database.hostname": "${DB_HOST}",
    "database.port": "3306",
    "database.user": "${DB_USER}",
    "database.password": "${DB_PASSWORD}",
    "database.server.name": "post-service",
    "table.include.list": "posts_db.outbox_events",
    "transforms": "outbox",
    "transforms.outbox.type": "io.debezium.transforms.outbox.EventRouter",
    "transforms.outbox.table.field.event.type": "event_type",
    "transforms.outbox.table.field.event.key": "aggregate_id",
    "transforms.outbox.route.by.field": "aggregate_type"
  }
}
```

---

## 11. Flujos de Proceso Principales

### 11.1 Flujo de Registro y Onboarding

```mermaid
flowchart TD
    A[Usuario accede a /register] --> B{¿OAuth2 o Email?}
    B -->|Email| C[Formulario de registro]
    B -->|Google/GitHub| D[Redirect OAuth2]
    C --> E[POST /auth/register]
    D --> F[Callback OAuth2]
    E --> G[Validar datos]
    F --> G
    G --> H{¿Email ya existe?}
    H -->|Sí| I[Error: Email duplicado]
    H -->|No| J[Crear cuenta en auth_db]
    J --> K[Publicar user.registered a Kafka]
    K --> L[User Service crea perfil]
    K --> M[Notification Service: email bienvenida]
    L --> N[Retornar JWT + refreshToken]
    N --> O[Frontend: redirigir a /onboarding]
    O --> P[Completar perfil: foto, headline, skills]
    P --> Q[PUT /users/{id}]
    Q --> R[Publicar user.profile.updated a Kafka]
    R --> S[Search Service: indexar usuario]
```

### 11.2 Flujo de Publicación de Post

```mermaid
flowchart TD
    A[Usuario crea post en UI] --> B{¿Tiene media?}
    B -->|Sí| C[POST /media/presigned-url]
    C --> D[Upload directo a S3]
    D --> E[POST /media/confirm]
    E --> F[POST /posts con mediaUrls]
    B -->|No| F
    F --> G[PostCommandService.createPost]
    G --> H[Guardar en posts_write DB]
    H --> I[Guardar en outbox_events]
    I --> J[Debezium CDC detecta cambio]
    J --> K[Publicar post.created a Kafka]
    K --> L[Feed Service: invalidar caché de seguidores]
    K --> M[Search Service: indexar post]
    K --> N[Notification Service: notificar menciones]
```

---

## 12. Consideraciones de Rendimiento

### 12.1 Estrategia de Caché

| Dato | TTL | Estrategia |
|---|---|---|
| Perfil de usuario | 30 min | Cache-aside |
| Feed de usuario | 5 min | Write-through al crear post |
| Sugerencias de conexión | 1 hora | Cache-aside |
| Resultados de búsqueda | 2 min | Cache-aside |
| Conteo de reacciones | 1 min | Write-through |
| Token JWT blacklist | Hasta expiración | Write-on-logout |

### 12.2 Optimizaciones de Base de Datos

- Índices en columnas de búsqueda frecuente: `user_id`, `created_at`, `status`
- Paginación con cursor (keyset pagination) en lugar de OFFSET para feeds grandes
- Read replicas para queries de lectura intensiva (feed, búsqueda)
- Particionamiento de tabla `messages` por `conversation_id`
- Soft delete en posts y mensajes (columna `deleted_at`)

### 12.3 Estimaciones de Carga (~1,000 usuarios/día)

- Requests/segundo pico: ~50 RPS
- Posts creados/día: ~500
- Mensajes enviados/día: ~2,000
- Búsquedas/día: ~1,500
- Instancias EKS por servicio: 2 pods (mínimo), HPA hasta 5

---

## 13. Dependencias del Proyecto

### Backend
- Spring Boot 3.x + Java 21
- Spring Cloud Gateway
- Spring Security + OAuth2 Resource Server
- Spring Data JPA + MySQL Connector
- Spring Kafka
- Spring Data Redis
- Resilience4j
- Debezium (CDC)
- MapStruct (mapeo de DTOs)
- Lombok
- jqwik (property-based testing)
- Testcontainers

### Frontend
- React 18 + TypeScript
- Redux Toolkit + RTK Query
- React Router v6
- i18next + react-i18next
- Axios
- Tailwind CSS
- Lucide React (iconos)
- Playwright (E2E)
- Vitest (unit tests)

### Infraestructura
- Terraform (IaC)
- Helm (charts Kubernetes)
- Docker + Docker Compose
- GitHub Actions (CI/CD)

---

## 14. Observabilidad y Monitoreo

### 14.1 Distributed Tracing con OpenTelemetry

OpenTelemetry provee tracing vendor-neutral que funciona tanto en local como en AWS X-Ray, Jaeger o Zipkin sin cambiar el código.

```java
// Dependencia en cada microservicio
// build.gradle
implementation 'io.opentelemetry.instrumentation:opentelemetry-spring-boot-starter:2.x'

// application.yml
otel:
  exporter:
    otlp:
      endpoint: ${OTEL_COLLECTOR_ENDPOINT:http://otel-collector:4317}
  service:
    name: ${spring.application.name}
  traces:
    sampler: parentbased_traceid_ratio
    sampler.arg: "0.1"   # 10% sampling en producción
```

Cada request genera un `traceId` propagado via headers HTTP (`traceparent`) y Kafka headers, permitiendo correlacionar logs de todos los servicios involucrados en una operación.

### 14.2 Centralización de Logs (ELK / OpenSearch)

```
Fluent Bit (DaemonSet en EKS)
  → recolecta logs de todos los pods
  → enriquece con metadata (pod, namespace, service)
  → envía a Amazon OpenSearch (índice separado de búsqueda de negocio)

Formato de log estructurado (JSON):
{
  "timestamp": "2026-03-13T10:00:00Z",
  "level": "ERROR",
  "service": "post-service",
  "traceId": "abc123",
  "spanId": "def456",
  "userId": "789",
  "message": "Failed to publish post event",
  "exception": "..."
}
```

Configuración de Logback para JSON estructurado:
```xml
<!-- logback-spring.xml -->
<appender name="JSON" class="ch.qos.logback.core.ConsoleAppender">
  <encoder class="net.logstash.logback.encoder.LogstashEncoder">
    <includeMdcKeyName>traceId</includeMdcKeyName>
    <includeMdcKeyName>spanId</includeMdcKeyName>
    <includeMdcKeyName>userId</includeMdcKeyName>
  </encoder>
</appender>
```

### 14.3 Health Checks y Kubernetes Probes

```yaml
# application.yml - Spring Boot Actuator
management:
  endpoints:
    web:
      exposure:
        include: health,metrics,info,prometheus
  endpoint:
    health:
      show-details: always
      probes:
        enabled: true
  health:
    livenessState:
      enabled: true
    readinessState:
      enabled: true
```

```yaml
# k8s/deployment.yaml - Probes
livenessProbe:
  httpGet:
    path: /actuator/health/liveness
    port: 8080
  initialDelaySeconds: 30
  periodSeconds: 10
  failureThreshold: 3

readinessProbe:
  httpGet:
    path: /actuator/health/readiness
    port: 8080
  initialDelaySeconds: 20
  periodSeconds: 5
  failureThreshold: 3
```

### 14.4 Alertas CloudWatch

| Métrica | Umbral | Acción |
|---|---|---|
| Error rate por servicio | > 5% en 5 min | Alerta SNS → Slack/PagerDuty |
| Latencia p99 API Gateway | > 2s | Alerta + auto-scaling trigger |
| Kafka consumer lag | > 10,000 mensajes | Alerta + KEDA escala consumers |
| RDS CPU | > 80% por 10 min | Alerta + considerar read replica |
| ElastiCache memory | > 85% | Alerta + eviction policy review |
| EKS pod restarts | > 3 en 10 min | Alerta crítica |

---

## 15. Resiliencia Adicional

### 15.1 Dead Letter Queue (DLQ) en Kafka

Mensajes que fallan repetidamente se envían a un topic DLQ para análisis y reprocesamiento manual sin bloquear el consumer principal.

```java
// KafkaConfig.java
@Bean
public DefaultErrorHandler errorHandler(KafkaTemplate<String, Object> kafkaTemplate) {
    DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
        kafkaTemplate,
        (record, ex) -> new TopicPartition(record.topic() + ".DLQ", record.partition())
    );
    
    ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(3);
    backOff.setInitialInterval(1000L);
    backOff.setMultiplier(2.0);
    
    return new DefaultErrorHandler(recoverer, backOff);
}
```

Topics DLQ creados automáticamente:
- `post.created.DLQ`
- `message.sent.DLQ`
- `user.connection.requested.DLQ`
- `job.application.submitted.DLQ`

### 15.2 Idempotency Keys

Para endpoints críticos que pueden recibir reintentos del cliente:

```java
// IdempotencyFilter.java (Spring Cloud Gateway filter)
@Component
public class IdempotencyFilter implements GatewayFilter {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String idempotencyKey = exchange.getRequest().getHeaders()
            .getFirst("Idempotency-Key");
        
        if (idempotencyKey == null) return chain.filter(exchange);
        
        String cacheKey = "idempotency:" + idempotencyKey;
        String cached = redisTemplate.opsForValue().get(cacheKey);
        
        if (cached != null) {
            // Retornar respuesta cacheada sin re-procesar
            return writeCachedResponse(exchange, cached);
        }
        
        return chain.filter(exchange).doOnSuccess(v -> {
            // Cachear respuesta por 24 horas
            redisTemplate.opsForValue().set(cacheKey, 
                serializeResponse(exchange.getResponse()), Duration.ofHours(24));
        });
    }
}
```

Endpoints que requieren `Idempotency-Key` header:
- `POST /posts`
- `POST /jobs/{jobId}/apply`
- `POST /users/{userId}/connections/{targetId}`
- `POST /conversations/{id}/messages`

### 15.3 Graceful Shutdown

```yaml
# application.yml
server:
  shutdown: graceful

spring:
  lifecycle:
    timeout-per-shutdown-phase: 30s
```

```yaml
# k8s/deployment.yaml
spec:
  template:
    spec:
      terminationGracePeriodSeconds: 60
      containers:
        - name: service
          lifecycle:
            preStop:
              exec:
                command: ["/bin/sh", "-c", "sleep 10"]
```

El `sleep 10` en preStop da tiempo al load balancer para dejar de enviar tráfico antes de que el pod empiece a cerrarse.

### 15.4 Estrategia de Compensación en Sagas (Saga Fallida)

```mermaid
flowchart TD
    A[ConnectionRequestedEvent] --> B[Notification Service: OK]
    A --> C[Search Service: FALLA]
    C --> D{¿Reintentos agotados?}
    D -->|No| E[Retry con backoff]
    E --> C
    D -->|Sí| F[Publicar ConnectionSagaFailedEvent]
    F --> G[User Service: revertir estado conexión a FAILED]
    F --> H[Notification Service: enviar notificación de error]
    F --> I[Guardar en saga_failures table]
    I --> J[Alerta a equipo de operaciones]
```

```sql
CREATE TABLE saga_failures (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    saga_type       VARCHAR(100) NOT NULL,
    correlation_id  VARCHAR(255) NOT NULL,
    failed_step     VARCHAR(100) NOT NULL,
    payload         JSON NOT NULL,
    error_message   TEXT,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    resolved        BOOLEAN DEFAULT FALSE,
    resolved_at     TIMESTAMP
);
```

---

## 16. Seguridad Adicional

### 16.1 CSRF Protection en Frontend

```typescript
// api.ts - Axios con CSRF token
const api = axios.create({ baseURL: API_URL, withCredentials: true });

api.interceptors.request.use((config) => {
  if (['post', 'put', 'delete', 'patch'].includes(config.method || '')) {
    const csrfToken = document.cookie
      .split('; ')
      .find(row => row.startsWith('XSRF-TOKEN='))
      ?.split('=')[1];
    if (csrfToken) config.headers['X-XSRF-TOKEN'] = csrfToken;
  }
  return config;
});
```

```java
// SecurityConfig.java en API Gateway
http.csrf(csrf -> csrf
    .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
    .ignoringRequestMatchers("/auth/login", "/auth/register", "/auth/oauth2/**")
);
```

### 16.2 Content Security Policy (CSP)

```java
// SecurityHeadersFilter.java en API Gateway
@Component
public class SecurityHeadersFilter implements GlobalFilter {
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return chain.filter(exchange).then(Mono.fromRunnable(() -> {
            exchange.getResponse().getHeaders().add(
                "Content-Security-Policy",
                "default-src 'self'; " +
                "script-src 'self' 'unsafe-inline'; " +
                "style-src 'self' 'unsafe-inline'; " +
                "img-src 'self' data: https://*.cloudfront.net; " +
                "connect-src 'self' wss://*.linkedinclone.com"
            );
            exchange.getResponse().getHeaders().add("X-Frame-Options", "DENY");
            exchange.getResponse().getHeaders().add("X-Content-Type-Options", "nosniff");
            exchange.getResponse().getHeaders().add(
                "Strict-Transport-Security", "max-age=31536000; includeSubDomains"
            );
        }));
    }
}
```

### 16.3 Validación y Escaneo de Media Uploads

```java
// MediaValidationService.java
@Service
public class MediaValidationService {

    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
        "image/jpeg", "image/png", "image/webp", "image/gif",
        "video/mp4", "video/webm",
        "application/pdf"  // para CVs
    );

    private static final long MAX_IMAGE_SIZE = 10 * 1024 * 1024;  // 10MB
    private static final long MAX_VIDEO_SIZE = 100 * 1024 * 1024; // 100MB

    public void validate(MultipartFile file) {
        // Validar MIME real con Apache Tika (no solo extensión)
        String detectedMime = tika.detect(file.getInputStream());
        if (!ALLOWED_MIME_TYPES.contains(detectedMime)) {
            throw new InvalidMediaTypeException("Tipo de archivo no permitido: " + detectedMime);
        }

        // Validar tamaño
        long maxSize = detectedMime.startsWith("video/") ? MAX_VIDEO_SIZE : MAX_IMAGE_SIZE;
        if (file.getSize() > maxSize) {
            throw new FileTooLargeException("Archivo excede el tamaño máximo permitido");
        }
    }
}
```

Integración con AWS para escaneo de malware:
- **AWS Lambda** se dispara en evento `s3:ObjectCreated` 
- Ejecuta escaneo con ClamAV o llama a **Amazon GuardDuty Malware Protection**
- Si detecta malware: elimina el objeto S3 y publica `media.malware.detected` a Kafka
- Media Service marca el archivo como `QUARANTINED` y notifica al usuario

### 16.4 Audit Log Inmutable

```sql
CREATE TABLE audit_log (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id         BIGINT,
    action          VARCHAR(100) NOT NULL,  -- LOGIN, LOGOUT, PASSWORD_CHANGE, ACCOUNT_DELETE, etc.
    resource_type   VARCHAR(100),
    resource_id     BIGINT,
    ip_address      VARCHAR(45),
    user_agent      VARCHAR(512),
    result          ENUM('SUCCESS', 'FAILURE') NOT NULL,
    metadata        JSON,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- Sin UPDATE ni DELETE permitidos (enforced a nivel de aplicación y permisos DB)
-- Retención: 2 años (GDPR compliance)
```

```java
// AuditLogService.java
@Service
public class AuditLogService {
    public void log(Long userId, String action, String resourceType,
                    Long resourceId, String result, HttpServletRequest request) {
        AuditLog entry = AuditLog.builder()
            .userId(userId)
            .action(action)
            .resourceType(resourceType)
            .resourceId(resourceId)
            .ipAddress(getClientIp(request))
            .userAgent(request.getHeader("User-Agent"))
            .result(result)
            .build();
        auditLogRepository.save(entry);
    }
}
```

---

## 17. Gestión de Datos y Compliance

### 17.1 Política de Retención de Datos (GDPR/CCPA)

| Tipo de dato | Retención activa | Retención post-eliminación | Acción |
|---|---|---|---|
| Perfil de usuario | Mientras cuenta activa | 30 días | Anonimizar → eliminar |
| Posts y comentarios | Mientras cuenta activa | 30 días | Soft delete → purge |
| Mensajes | Mientras cuenta activa | 30 días | Soft delete → purge |
| Audit logs | Siempre | 2 años post-eliminación | Retener (compliance) |
| Datos de pago | N/A | 7 años | Retener (fiscal) |

```java
// DataRetentionScheduler.java
@Component
public class DataRetentionScheduler {

    // Ejecutar diariamente a las 2 AM
    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public void purgeExpiredData() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(30);
        
        // Purgar usuarios eliminados hace más de 30 días
        List<Long> expiredUserIds = userRepository
            .findDeletedBefore(cutoff);
        
        expiredUserIds.forEach(userId -> {
            postRepository.permanentlyDeleteByUserId(userId);
            messageRepository.permanentlyDeleteByUserId(userId);
            userRepository.anonymize(userId);  // Reemplaza PII con datos genéricos
            kafkaTemplate.send("user.data.purged", userId.toString());
        });
    }
}
```

### 17.2 Database Migrations con Flyway

```
backend/{service}/src/main/resources/db/migration/
├── V1__create_initial_schema.sql
├── V2__add_user_skills_table.sql
├── V3__add_soft_delete_columns.sql
└── V4__add_audit_log_table.sql
```

```yaml
# application.yml
spring:
  flyway:
    enabled: true
    locations: classpath:db/migration
    baseline-on-migrate: true
    validate-on-migrate: true
    out-of-order: false
```

Reglas de migración:
- Nunca modificar migraciones ya aplicadas en producción
- Migraciones deben ser backward-compatible (no eliminar columnas en el mismo deploy)
- Usar migraciones en 2 fases para cambios destructivos: añadir nueva columna → migrar datos → eliminar columna vieja

---

## 18. DevOps y CI/CD Avanzado

### 18.1 Pipeline CI/CD

```mermaid
flowchart LR
    A[Git Push] --> B[GitHub Actions: CI]
    B --> C[Build + Unit Tests]
    C --> D[Integration Tests con Testcontainers]
    D --> E[Property-Based Tests jqwik]
    E --> F[Docker Build]
    F --> G[Trivy: Vulnerability Scan]
    G --> H{¿Vulnerabilidades críticas?}
    H -->|Sí| I[Falla el pipeline]
    H -->|No| J[Push a Amazon ECR]
    J --> K[Deploy a EKS Staging]
    K --> L[Smoke Tests automáticos]
    L --> M{¿Smoke tests OK?}
    M -->|No| N[Rollback automático]
    M -->|Sí| O[Deploy a EKS Producción - Canary 10%]
    O --> P[Monitorear métricas 15 min]
    P --> Q{¿Métricas OK?}
    Q -->|No| R[Rollback Canary]
    Q -->|Sí| S[Promover a 100%]
```

### 18.2 Canary Deployment con Argo Rollouts

```yaml
# k8s/rollout.yaml
apiVersion: argoproj.io/v1alpha1
kind: Rollout
metadata:
  name: post-service
spec:
  replicas: 4
  strategy:
    canary:
      steps:
        - setWeight: 10    # 10% del tráfico a nueva versión
        - pause: {duration: 5m}
        - analysis:
            templates:
              - templateName: error-rate-check
        - setWeight: 50
        - pause: {duration: 5m}
        - setWeight: 100
      canaryMetadata:
        labels:
          deployment: canary
      stableMetadata:
        labels:
          deployment: stable
```

### 18.3 Secrets Rotation con External Secrets Operator

```yaml
# k8s/external-secret.yaml
apiVersion: external-secrets.io/v1beta1
kind: ExternalSecret
metadata:
  name: post-service-secrets
spec:
  refreshInterval: 1h
  secretStoreRef:
    name: aws-secrets-manager
    kind: ClusterSecretStore
  target:
    name: post-service-secrets
    creationPolicy: Owner
  data:
    - secretKey: DB_PASSWORD
      remoteRef:
        key: linkedin-clone/post-service/db
        property: password
    - secretKey: KAFKA_PASSWORD
      remoteRef:
        key: linkedin-clone/kafka
        property: password
```

### 18.4 Vulnerability Scanning con Trivy

```yaml
# .github/workflows/ci.yml (fragmento)
- name: Scan Docker image
  uses: aquasecurity/trivy-action@master
  with:
    image-ref: ${{ env.ECR_REGISTRY }}/${{ env.SERVICE_NAME }}:${{ github.sha }}
    format: sarif
    output: trivy-results.sarif
    severity: CRITICAL,HIGH
    exit-code: 1   # Falla el pipeline si hay vulnerabilidades CRITICAL o HIGH
```

---

## 19. Frontend: Mejoras de Robustez

### 19.1 Error Boundaries

```typescript
// components/common/ErrorBoundary.tsx
interface State { hasError: boolean; error?: Error }

export class ErrorBoundary extends React.Component<
  React.PropsWithChildren<{ fallback?: React.ReactNode }>, State
> {
  state: State = { hasError: false };

  static getDerivedStateFromError(error: Error): State {
    return { hasError: true, error };
  }

  componentDidCatch(error: Error, info: React.ErrorInfo) {
    // Enviar a servicio de monitoreo (ej: Sentry)
    console.error('ErrorBoundary caught:', error, info);
  }

  render() {
    if (this.state.hasError) {
      return this.props.fallback ?? (
        <div className="flex flex-col items-center p-8 text-gray-500">
          <p>Algo salió mal. Por favor recarga la página.</p>
          <button onClick={() => this.setState({ hasError: false })}
            className="mt-4 px-4 py-2 bg-blue-600 text-white rounded">
            Reintentar
          </button>
        </div>
      );
    }
    return this.props.children;
  }
}

// Uso en App.tsx
<ErrorBoundary fallback={<FeedErrorFallback />}>
  <FeedPage />
</ErrorBoundary>
```

### 19.2 Code Splitting y Lazy Loading

```typescript
// App.tsx - Lazy loading de rutas
const HomePage      = React.lazy(() => import('./pages/HomePage'));
const ProfilePage   = React.lazy(() => import('./pages/ProfilePage'));
const MessagingPage = React.lazy(() => import('./pages/MessagingPage'));
const JobsPage      = React.lazy(() => import('./pages/JobsPage'));

function App() {
  return (
    <Suspense fallback={<PageLoadingSpinner />}>
      <Routes>
        <Route path="/"          element={<HomePage />} />
        <Route path="/in/:id"    element={<ProfilePage />} />
        <Route path="/messaging" element={<MessagingPage />} />
        <Route path="/jobs"      element={<JobsPage />} />
      </Routes>
    </Suspense>
  );
}
```

### 19.3 Optimistic UI Updates

```typescript
// store/feedSlice.ts - Optimistic reaction
export const addReaction = createAsyncThunk(
  'feed/addReaction',
  async ({ postId, type }: ReactionPayload, { dispatch, rejectWithValue }) => {
    // 1. Actualizar UI inmediatamente (optimistic)
    dispatch(feedSlice.actions.optimisticReaction({ postId, type }));
    
    try {
      // 2. Llamar al API
      await postService.addReaction(postId, type);
    } catch (error) {
      // 3. Revertir si falla
      dispatch(feedSlice.actions.revertReaction({ postId, type }));
      return rejectWithValue(error);
    }
  }
);
```

### 19.4 PWA (Progressive Web App)

```typescript
// vite.config.ts
import { VitePWA } from 'vite-plugin-pwa';

export default defineConfig({
  plugins: [
    VitePWA({
      registerType: 'autoUpdate',
      workbox: {
        globPatterns: ['**/*.{js,css,html,ico,png,svg}'],
        runtimeCaching: [
          {
            urlPattern: /^https:\/\/api\.linkedinclone\.com\/users\/.*/,
            handler: 'StaleWhileRevalidate',
            options: { cacheName: 'user-profiles', expiration: { maxAgeSeconds: 300 } }
          }
        ]
      },
      manifest: {
        name: 'LinkedIn Clone',
        short_name: 'LI Clone',
        theme_color: '#0077B5',
        icons: [{ src: '/icon-192.png', sizes: '192x192', type: 'image/png' }]
      }
    })
  ]
});
```

---

## 20. Analytics y Feature Flags

### 20.1 Analytics con AWS Kinesis

Captura eventos de comportamiento sin impactar los microservicios de negocio:

```typescript
// services/analyticsService.ts
const analyticsClient = new KinesisClient({ region: 'us-east-1' });

export async function trackEvent(event: AnalyticsEvent) {
  await analyticsClient.send(new PutRecordCommand({
    StreamName: 'linkedin-clone-analytics',
    PartitionKey: event.userId,
    Data: Buffer.from(JSON.stringify({
      ...event,
      timestamp: new Date().toISOString(),
      sessionId: getSessionId()
    }))
  }));
}

// Uso en componentes
trackEvent({ type: 'POST_VIEWED', userId, postId, source: 'feed' });
trackEvent({ type: 'JOB_CLICKED', userId, jobId, position: 3 });
trackEvent({ type: 'PROFILE_VISITED', userId, targetUserId });
```

Pipeline de analytics:
```
React → Kinesis Data Streams → Kinesis Firehose → S3 → AWS Glue → Amazon Athena
```

### 20.2 Feature Flags con AWS AppConfig

```java
// FeatureFlagService.java
@Service
public class FeatureFlagService {

    private final AppConfigDataClient appConfigClient;

    public boolean isEnabled(String featureName) {
        try {
            GetLatestConfigurationResponse response = appConfigClient
                .getLatestConfiguration(GetLatestConfigurationRequest.builder()
                    .configuration("linkedin-clone/production/features")
                    .build());
            
            JsonNode flags = objectMapper.readTree(response.configuration().asUtf8String());
            return flags.path(featureName).asBoolean(false);
        } catch (Exception e) {
            log.warn("Error fetching feature flag {}, defaulting to false", featureName);
            return false;
        }
    }
}

// Uso en controladores
if (featureFlagService.isEnabled("video-posts")) {
    // Lógica de posts con video
}
```

Flags iniciales sugeridos:
- `video-posts`: Habilitar subida de videos en posts
- `ai-job-recommendations`: Recomendaciones de empleo con ML
- `premium-accounts`: Funcionalidades premium
- `new-feed-algorithm`: Nuevo algoritmo de feed

---

## 21. Backup y Disaster Recovery

### 21.1 Estrategia de Backup

| Componente | Frecuencia | Retención | Herramienta |
|---|---|---|---|
| RDS MySQL | Automático cada hora | 7 días | RDS Automated Backups |
| RDS MySQL | Snapshot diario | 30 días | RDS Snapshots |
| ElastiCache Redis | Snapshot diario | 7 días | ElastiCache Backup |
| S3 (media) | Continuo | Indefinido | S3 Versioning + Replication |
| OpenSearch | Snapshot diario | 14 días | OpenSearch Snapshots → S3 |
| Kafka (MSK) | Retención de mensajes | 7 días | MSK retention config |

### 21.2 RTO y RPO

| Escenario | RTO (Recovery Time) | RPO (Recovery Point) |
|---|---|---|
| Pod crash | < 30 segundos | 0 (stateless) |
| Falla de AZ | < 2 minutos | 0 (Multi-AZ) |
| Corrupción de DB | < 1 hora | < 1 hora (backups horarios) |
| Falla de región completa | < 4 horas | < 24 horas |

### 21.3 Runbook de Disaster Recovery

```
1. FALLA DE BASE DE DATOS:
   a. RDS Multi-AZ hace failover automático (~60 segundos)
   b. Si failover falla: restaurar desde último snapshot
      aws rds restore-db-instance-from-db-snapshot \
        --db-instance-identifier linkedin-clone-restored \
        --db-snapshot-identifier <snapshot-id>
   c. Actualizar secret en Secrets Manager con nuevo endpoint
   d. External Secrets Operator actualiza pods automáticamente

2. FALLA DE KAFKA (MSK):
   a. MSK Multi-AZ hace failover automático
   b. Verificar consumer lag post-failover
   c. Si hay mensajes perdidos: replay desde DLQ

3. FALLA DE REGIÓN:
   a. Activar Route 53 health check failover a región secundaria
   b. Restaurar RDS desde cross-region snapshot
   c. Redirigir MSK a cluster secundario
   d. Notificar a usuarios via página de status
```

---

## 22. Actualizaciones al Listado de Dependencias

### Backend (adiciones)
- OpenTelemetry Java Agent (`opentelemetry-javaagent`)
- Logstash Logback Encoder (`logstash-logback-encoder`)
- Apache Tika (`tika-core`) — detección de MIME types
- Flyway Core (`flyway-core`)
- AWS SDK v2 (`software.amazon.awssdk:kinesis`, `appconfig`)
- External Secrets Operator (Helm chart)
- Argo Rollouts (Helm chart)

### Frontend (adiciones)
- `vite-plugin-pwa` — Service Worker y PWA
- `@aws-sdk/client-kinesis` — Analytics
- `react-error-boundary` — Error Boundaries simplificados

### Infraestructura (adiciones)
- Fluent Bit (DaemonSet Helm chart) — centralización de logs
- Trivy (GitHub Actions) — vulnerability scanning
- Argo Rollouts — canary deployments
- External Secrets Operator — gestión de secrets en K8s
- OpenTelemetry Collector (Helm chart) — agregación de trazas


---

## 23. Propiedades de Corrección

*Una propiedad es una característica o comportamiento que debe mantenerse verdadero en todas las ejecuciones válidas del sistema — esencialmente, una declaración formal sobre lo que el sistema debe hacer. Las propiedades sirven como puente entre las especificaciones legibles por humanos y las garantías de corrección verificables por máquinas.*

### Propiedad 1: El mismo email no puede registrarse dos veces

*Para cualquier* email ya registrado en el sistema, intentar registrarlo nuevamente debe resultar en un error HTTP 409, y el número de cuentas con ese email debe permanecer en 1.

**Valida: Requisito 1.2**

---

### Propiedad 2: Token expirado siempre retorna 401

*Para cualquier* JWT cuya fecha de expiración sea anterior al momento actual, presentarlo al API_Gateway debe resultar en HTTP 401, independientemente del contenido del token.

**Valida: Requisito 1.9**

---

### Propiedad 3: Refresh token revocado siempre retorna 401

*Para cualquier* Refresh_Token que haya sido revocado mediante logout, intentar usarlo para obtener un nuevo JWT debe resultar en HTTP 401.

**Valida: Requisito 1.7**

---

### Propiedad 4: Round-trip de perfil de usuario

*Para cualquier* conjunto de datos de perfil válidos, actualizar el perfil de un usuario y luego obtenerlo debe retornar exactamente los mismos datos actualizados.

**Valida: Requisito 2.2**

---

### Propiedad 5: Sugerencias de conexión no incluyen al propio usuario ni conexiones existentes

*Para cualquier* usuario con cualquier conjunto de conexiones existentes, la lista de sugerencias retornada por el Suggestion_Algorithm nunca debe contener al propio usuario ni a ninguno de sus conexiones actuales.

**Valida: Requisitos 2.6, 2.7**

---

### Propiedad 6: Sugerencias ordenadas por conexiones en común

*Para cualquier* usuario, la lista de sugerencias de conexión debe estar ordenada de forma descendente por el número de conexiones en común, de modo que para cualquier par de sugerencias adyacentes `s[i]` y `s[i+1]`, se cumpla `mutualCount(s[i]) >= mutualCount(s[i+1])`.

**Valida: Requisito 2.6**

---

### Propiedad 7: Feed siempre ordenado por fecha descendente

*Para cualquier* usuario válido y cualquier página `p >= 0`, todos los posts retornados por el Feed_Algorithm deben estar ordenados de forma que para cualquier par adyacente `post[i]` y `post[i+1]`, se cumpla `post[i].createdAt >= post[i+1].createdAt`.

**Valida: Requisito 3.5**

---

### Propiedad 8: Feed nunca contiene posts de usuarios bloqueados

*Para cualquier* usuario que haya bloqueado a otro usuario, ningún post del usuario bloqueado debe aparecer en el feed del usuario bloqueador, independientemente de la página solicitada.

**Valida: Requisito 3.7**

---

### Propiedad 9: Feed retorna exactamente min(size, disponibles) posts

*Para cualquier* solicitud de feed con parámetro `size` entre 1 y 50, el número de posts retornados debe ser exactamente `min(size, postsDisponibles)`.

**Valida: Requisito 3.6**

---

### Propiedad 10: Un usuario tiene como máximo una reacción por publicación

*Para cualquier* usuario y publicación, el número de reacciones del usuario en esa publicación debe ser siempre 0 o 1. Intentar agregar una segunda reacción debe resultar en HTTP 409 sin modificar el estado existente.

**Valida: Requisito 3.10**

---

### Propiedad 11: Solo participantes de conversación pueden acceder a mensajes

*Para cualquier* conversación y cualquier usuario que no sea participante de ella, intentar leer o enviar mensajes en esa conversación debe resultar en HTTP 403.

**Valida: Requisito 4.3**

---

### Propiedad 12: Notificaciones respetan preferencias del usuario

*Para cualquier* usuario con un tipo de notificación deshabilitado en sus preferencias, ningún evento de ese tipo debe generar una notificación para ese usuario, independientemente del volumen de eventos procesados.

**Valida: Requisito 5.7**

---

### Propiedad 13: Un usuario no puede aplicar dos veces a la misma oferta

*Para cualquier* usuario y oferta de empleo, el número de aplicaciones del usuario a esa oferta debe ser siempre 0 o 1. Intentar aplicar una segunda vez debe resultar en HTTP 409 sin crear un registro duplicado.

**Valida: Requisito 6.3**

---

### Propiedad 14: Filtros de búsqueda son inclusivos y correctos

*Para cualquier* búsqueda con filtros aplicados (habilidades, ubicación, modalidad remota, industria), todos los resultados retornados deben cumplir simultáneamente todos los filtros especificados. No debe existir ningún resultado en la respuesta que viole alguno de los filtros.

**Valida: Requisito 7.2**

---

### Propiedad 15: Validación de tipo MIME rechaza archivos no permitidos

*Para cualquier* archivo cuyo tipo MIME real (detectado por Apache Tika) no esté en la lista de tipos permitidos, la solicitud de subida debe ser rechazada con HTTP 422, independientemente de la extensión del archivo.

**Valida: Requisito 9.3**

---

### Propiedad 16: Validación de tamaño rechaza archivos que exceden el límite

*Para cualquier* archivo de imagen que exceda 10 MB o video que exceda 100 MB, la solicitud de subida debe ser rechazada con HTTP 422.

**Valida: Requisito 9.4**

---

### Propiedad 17: Outbox garantiza publicación eventual at-least-once

*Para cualquier* Outbox_Event guardado en la tabla outbox dentro de una transacción exitosa de base de datos, el evento debe eventualmente aparecer publicado en el topic Kafka correspondiente, incluso ante reinicios del servicio o fallos transitorios.

**Valida: Requisitos 3.12, 6.7, 10.6**

---

### Propiedad 18: Idempotencia de requests con Idempotency-Key

*Para cualquier* par de requests con el mismo Idempotency_Key, el segundo request debe retornar exactamente la misma respuesta que el primero sin crear recursos duplicados ni ejecutar efectos secundarios adicionales.

**Valida: Requisito 10.8**

---

### Propiedad 19: Rate limiting bloquea solicitudes excedentes

*Para cualquier* usuario o IP que envíe más solicitudes que el límite configurado en una ventana de tiempo, todas las solicitudes excedentes deben recibir HTTP 429, mientras que las solicitudes dentro del límite deben procesarse normalmente.

**Valida: Requisitos 1.10, 10.2, 10.3**

---

### Propiedad 20: Internacionalización cubre todos los textos de la UI

*Para cualquier* clave de traducción utilizada en los componentes React, debe existir una entrada correspondiente tanto en `es.json` como en `en.json`. No debe existir ninguna clave sin traducción en ninguno de los dos idiomas soportados.

**Valida: Requisito 12.3**

---

### Propiedad 21: Cambio de idioma persiste entre sesiones

*Para cualquier* idioma seleccionado por el usuario, al recargar la aplicación o iniciar una nueva sesión, el i18n_Module debe cargar el mismo idioma que fue persistido en `localStorage`.

**Valida: Requisito 12.2**

---

### Propiedad 22: Audit log es inmutable

*Para cualquier* registro en la tabla `audit_log`, no debe ser posible modificar ni eliminar ese registro a través de ninguna operación de la aplicación ni mediante los permisos de base de datos configurados.

**Valida: Requisito 13.3**

---

### Propiedad 23: Feature flag deshabilitado oculta funcionalidad

*Para cualquier* feature flag en estado deshabilitado, ninguna solicitud de ningún usuario debe poder acceder ni ejecutar la funcionalidad controlada por ese flag.

**Valida: Requisito 14.2**
