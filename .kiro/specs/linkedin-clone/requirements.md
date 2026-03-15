# Documento de Requisitos: LinkedIn Clone

## Introducción

Este documento define los requisitos formales del sistema LinkedIn Clone, derivados del documento de diseño aprobado. El sistema es una red profesional construida con arquitectura de microservicios que soporta perfiles profesionales, publicaciones, mensajería directa, ofertas de empleo, búsqueda y notificaciones en tiempo real. Está diseñado para ~1,000 usuarios diarios con capacidad de crecimiento horizontal.

El sistema comprende 10 microservicios (Auth, User, Post/Feed, Messaging, Notification, Job, Search, Company, Media y API Gateway), un frontend React.js + TypeScript con soporte i18n (español/inglés), e infraestructura AWS completa.

---

## Glosario

- **Sistema**: El conjunto completo de microservicios del LinkedIn Clone.
- **Auth_Service**: Microservicio de registro, login, OAuth2 y gestión de tokens JWT.
- **User_Service**: Microservicio de perfiles de usuario, conexiones y seguidores.
- **Post_Service**: Microservicio de publicaciones, reacciones, comentarios y generación de feed.
- **Messaging_Service**: Microservicio de mensajes directos y conversaciones en tiempo real.
- **Notification_Service**: Microservicio de notificaciones en tiempo real y preferencias.
- **Job_Service**: Microservicio de ofertas de empleo y aplicaciones.
- **Search_Service**: Microservicio de búsqueda full-text sobre usuarios, empresas, empleos y posts.
- **Company_Service**: Microservicio de páginas de empresa, empleados y seguidores.
- **Media_Service**: Microservicio de subida, validación y gestión de archivos multimedia.
- **API_Gateway**: Punto de entrada único que maneja autenticación JWT, rate limiting y routing.
- **BFF**: Backend for Frontend; capa que agrega respuestas de múltiples servicios para el cliente React.
- **Outbox_Processor**: Componente (Debezium CDC) que publica eventos desde la tabla outbox a Kafka.
- **Feed_Algorithm**: Algoritmo de generación de feed personalizado (fan-out on read).
- **Suggestion_Algorithm**: Algoritmo de sugerencias de conexión basado en conexiones de segundo grado.
- **JWT**: JSON Web Token; token de acceso con expiración de 15 minutos.
- **Refresh_Token**: Token de larga duración (7 días) para renovar el JWT.
- **Kafka**: Sistema de mensajería asíncrona para comunicación entre microservicios.
- **Redis**: Caché distribuido para tokens, feeds y perfiles.
- **OpenSearch**: Motor de búsqueda full-text para índices de usuarios, empleos, empresas y posts.
- **Outbox_Event**: Registro en la tabla outbox que garantiza la publicación eventual de eventos a Kafka.
- **Circuit_Breaker**: Patrón Resilience4j que abre el circuito cuando un servicio falla repetidamente.
- **DLQ**: Dead Letter Queue; topic Kafka para mensajes que fallan repetidamente.
- **Idempotency_Key**: Header HTTP que previene el procesamiento duplicado de requests.
- **Saga**: Flujo distribuido coordinado mediante eventos Kafka con compensación en caso de fallo.
- **Feature_Flag_Service**: Componente que controla la activación de funcionalidades via AWS AppConfig.
- **Analytics_Service**: Componente que captura eventos de comportamiento via AWS Kinesis.
- **Audit_Log**: Registro inmutable de acciones de seguridad con retención de 2 años.
- **Data_Retention_Scheduler**: Componente que purga y anonimiza datos de usuarios eliminados.
- **i18n_Module**: Módulo de internacionalización del frontend (i18next) con soporte español/inglés.

---

## Requisitos


### Requisito 1: Autenticación y Gestión de Sesiones

**Historia de usuario:** Como usuario, quiero registrarme e iniciar sesión de forma segura, para poder acceder a la plataforma con mis credenciales o mediante proveedores OAuth2.

#### Criterios de Aceptación

