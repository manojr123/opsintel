output "alb_url" {
  value       = "http://${aws_lb.api.dns_name}"
  description = "Public API base URL"
}

output "ecr_repository_url" {
  value = aws_ecr_repository.api.repository_url
}

output "rds_endpoint" {
  value = aws_db_instance.postgres.address
}

output "db_secret_arn" {
  value = aws_secretsmanager_secret.db.arn
}

output "runbooks_bucket" {
  value = aws_s3_bucket.runbooks.bucket
}

output "ecs_cluster" {
  value = aws_ecs_cluster.main.name
}

output "aws_region" {
  value = var.aws_region
}

output "aws_profile" {
  value = var.aws_profile
}
