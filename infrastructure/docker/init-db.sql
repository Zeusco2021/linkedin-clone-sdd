-- ─────────────────────────────────────────────────────────────────────────────
-- LinkedIn Clone — Inicialización de bases de datos (desarrollo local)
-- Una instancia MySQL con múltiples schemas
-- NOTA: Las tablas son creadas por Flyway en cada microservicio.
--       Este script solo crea las bases de datos y otorga permisos.
-- ─────────────────────────────────────────────────────────────────────────────

-- Crear bases de datos por servicio
CREATE DATABASE IF NOT EXISTS auth_db     CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS user_db     CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS post_db     CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS messaging_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS job_db      CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS company_db  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS media_db    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS notification_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- Otorgar permisos al usuario de aplicación
GRANT ALL PRIVILEGES ON auth_db.*         TO 'linkedin'@'%';
GRANT ALL PRIVILEGES ON user_db.*         TO 'linkedin'@'%';
GRANT ALL PRIVILEGES ON post_db.*         TO 'linkedin'@'%';
GRANT ALL PRIVILEGES ON messaging_db.*    TO 'linkedin'@'%';
GRANT ALL PRIVILEGES ON job_db.*          TO 'linkedin'@'%';
GRANT ALL PRIVILEGES ON company_db.*      TO 'linkedin'@'%';
GRANT ALL PRIVILEGES ON media_db.*        TO 'linkedin'@'%';
GRANT ALL PRIVILEGES ON notification_db.* TO 'linkedin'@'%';

FLUSH PRIVILEGES;
