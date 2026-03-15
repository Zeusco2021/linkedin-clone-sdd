variable "name_prefix" {
  type = string
}

variable "vpc_id" {
  type = string
}

variable "private_subnet_ids" {
  type = list(string)
}

variable "eks_security_group_id" {
  type = string
}

variable "instance_type" {
  type = string
}

variable "broker_count" {
  type    = number
  default = 2
}

variable "kafka_version" {
  type    = string
  default = "3.5.1"
}
