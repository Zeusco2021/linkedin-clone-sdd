# ── SNS Topic ─────────────────────────────────────────────────────────────────

resource "aws_sns_topic" "alerts" {
  name = "${var.name_prefix}-alerts"

  tags = {
    Environment = var.environment
    ManagedBy   = "terraform"
  }
}

# Email subscription (optional — leave alert_email empty to skip)
resource "aws_sns_topic_subscription" "email" {
  count     = var.alert_email != "" ? 1 : 0
  topic_arn = aws_sns_topic.alerts.arn
  protocol  = "email"
  endpoint  = var.alert_email
}

# Slack integration via Lambda forwarder.
# The Lambda function reads SLACK_WEBHOOK_URL from its environment and
# forwards SNS payloads to Slack. Deploy the Lambda separately and set
# `slack_lambda_arn` in the module call, or use the placeholder below.
resource "aws_sns_topic_subscription" "slack_lambda" {
  count     = var.slack_webhook_url != "" ? 1 : 0
  topic_arn = aws_sns_topic.alerts.arn
  protocol  = "lambda"
  # Replace with the actual Lambda ARN that forwards to Slack.
  endpoint  = "arn:aws:lambda:${data.aws_region.current.name}:${data.aws_caller_identity.current.account_id}:function:${var.name_prefix}-slack-notifier"
}

data "aws_region" "current" {}
data "aws_caller_identity" "current" {}

# ── CloudWatch Alarms — HTTP 5xx Error Rate ───────────────────────────────────
# Uses ALB metric HTTPCode_Target_5XX_Count / RequestCount as a percentage.

resource "aws_cloudwatch_metric_alarm" "http_5xx_error_rate" {
  for_each = toset(var.services)

  alarm_name          = "${var.name_prefix}-${each.key}-5xx-error-rate"
  alarm_description   = "HTTP 5xx error rate > ${var.error_rate_threshold_percent}% for ${each.key}"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = 2
  threshold           = var.error_rate_threshold_percent
  treat_missing_data  = "notBreaching"

  # Metric math: (5xx / total_requests) * 100
  metric_query {
    id          = "error_rate"
    expression  = "IF(total > 0, (errors / total) * 100, 0)"
    label       = "5xx Error Rate (%)"
    return_data = true
  }

  metric_query {
    id = "errors"
    metric {
      namespace   = "AWS/ApplicationELB"
      metric_name = "HTTPCode_Target_5XX_Count"
      period      = 60
      stat        = "Sum"
      dimensions = {
        LoadBalancer = var.alb_arn_suffix
        # Filter by target group tag matching the service name where possible.
      }
    }
  }

  metric_query {
    id = "total"
    metric {
      namespace   = "AWS/ApplicationELB"
      metric_name = "RequestCount"
      period      = 60
      stat        = "Sum"
      dimensions = {
        LoadBalancer = var.alb_arn_suffix
      }
    }
  }

  alarm_actions = [aws_sns_topic.alerts.arn]
  ok_actions    = [aws_sns_topic.alerts.arn]

  tags = {
    Service     = each.key
    Environment = var.environment
  }
}

# ── CloudWatch Alarms — p99 Latency ──────────────────────────────────────────

resource "aws_cloudwatch_metric_alarm" "p99_latency" {
  for_each = toset(var.services)

  alarm_name          = "${var.name_prefix}-${each.key}-p99-latency"
  alarm_description   = "p99 latency > ${var.p99_latency_threshold_ms}ms for ${each.key}"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = 2
  threshold           = var.p99_latency_threshold_ms / 1000 # ALB reports in seconds
  treat_missing_data  = "notBreaching"

  namespace   = "AWS/ApplicationELB"
  metric_name = "TargetResponseTime"
  period      = 60
  statistic   = "p99"
  dimensions = {
    LoadBalancer = var.alb_arn_suffix
  }

  alarm_actions = [aws_sns_topic.alerts.arn]
  ok_actions    = [aws_sns_topic.alerts.arn]

  tags = {
    Service     = each.key
    Environment = var.environment
  }
}

