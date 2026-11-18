variable "aws_region" {
  description = "OpsIntel project Region"
  type        = string
  default     = "ap-southeast-2"
}

variable "aws_profile" {
  description = "AWS CLI profile (Agent Toolkit login)"
  type        = string
  default     = "opsintel"
}

variable "project_name" {
  type    = string
  default = "opsintel"
}

variable "db_username" {
  type    = string
  default = "opsintel"
}

variable "container_image" {
  description = "ECR image URI including tag. Empty = skip ECS service until first push."
  type        = string
  default     = ""
}

variable "desired_count" {
  type    = number
  default = 1
}
