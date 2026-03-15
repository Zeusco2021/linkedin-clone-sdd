resource "random_password" "jwt_secret" {
  length  = 64
  special = false
}

resource "random_password" "db_passwords" {
  for_each = toset(var.rds_databases)
  length   = 32
  special  = false
}

# ── JWT Secret ────────────────────────────────────────────────────────────────
resource "aws_secretsmanager_secret" "jwt" {
  name                    = "${var.name_prefix}/jwt/secret"
  recovery_window_in_days = 7
}

resource "aws_secretsmanager_secret_version" "jwt" {
  secret_id = aws_secretsmanager_secret.jwt.id
  secret_string = jsonencode({
    secret    = random_password.jwt_secret.result
    algorithm = "HS512"
  })
}

# ── Per-service DB credentials ────────────────────────────────────────────────
resource "aws_secretsmanager_secret" "db" {
  for_each                = toset(var.rds_databases)
  name                    = "${var.name_prefix}/db/${each.key}"
  recovery_window_in_days = 7
}

resource "aws_secretsmanager_secret_version" "db" {
  for_each  = toset(var.rds_databases)
  secret_id = aws_secretsmanager_secret.db[each.key].id
  secret_string = jsonencode({
    host     = var.rds_endpoint
    port     = 3306
    dbname   = each.key
    username = each.key
    password = random_password.db_passwords[each.key].result
  })
}

# ── Redis connection ──────────────────────────────────────────────────────────
resource "aws_secretsmanager_secret" "redis" {
  name                    = "${var.name_prefix}/redis/connection"
  recovery_window_in_days = 7
}

resource "aws_secretsmanager_secret_version" "redis" {
  secret_id = aws_secretsmanager_secret.redis.id
  secret_string = jsonencode({
    host = var.redis_endpoint
    port = 6379
  })
}

# ── Kafka brokers ─────────────────────────────────────────────────────────────
resource "aws_secretsmanager_secret" "kafka" {
  name                    = "${var.name_prefix}/kafka/brokers"
  recovery_window_in_days = 7
}

resource "aws_secretsmanager_secret_version" "kafka" {
  secret_id = aws_secretsmanager_secret.kafka.id
  secret_string = jsonencode({
    bootstrap_servers = var.msk_brokers
  })
}

# ── OAuth2 credentials (placeholders) ────────────────────────────────────────
resource "aws_secretsmanager_secret" "oauth2_google" {
  name                    = "${var.name_prefix}/oauth2/google"
  recovery_window_in_days = 7
}

resource "aws_secretsmanager_secret_version" "oauth2_google" {
  secret_id = aws_secretsmanager_secret.oauth2_google.id
  secret_string = jsonencode({
    client_id     = "REPLACE_WITH_GOOGLE_CLIENT_ID"
    client_secret = "REPLACE_WITH_GOOGLE_CLIENT_SECRET"
  })
}

resource "aws_secretsmanager_secret" "oauth2_github" {
  name                    = "${var.name_prefix}/oauth2/github"
  recovery_window_in_days = 7
}

resource "aws_secretsmanager_secret_version" "oauth2_github" {
  secret_id = aws_secretsmanager_secret.oauth2_github.id
  secret_string = jsonencode({
    client_id     = "REPLACE_WITH_GITHUB_CLIENT_ID"
    client_secret = "REPLACE_WITH_GITHUB_CLIENT_SECRET"
  })
}
