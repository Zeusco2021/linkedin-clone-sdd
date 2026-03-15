data "aws_caller_identity" "current" {}
data "aws_region" "current" {}

resource "aws_security_group" "opensearch" {
  name        = "${var.name_prefix}-opensearch-sg"
  description = "OpenSearch security group"
  vpc_id      = var.vpc_id

  ingress {
    from_port       = 443
    to_port         = 443
    protocol        = "tcp"
    security_groups = [var.eks_security_group_id]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = { Name = "${var.name_prefix}-opensearch-sg" }
}

resource "aws_iam_service_linked_role" "opensearch" {
  aws_service_name = "opensearchservice.amazonaws.com"
  # Ignore if already exists
  lifecycle {
    ignore_changes = [aws_service_name]
  }
}

resource "aws_opensearch_domain" "main" {
  domain_name    = "${var.name_prefix}-search"
  engine_version = "OpenSearch_2.11"

  cluster_config {
    instance_type  = var.instance_type
    instance_count = var.instance_count
  }

  ebs_options {
    ebs_enabled = true
    volume_type = "gp3"
    volume_size = var.volume_size
  }

  vpc_options {
    subnet_ids         = slice(var.private_subnet_ids, 0, 1)
    security_group_ids = [aws_security_group.opensearch.id]
  }

  encrypt_at_rest {
    enabled = true
  }

  node_to_node_encryption {
    enabled = true
  }

  domain_endpoint_options {
    enforce_https       = true
    tls_security_policy = "Policy-Min-TLS-1-2-2019-07"
  }

  access_policies = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { AWS = "*" }
      Action    = "es:*"
      Resource  = "arn:aws:es:${data.aws_region.current.name}:${data.aws_caller_identity.current.account_id}:domain/${var.name_prefix}-search/*"
      Condition = {
        IpAddress = { "aws:SourceIp" = ["10.0.0.0/8"] }
      }
    }]
  })

  tags = { Name = "${var.name_prefix}-opensearch" }

  depends_on = [aws_iam_service_linked_role.opensearch]
}

# ── OpenSearch Snapshots ──────────────────────────────────────────────────────
resource "aws_s3_bucket" "opensearch_snapshots" {
  bucket        = "${var.name_prefix}-opensearch-snapshots-${data.aws_caller_identity.current.account_id}"
  force_destroy = true

  tags = { Name = "${var.name_prefix}-opensearch-snapshots" }
}

resource "aws_s3_bucket_server_side_encryption_configuration" "opensearch_snapshots" {
  bucket = aws_s3_bucket.opensearch_snapshots.id
  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_public_access_block" "opensearch_snapshots" {
  bucket                  = aws_s3_bucket.opensearch_snapshots.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_iam_role" "opensearch_snapshot" {
  name = "${var.name_prefix}-opensearch-snapshot-role"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect    = "Allow"
        Principal = { Service = "es.amazonaws.com" }
        Action    = "sts:AssumeRole"
      },
      {
        Effect    = "Allow"
        Principal = { Service = "lambda.amazonaws.com" }
        Action    = "sts:AssumeRole"
      }
    ]
  })
}

resource "aws_iam_role_policy" "opensearch_snapshot" {
  name = "${var.name_prefix}-opensearch-snapshot-policy"
  role = aws_iam_role.opensearch_snapshot.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect   = "Allow"
        Action   = ["s3:ListBucket", "s3:GetBucketLocation"]
        Resource = aws_s3_bucket.opensearch_snapshots.arn
      },
      {
        Effect   = "Allow"
        Action   = ["s3:PutObject", "s3:GetObject", "s3:DeleteObject"]
        Resource = "${aws_s3_bucket.opensearch_snapshots.arn}/*"
      },
      {
        Effect   = "Allow"
        Action   = ["es:ESHttpPut", "es:ESHttpGet", "es:ESHttpPost"]
        Resource = "${aws_opensearch_domain.main.arn}/*"
      },
      {
        Effect   = "Allow"
        Action   = ["logs:CreateLogGroup", "logs:CreateLogStream", "logs:PutLogEvents"]
        Resource = "arn:aws:logs:*:*:*"
      }
    ]
  })
}

