output "arn" {
  value = aws_lb.main.arn
}

output "arn_suffix" {
  description = "ARN suffix of the ALB, used in CloudWatch metric dimensions"
  value       = aws_lb.main.arn_suffix
}

output "dns_name" {
  value = aws_lb.main.dns_name
}

output "zone_id" {
  value = aws_lb.main.zone_id
}

output "security_group_id" {
  value = aws_security_group.alb.id
}