1. WHEN un usuario envía email y contraseña válidos al endpoint de registro, THE Auth_Service SHALL crear una cuenta nueva, publicar el evento `user.registered` a Kafka y retornar un JWT y un Refresh_Token.
2. IF el email ya existe en el sistema, THEN THE Auth_Service SHALL rechazar el registro y retornar HTTP 409.
3. WHEN un usuario envía credenciales válidas al endpoint de login, THE Auth_Service SHALL retornar un JWT con expiración de 15 minutos y un Refresh_Token con expiración de 7 días.
4. IF las credenciales de login son inválidas, THEN THE Auth_Service SHALL retornar HTTP 401 sin revelar si el email existe.
5. WHEN un usuario completa el flujo OAuth2 Authorization Code con PKCE para Google o GitHub, THE Auth_Service SHALL crear o vincular la cuenta local y retornar un JWT y un Refresh_Token propios del sistema.
6. WHEN un usuario envía un Refresh_Token válido y no revocado, THE Auth_Service SHALL retornar un nuevo JWT válido.
7. IF el Refresh_Token está revocado o expirado, THEN THE Auth_Service SHALL retornar HTTP 401.
8. WHEN un usuario realiza logout, THE Auth_Service SHALL revocar el Refresh_Token en Redis e invalidar el JWT en la blacklist de Redis.
9. IF un JWT expirado es presentado al API_Gateway, THEN THE API_Gateway SHALL rechazar la solicitud con HTTP 401.
10. THE Auth_Service SHALL aplicar rate limiting de 5 solicitudes por minuto por IP en el endpoint de login y 3 solicitudes por minuto por IP en el endpoint de registro.


---

### Requisito 2: Gestión de Perfiles de Usuario

**Historia de usuario:** Como usuario registrado, quiero gestionar mi perfil profesional y mis conexiones, para construir mi red y presentar mi experiencia laboral.

#### Criterios de Aceptación

1. WHEN un usuario autenticado solicita el perfil de otro usuario por ID, THE User_Service SHALL retornar los datos del perfil incluyendo nombre, titular, resumen, ubicación, habilidades y experiencia.
2. WHEN un usuario autenticado actualiza su propio perfil, THE User_Service SHALL persistir los cambios, invalidar la caché Redis del perfil y publicar el evento `user.profile.updated` a Kafka.
3. WHEN un usuario envía una solicitud de conexión a otro usuario, THE User_Service SHALL crear un registro de conexión en estado PENDING y publicar el evento `user.connection.requested` a Kafka.
4. IF ya existe una conexión o solicitud pendiente entre dos usuarios, THEN THE User_Service SHALL rechazar la solicitud duplicada con HTTP 409.
5. WHEN el receptor acepta una solicitud de conexión PENDING, THE User_Service SHALL actualizar el estado a ACCEPTED y publicar el evento `user.connection.accepted` a Kafka.
6. WHEN un usuario solicita sugerencias de conexión, THE Suggestion_Algorithm SHALL retornar usuarios de segundo grado ordenados descendentemente por número de conexiones en común, excluyendo al propio usuario y sus conexiones existentes.
7. THE Suggestion_Algorithm SHALL retornar como máximo 20 sugerencias por solicitud.
8. WHEN un usuario bloquea a otro usuario, THE User_Service SHALL registrar el bloqueo con estado BLOCKED y excluir al usuario bloqueado de todas las interacciones futuras.
9. WHERE el perfil de usuario está en caché Redis, THE User_Service SHALL servir el perfil desde caché con TTL de 30 minutos antes de consultar la base de datos.


---

### Requisito 3: Publicaciones y Feed

**Historia de usuario:** Como usuario, quiero crear publicaciones y ver un feed personalizado, para compartir contenido profesional y mantenerme informado sobre mi red.

#### Criterios de Aceptación

1. WHEN un usuario autenticado crea una publicación con contenido válido, THE Post_Service SHALL persistir la publicación en la base de datos de escritura, guardar un Outbox_Event y retornar la publicación creada.
2. WHEN un usuario actualiza una publicación propia, THE Post_Service SHALL persistir los cambios y publicar el evento correspondiente a Kafka.
3. IF un usuario intenta modificar o eliminar una publicación que no le pertenece, THEN THE Post_Service SHALL retornar HTTP 403.
4. WHEN un usuario elimina una publicación, THE Post_Service SHALL aplicar soft delete registrando `deleted_at` sin eliminar el registro físicamente.
5. WHEN un usuario solicita su feed, THE Feed_Algorithm SHALL retornar publicaciones de sus conexiones y usuarios seguidos, ordenadas por `createdAt` descendente.
6. THE Feed_Algorithm SHALL retornar exactamente `min(size, disponibles)` publicaciones por página, donde `size` no excede 50.
7. THE Feed_Algorithm SHALL excluir del feed todas las publicaciones de usuarios bloqueados por el solicitante.
8. WHERE el feed está en caché Redis, THE Feed_Algorithm SHALL servir el feed desde caché con TTL de 5 minutos.
9. WHEN un usuario agrega una reacción a una publicación, THE Post_Service SHALL persistir la reacción y publicar el evento `post.reaction.added` a Kafka.
10. THE Post_Service SHALL garantizar que cada usuario tenga como máximo una reacción por publicación, rechazando duplicados con HTTP 409.
11. WHEN un usuario agrega un comentario a una publicación, THE Post_Service SHALL persistir el comentario y publicar el evento `post.comment.added` a Kafka.
12. WHEN se crea una publicación, THE Outbox_Processor SHALL publicar el evento `post.created` a Kafka de forma eventual, garantizando entrega at-least-once.


