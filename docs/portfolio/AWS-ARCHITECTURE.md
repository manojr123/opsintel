# OpsIntel — AWS architecture (ephemeral deploy)

**Account:** `480227945115` · **Infra Region:** `ap-southeast-2` · **Bedrock Region:** `us-east-1`  
**Profile:** `opsintel` · **Captured:** 2026-11-25  

> ALB DNS / public IPs change after destroy. VPC CIDRs are fixed in `infra/network.tf`.

---

## 1. Architecture (simple)

```mermaid
flowchart LR
  U[Client] -->|HTTP :80| ALB[ALB<br/>opsintel-alb]
  ALB -->|:8080| APP[Fargate task<br/>UI + API<br/>10.40.2.18]
  APP -->|JDBC :5432| DB[(RDS Postgres<br/>opsintel-pg)]
  APP -->|Converse / Embed| BR[Bedrock<br/>us-east-1]
  ECR[ECR image] -.->|pull| APP
  SEC[Secrets Manager] -.->|DB password| APP
  APP --> LOGS[CloudWatch<br/>/ecs/opsintel]
```

**Read left → right:** Client → load balancer → container (**React UI + Spring API**) → database. Bedrock is AI; ECR/Secrets/Logs support the container.

- **UI:** `http://<alb-dns>/`  
- **API:** `http://<alb-dns>/api/...`

---

## 2. Same picture in ASCII (always readable)

```text
                         ap-southeast-2
  ┌─────────────────────────────────────────────────────────────┐
  │  VPC 10.40.0.0/16  (opsintel-vpc)                           │
  │                                                             │
  │   Internet                                                  │
  │      │                                                      │
  │      ▼                                                      │
  │   ┌──────────────────────────────────────┐                  │
  │   │  ALB  opsintel-alb  (:80)            │                  │
  │   │  DNS: opsintel-alb-1505113373...     │                  │
  │   │  IPs: 16.178.66.198 · 54.66.51.49    │                  │
  │   └──────────────────┬───────────────────┘                  │
  │                      │ forward :8080                        │
  │                      ▼                                      │
  │   Public 10.40.2.0/24 (AZ-b)                                │
  │   ┌──────────────────────────────────────┐                  │
  │   │  ECS Fargate  opsintel-api           │                  │
  │   │  React UI (/) + Spring API (/api)    │                  │
  │   │  IP 10.40.2.18:8080  (healthy)       │◄── ECR image     │
  │   │  0.5 vCPU / 1 GB                     │◄── Secrets (DB)  │
  │   └──────────────┬───────────────────────┘──► CloudWatch    │
  │                  │ JDBC :5432                               │
  │                  ▼                                          │
  │   Private 10.40.12.0/24                                     │
  │   ┌──────────────────────────────────────┐                  │
  │   │  RDS  opsintel-pg  (Postgres+vector) │                  │
  │   │  not public                          │                  │
  │   └──────────────────────────────────────┘                  │
  └─────────────────────────────────────────────────────────────┘
                         │
                         ▼  API calls
              Bedrock us-east-1
         Nova Lite (chat) + Titan (embed)
```

---

## 3. Network layout

```mermaid
flowchart TB
  VPC["VPC opsintel-vpc · 10.40.0.0/16"]

  VPC --> PUB["Public subnets<br/>10.40.1.0/24 AZ-a · 10.40.2.0/24 AZ-b<br/>ALB + Fargate task"]
  VPC --> PRIV["Private subnets<br/>10.40.11.0/24 AZ-a · 10.40.12.0/24 AZ-b<br/>RDS only"]
```

| Subnet | CIDR | AZ | Holds |
|--------|------|-----|--------|
| `opsintel-public-a` | `10.40.1.0/24` | `ap-southeast-2a` | ALB |
| `opsintel-public-b` | `10.40.2.0/24` | `ap-southeast-2b` | ALB + Fargate `10.40.2.18` |
| `opsintel-private-a` | `10.40.11.0/24` | `ap-southeast-2a` | RDS subnet group |
| `opsintel-private-b` | `10.40.12.0/24` | `ap-southeast-2b` | RDS |

---

## 4. Component inventory

| Layer | Name | Address / ID |
|-------|------|----------------|
| Edge | ALB `opsintel-alb` | `opsintel-alb-1505113373.ap-southeast-2.elb.amazonaws.com` |
| Edge | Public IPs | `16.178.66.198`, `54.66.51.49` |
| Compute | ECS `opsintel-cluster` / service `opsintel-api` | Fargate task `10.40.2.18:8080` |
| Image | ECR `opsintel-api` | `480227945115.dkr.ecr.ap-southeast-2.amazonaws.com/opsintel-api:latest` |
| Data | RDS `opsintel-pg` | `opsintel-pg.c7iccssggukb.ap-southeast-2.rds.amazonaws.com:5432` |
| Secret | `opsintel/db-7V2Up1` | injected as DB password |
| Logs | `/ecs/opsintel` | CloudWatch |
| Storage | S3 runbooks bucket | `opsintel-runbooks-20261125085211159000000002` |
| AI | Bedrock | Nova Lite + Titan Embed · `us-east-1` |
| Health | URL | http://opsintel-alb-1505113373.ap-southeast-2.elb.amazonaws.com/api/health |

---

## 5. Security groups

| SG | Inbound |
|----|---------|
| `opsintel-alb-sg` | `:80` from internet |
| `opsintel-ecs-sg` | `:8080` from ALB SG |
| `opsintel-rds-sg` | `:5432` from ECS SG |

---

## 6. Why no EC2?

Compute is **ECS on Fargate** (managed hosts). The EC2 console shows **0 instances**; the running app is the **ECS task** at `10.40.2.18`.

---

## IaC

Terraform: [`infra/`](../../infra/) · Deploy notes: [`docs/03-AWS-DEPLOY.md`](../03-AWS-DEPLOY.md)
