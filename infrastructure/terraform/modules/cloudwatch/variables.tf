variable "name_prefix" {
  description = "Prefix for all resource names"
  type        = string
}

variable "environment" {
  description = "Deployment environment (dev, staging, prod)"
  type        = string
}

variable "services" {
  description = "List of microservice names to create alarms and dashboard widgets for"
  type        = list(string)
  default = [
    "api-gateway",
    "auth-service",
    "user-service",
    "post-service",
    "messaging-service",
    "notification-service",
    "job-service",
    "search-service",
    "company-service",
    "media-service",
    "bff",
  ]
}

variable "alb_arn_suffix" {
  description = "ARN suffix of the Application Load Balancer (used in ALB CloudWatch metrics)"
  type        = string
}

variable "eks_cluster_name" {
  description = "Name of the EKS cluster (used in EKS/EC2 CloudWatch metrics)"
  type        = string
}

variable "alert_email" {
  description = "Email address to receive SNS alert notifications"
  type        = string
  default     = ""
}

variable "slack_webhook_url" {
  description = "Slack incoming webhook URL for alert notifications (used by Lambda forwarder)"
  type        = string
  default     = ""
  sensitive   = true
}

# ── Alarm thresholds ──────────────────────────────────────────────────────────

variable "error_rate_threshold_percent" {
  description = "HTTP 5xx error rate threshold (%) that triggers an alarm"
  type        = number
  default     = 5
}

variable "p99_latency_threshold_ms" {
  description = "p99 target response time threshold in milliseconds"
  type        = number
  default     = 2000
}

variable "cpu_utilization_threshold_percent" {
  description = "CPU utilization threshold (%) that triggers an alarm"
  type        = number
  default     = 80
}
