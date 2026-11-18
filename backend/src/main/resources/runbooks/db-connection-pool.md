# Database connection pool exhaustion

Team: payments

## Symptoms

- Logs contain `HikariPool - Connection is not available`
- Rising active DB sessions
- Timeouts in batch or API callers

## Checks

1. Query current session count on the database.
2. Compare pool `maximumPoolSize` with concurrent workers.
3. Look for connection leaks (sessions in idle in transaction).

## Recovery

1. Reduce concurrent batch workers.
2. Re-run the failed step.
3. Rolling restart only if pool remains saturated after worker reduction.

## Rollback

Restore previous worker count and pool settings.