---

### Requisito 4: Mensajería Directa

**Historia de usuario:** Como usuario, quiero enviar y recibir mensajes directos en tiempo real, para comunicarme de forma privada con mis conexiones.

#### Criterios de Aceptación

1. WHEN un usuario autenticado envía un mensaje en una conversación, THE Messaging_Service SHALL persistir el mensaje, publicar el evento `message.sent` a Kafka y entregar el mensaje al receptor via WebSocket.
2. WHEN un usuario se conecta al endpoint WebSocket con un JWT válido, THE Messaging_Service SHALL autenticar la conexión y mantenerla activa para entrega de mensajes en tiempo real.
3. IF un usuario intenta acceder a mensajes de una conversación en la que no participa, THEN THE Messaging_Service SHALL retornar HTTP 403.
4. WHEN un usuario marca un mensaje como leído, THE Messaging_Service SHALL registrar el timestamp en el campo `read_at` del mensaje.
5. WHEN un usuario elimina un mensaje propio, THE Messaging_Service SHALL aplicar soft delete registrando `deleted_at` sin eliminar el registro físicamente.
6. THE Messaging_Service SHALL retornar el historial de mensajes de una conversación paginado, ordenado por `created_at` ascendente.

---

### Requisito 5: Notificaciones en Tiempo Real

**Historia de usuario:** Como usuario, quiero recibir notificaciones en tiempo real sobre actividad relevante, para estar al tanto de conexiones, reacciones, comentarios y mensajes.

#### Criterios de Aceptación

1. WHEN el Notification_Service consume el evento `user.connection.requested` de Kafka, THE Notification_Service SHALL crear una notificación para el receptor de la solicitud.
2. WHEN el Notification_Service consume el evento `user.connection.accepted` de Kafka, THE Notification_Service SHALL crear notificaciones para ambos usuarios involucrados.
3. WHEN el Notification_Service consume el evento `post.reaction.added` de Kafka, THE Notification_Service SHALL crear una notificación para el autor de la publicación.
4. WHEN el Notification_Service consume el evento `post.comment.added` de Kafka, THE Notification_Service SHALL crear una notificación para el autor de la publicación.
5. WHEN el Notification_Service consume el evento `message.sent` de Kafka, THE Notification_Service SHALL crear una notificación para el receptor del mensaje.
6. WHEN el Notification_Service consume el evento `job.application.submitted` de Kafka, THE Notification_Service SHALL crear una notificación para el reclutador de la oferta.
7. WHILE un usuario tiene notificaciones de un tipo deshabilitadas en sus preferencias, THE Notification_Service SHALL omitir la creación de notificaciones de ese tipo para ese usuario.
8. WHEN un usuario marca una notificación como leída, THE Notification_Service SHALL registrar el timestamp en el campo `read_at`.
9. WHEN se genera una notificación para un usuario conectado via WebSocket o SSE, THE Notification_Service SHALL entregar la notificación en tiempo real sin requerir polling.


---

### Requisito 6: Ofertas de Empleo y Aplicaciones

**Historia de usuario:** Como reclutador o empresa, quiero publicar ofertas de empleo y gestionar aplicaciones, para encontrar candidatos adecuados para mis posiciones.

#### Criterios de Aceptación

