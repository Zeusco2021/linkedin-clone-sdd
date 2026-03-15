terraform {
  required_version = ">= 1.6.0"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
    kubernetes = {
      source  = "hashicorp/kubernetes"
      version = "~> 2.24"
    }
    helm = {
      source  = "hashicorp/helm"
      version = "~> 2.12"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.6"
    }
  }

  backend "s3" {
    # Configure via -backend-config or environment variables
    # bucket         = "linkedin-clone-terraform-state"
    # key            = "linkedin-clone/terraform.tfstate"
    # region         = "us-east-1"
    # dynamodb_table = "linkedin-clone-terraform-locks"
    # encrypt        = true
  }
}

provider "aws" {
  region = var.aws_region

  default_tags {
    tags = {
      Project     = "linkedin-clone"
      Environment = var.environment
      ManagedBy   = "terraform"
    }
  }
}