# Lambda function to trigger daily OpenSearch snapshots
resource "aws_lambda_function" "opensearch_snapshot" {
  function_name = "${var.name_prefix}-opensearch-snapshot"
  role          = aws_iam_role.opensearch_snapshot.arn
  handler       = "index.handler"
  runtime       = "python3.12"
  timeout       = 60

  environment {
    variables = {
      OPENSEARCH_ENDPOINT = "https://${aws_opensearch_domain.main.endpoint}"
      SNAPSHOT_BUCKET     = aws_s3_bucket.opensearch_snapshots.bucket
      SNAPSHOT_ROLE_ARN   = aws_iam_role.opensearch_snapshot.arn
      REGION              = data.aws_region.current.name
    }
  }

  filename         = data.archive_file.opensearch_snapshot_lambda.output_path
  source_code_hash = data.archive_file.opensearch_snapshot_lambda.output_base64sha256
}

data "archive_file" "opensearch_snapshot_lambda" {
  type        = "zip"
  output_path = "${path.module}/lambda_snapshot.zip"

  source {
    content  = <<-PYTHON
import boto3, requests, json, datetime, os
from requests_aws4auth import AWS4Auth

def handler(event, context):
    region   = os.environ['REGION']
    endpoint = os.environ['OPENSEARCH_ENDPOINT']
    bucket   = os.environ['SNAPSHOT_BUCKET']
    role_arn = os.environ['SNAPSHOT_ROLE_ARN']
    repo     = 's3-snapshots'

    credentials = boto3.Session().get_credentials()
    awsauth = AWS4Auth(credentials.access_key, credentials.secret_key,
                      region, 'es', session_token=credentials.token)

    # Register repository (idempotent)
    repo_url = f"{endpoint}/_snapshot/{repo}"
    payload  = {
        "type": "s3",
        "settings": {
            "bucket": bucket,
            "region": region,
            "role_arn": role_arn
        }
    }
    requests.put(repo_url, auth=awsauth,
                 json=payload, headers={"Content-Type": "application/json"})

    # Create snapshot
    snap_name = datetime.datetime.utcnow().strftime('snapshot-%Y%m%d-%H%M%S')
    snap_url  = f"{endpoint}/_snapshot/{repo}/{snap_name}"
    r = requests.put(snap_url, auth=awsauth,
                     json={"indices": "*", "include_global_state": False},
                     headers={"Content-Type": "application/json"})
    print(f"Snapshot {snap_name}: {r.status_code} {r.text}")
    return {"statusCode": r.status_code, "snapshot": snap_name}
PYTHON
    filename = "index.py"
  }
}

resource "aws_cloudwatch_event_rule" "opensearch_snapshot" {
  name                = "${var.name_prefix}-opensearch-daily-snapshot"
  description         = "Trigger daily OpenSearch snapshot"
  schedule_expression = "cron(0 2 * * ? *)" # daily at 02:00 UTC
}

resource "aws_cloudwatch_event_target" "opensearch_snapshot" {
  rule      = aws_cloudwatch_event_rule.opensearch_snapshot.name
  target_id = "opensearch-snapshot-lambda"
  arn       = aws_lambda_function.opensearch_snapshot.arn
}

resource "aws_lambda_permission" "opensearch_snapshot" {
  statement_id  = "AllowEventBridgeInvoke"
  action        = "lambda:InvokeFunction"
  function_name = aws_lambda_function.opensearch_snapshot.function_name
  principal     = "events.amazonaws.com"
  source_arn    = aws_cloudwatch_event_rule.opensearch_snapshot.arn
}
