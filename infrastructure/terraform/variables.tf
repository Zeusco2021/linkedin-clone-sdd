variable "aws_region" {
  description = "AWS region to deploy resources"
  type        = string
  default     = "us-east-1"
}

variable "environment" {
  description = "Deployment environment (dev, staging, prod)"
  type        = string
  validation {
    condition     = contains(["dev", "staging", "prod"], var.environment)
    error_message = "Environment must be dev, staging, or prod."
  }
}

variable "project_name" {
  description = "Project name used for resource naming"
  type        = string
  default     = "linkedin-clone"
}

# ── VPC ──────────────────────────────────────────────────────────────────────
variable "vpc_cidr" {
  description = "CIDR block for the VPC"
  type        = string
  default     = "10.0.0.0/16"
}

variable "availability_zones" {
  description = "List of availability zones"
  type        = list(string)
  default     = ["us-east-1a", "us-east-1b"]
}

variable "public_subnet_cidrs" {
  description = "CIDR blocks for public subnets"
  type        = list(string)
  default     = ["10.0.1.0/24", "10.0.2.0/24"]
}

variable "private_subnet_cidrs" {
  description = "CIDR blocks for private subnets"
  type        = list(string)
  default     = ["10.0.10.0/24", "10.0.11.0/24"]
}

variable "database_subnet_cidrs" {
  description = "CIDR blocks for database subnets"
  type        = list(string)
  default     = ["10.0.20.0/24", "10.0.21.0/24"]
}

# ── EKS ──────────────────────────────────────────────────────────────────────
variable "eks_cluster_version" {
  description = "Kubernetes version for EKS cluster"
  type        = string
  default     = "1.29"
}

variable "eks_node_instance_types" {
  description = "EC2 instance types for EKS managed node group"
  type        = list(string)
}

variable "eks_node_min_size" {
  description = "Minimum number of nodes in EKS node group"
  type        = number
  default     = 1
}

variable "eks_node_max_size" {
  description = "Maximum number of nodes in EKS node group"
  type        = number
}

variable "eks_node_desired_size" {
  description = "Desired number of nodes in EKS node group"
  type        = number
}

# ── RDS ──────────────────────────────────────────────────────────────────────
variable "rds_instance_class" {
  description = "RDS instance class"
  type        = string
}

variable "rds_multi_az" {
  description = "Enable Multi-AZ for RDS"
  type        = bool
  default     = true
}

variable "rds_allocated_storage" {
  description = "Allocated storage in GB for RDS"
  type        = number
  default     = 20
}

variable "rds_backup_retention_days" {
  description = "Number of days to retain RDS backups"
  type        = number
  default     = 7
}

variable "rds_databases" {
  description = "List of database names to create"
  type        = list(string)
  default = [
    "auth_db",
    "user_db",
    "post_db",
    "messaging_db",
    "notification_db",
    "job_db",
    "company_db",
    "media_db",
    "search_db"
  ]
}

# ── ElastiCache ───────────────────────────────────────────────────────────────
variable "redis_node_type" {
  description = "ElastiCache Redis node type"
  type        = string
}

variable "redis_num_cache_nodes" {
  description = "Number of cache nodes in the Redis cluster"
  type        = number
  default     = 1
}

# ── MSK ──────────────────────────────────────────────────────────────────────
variable "msk_instance_type" {
  description = "MSK broker instance type"
  type        = string
}

variable "msk_broker_count" {
  description = "Number of MSK broker nodes"
  type        = number
  default     = 2
}

variable "msk_kafka_version" {
  description = "Apache Kafka version for MSK"
  type        = string
  default     = "3.5.1"
}

# ── OpenSearch ────────────────────────────────────────────────────────────────
variable "opensearch_instance_type" {
  description = "OpenSearch instance type"
  type        = string
}

variable "opensearch_instance_count" {
  description = "Number of OpenSearch data nodes"
  type        = number
  default     = 1
}

variable "opensearch_volume_size" {
  description = "EBS volume size in GB for OpenSearch"
  type        = number
  default     = 20
}

# ── S3 / CloudFront ───────────────────────────────────────────────────────────
variable "domain_name" {
  description = "Primary domain name for the application"
  type        = string
}

variable "certificate_arn" {
  description = "ACM certificate ARN for CloudFront (must be in us-east-1)"
  type        = string
  default     = ""
}

# ── Microservices ─────────────────────────────────────────────────────────────
variable "microservices" {
  description = "List of microservice names for ECR repositories"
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
    "bff"
  ]
}

# ── CloudWatch ────────────────────────────────────────────────────────────────
variable "cloudwatch_alert_email" {
  description = "Email address for CloudWatch alarm SNS notifications (leave empty to skip)"
  type        = string
  default     = ""
}

variable "cloudwatch_slack_webhook_url" {
  description = "Slack incoming webhook URL for alarm notifications via Lambda forwarder"
  type        = string
  default     = ""
  sensitive   = true
}
