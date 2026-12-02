# OpsIntel documentation

Click any `.md` file on GitHub — Markdown is rendered as a readable page (headings, tables, images, Mermaid diagrams).

| Doc | What it covers |
|-----|----------------|
| [00-LEARNING-PATH.md](00-LEARNING-PATH.md) | Step-by-step build order (0→6) |
| [01-ARCHITECTURE.md](01-ARCHITECTURE.md) | App / agent / RAG design rules |
| [02-AGENT-CONTRACTS.md](02-AGENT-CONTRACTS.md) | Agent inputs/outputs and tool boundaries |
| [02-LOCAL-RUN.md](02-LOCAL-RUN.md) | Docker, Ollama, API, UI on your laptop |
| [03-AWS-DEPLOY.md](03-AWS-DEPLOY.md) | Terraform apply / image push / destroy · **Bedrock unlock** |
| [04-RESUME-AFTER-DESTROY.md](04-RESUME-AFTER-DESTROY.md) | **Next-day recreate** checklist (after destroy) |
| [../scripts/aws-redeploy.ps1](../scripts/aws-redeploy.ps1) | One-shot apply + build/push + scale ECS |
| [../scripts/aws-destroy.ps1](../scripts/aws-destroy.ps1) | Teardown (stop billing) |
| [../scripts/check-bedrock.ps1](../scripts/check-bedrock.ps1) | Probe Titan + Nova invoke (`TITAN_OK` / `NOVA_OK`) |
| [portfolio/AWS-ARCHITECTURE.md](portfolio/AWS-ARCHITECTURE.md) | Live AWS inventory + deployment diagrams |
| [portfolio/RESUME.md](portfolio/RESUME.md) | Resume bullets and evidence index |
| [portfolio/screenshots/](portfolio/screenshots/) | Screenshots used in the root README |

Start at the repo root [`README.md`](../README.md) for the overview, then dive into these docs for depth.
