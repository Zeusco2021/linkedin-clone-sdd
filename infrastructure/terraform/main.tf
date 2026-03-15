locals {
  name_prefix = "${var.project_name}-${var.environment}"
}

# ── VPC ──────────────────────────────────────────────────────────────────────
module "vpc" {
  source = "./modules/vpc"

  name_prefix           = local.name_prefix
  vpc_cidr              = var.vpc_cidr
  availability_zones    = var.availability_zones
  public_subnet_cidrs   = var.public_subnet_cidrs
  private_subnet_cidrs  = var.private_subnet_cidrs
  database_subnet_cidrs = var.database_subnet_cidrs
}

# ── EKS ──────────────────────────────────────────────────────────────────────
module "eks" {
  source = "./modules/eks"

  name_prefix           = local.name_prefix
  vpc_id                = module.vpc.vpc_id
  private_subnet_ids    = module.vpc.private_subnet_ids
  cluster_version       = var.eks_cluster_version
  node_instance_types   = var.eks_node_instance_types
  node_min_size         = var.eks_node_min_size
  node_max_size         = var.eks_node_max_size
  node_desired_size     = var.eks_node_desired_size
}

# ── RDS MySQL ─────────────────────────────────────────────────────────────────
module "rds" {
  source = "./modules/rds"

  name_prefix              = local.name_prefix
  vpc_id                   = module.vpc.vpc_id
  database_subnet_ids      = module.vpc.database_subnet_ids
  eks_security_group_id    = module.eks.node_security_group_id
  instance_class           = var.rds_instance_class
  multi_az                 = var.rds_multi_az
  allocated_storage        = var.rds_allocated_storage
  backup_retention_days    = var.rds_backup_retention_days
  databases                = var.rds_databases
}

# ── ElastiCache Redis ─────────────────────────────────────────────────────────
module "elasticache" {
  source = "./modules/elasticache"

  name_prefix           = local.name_prefix
  vpc_id                = module.vpc.vpc_id
  private_subnet_ids    = module.vpc.private_subnet_ids
  eks_security_group_id = module.eks.node_security_group_id
  node_type             = var.redis_node_type
  num_cache_nodes       = var.redis_num_cache_nodes
}

# ── MSK Kafka ─────────────────────────────────────────────────────────────────
module "msk" {
  source = "./modules/msk"

  name_prefix           = local.name_prefix
  vpc_id                = module.vpc.vpc_id
  private_subnet_ids    = module.vpc.private_subnet_ids
  eks_security_group_id = module.eks.node_security_group_id
  instance_type         = var.msk_instance_type
  broker_count          = var.msk_broker_count
  kafka_version         = var.msk_kafka_version
}

# ── OpenSearch ────────────────────────────────────────────────────────────────
module "opensearch" {
  source = "./modules/opensearch"

  name_prefix           = local.name_prefix
  vpc_id                = module.vpc.vpc_id
  private_subnet_ids    = module.vpc.private_subnet_ids
  eks_security_group_id = module.eks.node_security_group_id
  instance_type         = var.opensearch_instance_type
  instance_count        = var.opensearch_instance_count
  volume_size           = var.opensearch_volume_size
}

# ── S3 ────────────────────────────────────────────────────────────────────────
module "s3" {
  source = "./modules/s3"

  name_prefix  = local.name_prefix
  environment  = var.environment
}

# ── CloudFront ────────────────────────────────────────────────────────────────
module "cloudfront" {
  source = "./modules/cloudfront"

  name_prefix         = local.name_prefix
  domain_name         = var.domain_name
  certificate_arn     = var.certificate_arn
  s3_media_bucket_id  = module.s3.media_bucket_id
  s3_media_bucket_domain = module.s3.media_bucket_regional_domain
  frontend_bucket_id     = module.s3.frontend_bucket_id
  frontend_bucket_domain = module.s3.frontend_bucket_regional_domain
  waf_web_acl_arn        = module.waf.web_acl_arn
}

# ── Route 53 ──────────────────────────────────────────────────────────────────
# (Hosted zone is managed separately; ALB alias record created here)
resource "aws_route53_record" "app" {
  count   = var.domain_name != "" ? 1 : 0
  zone_id = data.aws_route53_zone.main[0].zone_id
  name    = var.domain_name
  type    = "A"

  alias {
    name                   = module.cloudfront.distribution_domain_name
    zone_id                = module.cloudfront.distribution_hosted_zone_id
    evaluate_target_health = false
  }
}

data "aws_route53_zone" "main" {
  count        = var.domain_name != "" ? 1 : 0
  name         = var.domain_name
  private_zone = false
}

# ── ALB ───────────────────────────────────────────────────────────────────────
module "alb" {
  source = "./modules/alb"

  name_prefix        = local.name_prefix
  vpc_id             = module.vpc.vpc_id
  public_subnet_ids  = module.vpc.public_subnet_ids
  waf_web_acl_arn    = module.waf.web_acl_arn
}

# ── WAF ───────────────────────────────────────────────────────────────────────
module "waf" {
  source = "./modules/waf"

  name_prefix = local.name_prefix
}

# ── ECR ───────────────────────────────────────────────────────────────────────
module "ecr" {
  source = "./modules/ecr"

  name_prefix   = local.name_prefix
  microservices = var.microservices
}

# ── CloudWatch Dashboards & Alarms ────────────────────────────────────────────
module "cloudwatch" {
  source = "./modules/cloudwatch"

  name_prefix      = local.name_prefix
  environment      = var.environment
  services         = var.microservices
  alb_arn_suffix   = module.alb.arn_suffix
  eks_cluster_name = module.eks.cluster_name
  alert_email      = var.cloudwatch_alert_email
  slack_webhook_url = var.cloudwatch_slack_webhook_url
}

# ── Secrets Manager ───────────────────────────────────────────────────────────
module "secrets_manager" {
  source = "./modules/secrets_manager"

  name_prefix   = local.name_prefix
  environment   = var.environment
  rds_endpoint  = module.rds.endpoint
  rds_databases = var.rds_databases
  redis_endpoint = module.elasticache.primary_endpoint
  msk_brokers    = module.msk.bootstrap_brokers
}