1. WHEN un usuario autenticado con permisos de empresa crea una oferta de empleo con datos válidos, THE Job_Service SHALL persistir la oferta en estado OPEN y publicar el evento `job.created` a Kafka.
2. WHEN un usuario aplica a una oferta en estado OPEN, THE Job_Service SHALL crear una aplicación en estado PENDING y publicar el evento `job.application.submitted` a Kafka.
3. IF un usuario intenta aplicar dos veces a la misma oferta, THEN THE Job_Service SHALL rechazar la solicitud con HTTP 409.
4. IF un usuario intenta aplicar a una oferta en estado CLOSED o DRAFT, THEN THE Job_Service SHALL rechazar la solicitud con HTTP 422.
5. WHEN el reclutador actualiza el estado de una aplicación, THE Job_Service SHALL persistir el nuevo estado (REVIEWED, REJECTED o ACCEPTED).
6. WHEN un usuario solicita la lista de ofertas, THE Job_Service SHALL retornar ofertas paginadas con soporte de filtros por título, ubicación, modalidad remota y tipo de empleo.
7. WHEN se crea una oferta de empleo, THE Outbox_Processor SHALL publicar el evento `job.created` a Kafka de forma eventual para que el Search_Service indexe la oferta.

---

### Requisito 7: Búsqueda Full-Text

**Historia de usuario:** Como usuario, quiero buscar usuarios, empresas, empleos y publicaciones, para encontrar contenido y personas relevantes en la plataforma.

#### Criterios de Aceptación

1. WHEN un usuario realiza una búsqueda con un término de consulta, THE Search_Service SHALL retornar resultados relevantes de los índices de usuarios, empresas, empleos y publicaciones en OpenSearch.
2. WHEN un usuario aplica filtros de búsqueda (habilidades, ubicación, modalidad remota, industria), THE Search_Service SHALL retornar únicamente resultados que cumplan todos los filtros especificados.
3. WHEN se crea o actualiza una entidad (usuario, empresa, empleo, publicación), THE Outbox_Processor SHALL sincronizar el cambio al índice OpenSearch correspondiente via Debezium CDC y Kafka de forma eventual.
4. WHEN se elimina una entidad, THE Search_Service SHALL remover el documento correspondiente del índice OpenSearch.
5. THE Search_Service SHALL soportar búsqueda de usuarios por nombre, titular y habilidades; búsqueda de empleos por título, descripción y ubicación; búsqueda de empresas por nombre e industria; y búsqueda de publicaciones por contenido.


---

### Requisito 8: Páginas de Empresa

**Historia de usuario:** Como administrador de empresa, quiero gestionar la página de mi empresa, para presentar información corporativa y atraer talento y seguidores.

#### Criterios de Aceptación

1. WHEN un usuario autenticado crea una empresa con datos válidos, THE Company_Service SHALL persistir la empresa y retornar el registro creado.
2. WHEN un usuario sigue una empresa, THE Company_Service SHALL registrar el seguimiento en la tabla `company_followers`.
3. IF un usuario intenta seguir una empresa que ya sigue, THEN THE Company_Service SHALL rechazar la solicitud con HTTP 409.
4. WHEN un administrador verifica a un empleado de la empresa, THE Company_Service SHALL actualizar el campo `verified` a TRUE para ese empleado.
5. THE Company_Service SHALL retornar únicamente empleados con `verified = TRUE` cuando se consulta la lista de empleados verificados de una empresa.
6. WHEN se actualiza la información de una empresa, THE Company_Service SHALL publicar el evento correspondiente a Kafka para que el Search_Service actualice el índice.

---

### Requisito 9: Gestión de Archivos Multimedia

**Historia de usuario:** Como usuario, quiero subir imágenes, videos y documentos, para enriquecer mis publicaciones y perfil con contenido multimedia.

#### Criterios de Aceptación

1. WHEN un usuario solicita una URL pre-firmada para subida, THE Media_Service SHALL generar una URL pre-firmada de Amazon S3 válida y retornar el `objectKey` y la `cdnUrl` correspondientes.
2. WHEN un usuario confirma la subida de un archivo, THE Media_Service SHALL registrar el archivo como procesado y disparar el procesamiento en AWS Lambda.
3. IF el tipo MIME real del archivo (detectado con Apache Tika) no está en la lista de tipos permitidos, THEN THE Media_Service SHALL rechazar la solicitud con HTTP 422.
4. IF el tamaño del archivo excede 10 MB para imágenes o 100 MB para videos, THEN THE Media_Service SHALL rechazar la solicitud con HTTP 422.
5. WHEN AWS Lambda detecta malware en un archivo subido, THE Media_Service SHALL marcar el archivo como QUARANTINED, eliminarlo de S3 y publicar el evento `media.malware.detected` a Kafka.
6. THE Media_Service SHALL servir todos los archivos multimedia a través de Amazon CloudFront CDN.