# ── CloudWatch Alarms — CPU Utilization ──────────────────────────────────────

resource "aws_cloudwatch_metric_alarm" "cpu_utilization" {
  for_each = toset(var.services)

  alarm_name          = "${var.name_prefix}-${each.key}-cpu-utilization"
  alarm_description   = "CPU utilization > ${var.cpu_utilization_threshold_percent}% for ${each.key}"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = 3
  threshold           = var.cpu_utilization_threshold_percent
  treat_missing_data  = "notBreaching"

  namespace   = "ContainerInsights"
  metric_name = "pod_cpu_utilization"
  period      = 60
  statistic   = "Average"
  dimensions = {
    ClusterName = var.eks_cluster_name
    Namespace   = "linkedin-clone"
    PodName     = each.key
  }

  alarm_actions = [aws_sns_topic.alerts.arn]
  ok_actions    = [aws_sns_topic.alerts.arn]

  tags = {
    Service     = each.key
    Environment = var.environment
  }
}

# ── CloudWatch Dashboard ──────────────────────────────────────────────────────

locals {
  # Build one row of widgets per service: request count, p99 latency, error rate, JVM memory
  dashboard_widgets = flatten([
    for idx, svc in var.services : [
      # Request Count
      {
        type   = "metric"
        x      = 0
        y      = idx * 6
        width  = 6
        height = 6
        properties = {
          title  = "${svc} — Request Count"
          view   = "timeSeries"
          region = data.aws_region.current.name
          metrics = [
            ["AWS/ApplicationELB", "RequestCount",
              "LoadBalancer", var.alb_arn_suffix,
              { stat = "Sum", period = 60, label = "Requests/min" }
            ]
          ]
        }
      },
      # p99 Latency
      {
        type   = "metric"
        x      = 6
        y      = idx * 6
        width  = 6
        height = 6
        properties = {
          title  = "${svc} — p99 Latency (s)"
          view   = "timeSeries"
          region = data.aws_region.current.name
          metrics = [
            ["AWS/ApplicationELB", "TargetResponseTime",
              "LoadBalancer", var.alb_arn_suffix,
              { stat = "p99", period = 60, label = "p99 latency" }
            ]
          ]
          annotations = {
            horizontal = [{ value = var.p99_latency_threshold_ms / 1000, label = "Threshold", color = "#ff0000" }]
          }
        }
      },
      # Error Rate
      {
        type   = "metric"
        x      = 12
        y      = idx * 6
        width  = 6
        height = 6
        properties = {
          title  = "${svc} — 5xx Error Count"
          view   = "timeSeries"
          region = data.aws_region.current.name
          metrics = [
            ["AWS/ApplicationELB", "HTTPCode_Target_5XX_Count",
              "LoadBalancer", var.alb_arn_suffix,
              { stat = "Sum", period = 60, label = "5xx errors" }
            ]
          ]
        }
      },
      # JVM Memory (via Container Insights / Prometheus)
      {
        type   = "metric"
        x      = 18
        y      = idx * 6
        width  = 6
        height = 6
        properties = {
          title  = "${svc} — JVM Heap Used (bytes)"
          view   = "timeSeries"
          region = data.aws_region.current.name
          metrics = [
            ["ContainerInsights/Prometheus", "jvm_memory_used_bytes",
              "ClusterName", var.eks_cluster_name,
              "Namespace", "linkedin-clone",
              "pod", svc,
              "area", "heap",
              { stat = "Average", period = 60, label = "Heap used" }
            ]
          ]
        }
      }
    ]
  ])
}

resource "aws_cloudwatch_dashboard" "main" {
  dashboard_name = "${var.name_prefix}-services"

  dashboard_body = jsonencode({
    widgets = local.dashboard_widgets
  })
}
