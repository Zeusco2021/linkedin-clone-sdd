output "secret_arns" {
  value = merge(
    { jwt = aws_secretsmanager_secret.jwt.arn },
    { redis = aws_secretsmanager_secret.redis.arn },
    { kafka = aws_secretsmanager_secret.kafka.arn },
    { oauth2_google = aws_secretsmanager_secret.oauth2_google.arn },
    { oauth2_github = aws_secretsmanager_secret.oauth2_github.arn },
    { for k, v in aws_secretsmanager_secret.db : "db_${k}" => v.arn }
  )
}