---

### Requisito 10: API Gateway, Resiliencia y Patrones de Microservicios

**Historia de usuario:** Como operador del sistema, quiero que el API Gateway aplique seguridad y resiliencia de forma centralizada, para proteger los microservicios y garantizar disponibilidad ante fallos.

#### Criterios de Aceptación

1. THE API_Gateway SHALL validar el JWT en cada solicitud entrante antes de enrutar al microservicio destino, inyectando los headers `X-User-Id` y `X-User-Roles`.
2. WHEN un usuario autenticado excede 100 solicitudes por minuto, THE API_Gateway SHALL retornar HTTP 429 para las solicitudes excedentes.
3. WHEN un usuario excede 20 solicitudes por minuto al endpoint de generación de URLs pre-firmadas, THE API_Gateway SHALL retornar HTTP 429.
4. WHEN un microservicio destino supera el umbral de fallos configurado (50% en ventana de 10 solicitudes), THE Circuit_Breaker SHALL abrir el circuito y retornar la respuesta de fallback configurada.
5. WHEN el Circuit_Breaker está abierto y transcurren 10 segundos, THE Circuit_Breaker SHALL pasar a estado semi-abierto y permitir solicitudes de prueba.
6. WHEN un Outbox_Event es guardado en la tabla outbox dentro de una transacción de base de datos, THE Outbox_Processor SHALL publicar el evento a Kafka de forma eventual garantizando entrega at-least-once.
7. WHEN un mensaje Kafka falla el procesamiento después de 3 reintentos con backoff exponencial, THE Sistema SHALL enviar el mensaje al topic DLQ correspondiente.
8. WHEN un cliente envía una solicitud con un Idempotency_Key ya procesado, THE API_Gateway SHALL retornar la respuesta cacheada sin re-procesar la solicitud.
9. THE API_Gateway SHALL aplicar headers de seguridad HTTP en todas las respuestas: Content-Security-Policy, X-Frame-Options, X-Content-Type-Options y Strict-Transport-Security.
10. THE API_Gateway SHALL aplicar protección CSRF para métodos POST, PUT, DELETE y PATCH mediante token XSRF en cookie.

---

### Requisito 11: Observabilidad y Monitoreo

**Historia de usuario:** Como operador del sistema, quiero observabilidad completa del sistema, para diagnosticar problemas, monitorear rendimiento y garantizar la disponibilidad del servicio.

#### Criterios de Aceptación

1. THE Sistema SHALL propagar un `traceId` único en todos los logs y headers HTTP (`traceparent`) a través de todos los microservicios involucrados en una solicitud.
2. THE Sistema SHALL emitir logs estructurados en formato JSON con los campos: `timestamp`, `level`, `service`, `traceId`, `spanId`, `userId` y `message`.
3. THE Sistema SHALL exponer endpoints de health check en `/actuator/health/liveness` y `/actuator/health/readiness` para cada microservicio.
4. THE Sistema SHALL exponer métricas en formato Prometheus en `/actuator/prometheus` para cada microservicio.
5. WHEN la tasa de errores de un microservicio supera el 5% en una ventana de 5 minutos, THE Sistema SHALL disparar una alerta a través de Amazon CloudWatch.
6. WHEN la latencia p99 del API_Gateway supera 2 segundos, THE Sistema SHALL disparar una alerta a través de Amazon CloudWatch.
7. WHEN el lag de un consumer group de Kafka supera 10,000 mensajes, THE Sistema SHALL disparar una alerta y KEDA SHALL escalar automáticamente los pods consumidores.
8. WHEN un pod de EKS se reinicia más de 3 veces en 10 minutos, THE Sistema SHALL disparar una alerta crítica a través de Amazon CloudWatch.


---

### Requisito 12: Frontend e Internacionalización

**Historia de usuario:** Como usuario, quiero una interfaz web moderna con soporte multiidioma, para usar la plataforma en español o inglés según mi preferencia.

#### Criterios de Aceptación

