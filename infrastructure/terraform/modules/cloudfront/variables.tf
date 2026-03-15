variable "name_prefix" {
  type = string
}

variable "domain_name" {
  type    = string
  default = ""
}

variable "certificate_arn" {
  type    = string
  default = ""
}

variable "s3_media_bucket_id" {
  type = string
}

variable "s3_media_bucket_domain" {
  type = string
}

variable "frontend_bucket_id" {
  type = string
}

variable "frontend_bucket_domain" {
  type = string
}

variable "waf_web_acl_arn" {
  type    = string
  default = ""
}
