# EOD batch failure checklist

Team: payments

## Symptoms

- End-of-day batch job fails or stalls
- Downstream reporting deadlines at risk

## Checks

1. Confirm upstream feed arrived.
2. Verify DB connectivity and pool health.
3. Review retry policy and last successful checkpoint.

## Recovery

1. Fix connectivity / pool issue first.
2. Re-run from last successful checkpoint.
3. Notify stakeholders if SLA is at risk.
