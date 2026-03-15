variable "name_prefix" {
  type = string
}

variable "environment" {
  type = string
}

variable "rds_endpoint" {
  type = string
}

variable "rds_databases" {
  type = list(string)
}

variable "redis_endpoint" {
  type = string
}

variable "msk_brokers" {
  type = string
}