1. THE i18n_Module SHALL soportar los idiomas español e inglés, con español como idioma predeterminado.
2. WHEN un usuario selecciona un idioma, THE i18n_Module SHALL persistir la preferencia en `localStorage` y aplicarla en todas las sesiones subsiguientes.
3. THE i18n_Module SHALL proveer traducciones para todos los textos de la interfaz de usuario, sin dejar ningún texto sin traducir en ninguno de los dos idiomas soportados.
4. IF una clave de traducción no existe en el idioma seleccionado, THEN THE i18n_Module SHALL mostrar el texto en inglés como idioma de respaldo.
5. WHEN ocurre un error no manejado en un componente React, THE Sistema SHALL capturarlo mediante un Error Boundary y mostrar una interfaz de error amigable sin colapsar la aplicación completa.
6. THE Sistema SHALL implementar code splitting y lazy loading para todas las rutas principales, reduciendo el bundle inicial cargado al inicio.
7. WHEN un usuario realiza una acción optimista (reacción, envío de mensaje), THE Sistema SHALL actualizar la UI inmediatamente y revertir el cambio si la llamada al API falla.

---

### Requisito 13: Gestión de Datos y Compliance

**Historia de usuario:** Como responsable de compliance, quiero que el sistema gestione los datos de usuario conforme a GDPR/CCPA, para garantizar el derecho al olvido y la trazabilidad de acciones de seguridad.

#### Criterios de Aceptación

1. WHEN han transcurrido 30 días desde la eliminación de una cuenta de usuario, THE Data_Retention_Scheduler SHALL anonimizar todos los datos de identificación personal del usuario y eliminar permanentemente sus publicaciones y mensajes.
2. THE Audit_Log SHALL registrar todas las acciones de seguridad relevantes (login, logout, cambio de contraseña, eliminación de cuenta) con los campos: `user_id`, `action`, `ip_address`, `user_agent`, `result` y `created_at`.
3. THE Audit_Log SHALL ser inmutable: el sistema no permitirá operaciones UPDATE ni DELETE sobre registros de audit log a nivel de aplicación ni de permisos de base de datos.
4. THE Sistema SHALL retener los registros de Audit_Log durante un mínimo de 2 años, incluso después de la eliminación de la cuenta del usuario.
5. THE Sistema SHALL gestionar todas las migraciones de base de datos mediante Flyway, garantizando que las migraciones sean backward-compatible y nunca modifiquen migraciones ya aplicadas en producción.

---

### Requisito 14: Feature Flags y Analytics

**Historia de usuario:** Como product manager, quiero controlar la activación de funcionalidades y capturar eventos de comportamiento, para lanzar features de forma gradual y tomar decisiones basadas en datos.

#### Criterios de Aceptación

1. WHEN el Feature_Flag_Service consulta el estado de un feature flag en AWS AppConfig, THE Feature_Flag_Service SHALL retornar el valor actual del flag.
2. WHILE un feature flag está deshabilitado, THE Sistema SHALL no exponer ni ejecutar la funcionalidad controlada por ese flag para ningún usuario.
3. IF el Feature_Flag_Service no puede conectarse a AWS AppConfig, THEN THE Feature_Flag_Service SHALL retornar `false` como valor predeterminado para todos los flags.
4. WHEN un usuario interactúa con la plataforma (ver publicación, hacer clic en empleo, visitar perfil), THE Analytics_Service SHALL capturar el evento con los campos `type`, `userId`, `timestamp` y `sessionId` y publicarlo a Amazon Kinesis Data Streams.
5. THE Analytics_Service SHALL operar de forma asíncrona y no bloqueante, sin impactar la latencia de las operaciones de negocio principales.

---

### Requisito 15: Backup y Recuperación ante Desastres

**Historia de usuario:** Como operador del sistema, quiero estrategias de backup y recuperación ante desastres automatizadas, para garantizar la continuidad del servicio ante fallos de infraestructura.

#### Criterios de Aceptación

1. THE Sistema SHALL realizar backups automáticos de Amazon RDS MySQL cada hora con retención de 7 días y snapshots diarios con retención de 30 días.
2. WHEN ocurre un fallo en una Availability Zone de AWS, THE Sistema SHALL recuperarse automáticamente mediante failover Multi-AZ de RDS y MSK en menos de 2 minutos.
3. WHEN ocurre un fallo de pod en EKS, THE Sistema SHALL recuperarse automáticamente mediante el reinicio del pod en menos de 30 segundos.
4. THE Sistema SHALL mantener retención de mensajes en Amazon MSK (Kafka) durante 7 días para permitir replay de eventos en caso de fallo.
5. WHEN una Saga falla después de agotar los reintentos, THE Sistema SHALL publicar un evento de compensación, revertir el estado de la entidad afectada y registrar el fallo en la tabla `saga_failures` para revisión operacional.
