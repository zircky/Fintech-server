# Personal Finance API

Backend for a single-user personal finance application. It supports wallets, income,
expenses, transfers, transaction history, monthly reports, settings and JSON backup.

## Run with Supabase

The application uses the `FinTech` Supabase PostgreSQL database by default.
Set its database password before starting:

```powershell
$env:SUPABASE_DB_PASSWORD = "<database-password>"
.\gradlew.bat bootRun
```

OpenAPI UI: `http://localhost:8080/swagger-ui.html`

Use the Transaction Pooler JDBC values from Supabase **Connect**. The endpoint
uses port `6543`:

```powershell
$env:SUPABASE_DB_URL = "<transaction-pooler-jdbc-url>"
$env:SUPABASE_DB_USERNAME = "<transaction-pooler-username>"
$env:SUPABASE_DB_PASSWORD = "<database-password>"
.\gradlew.bat bootRun
```

Do not commit the database password or service-role keys.

The Supabase configuration limits HikariCP to three connections because the
pooler has a shared client limit. Override `DB_POOL_MAX_SIZE`
only after increasing the Supabase pool size. Stop old backend processes before
restarting so their existing database sessions are released.

## Run with local PostgreSQL

```powershell
docker compose up -d
$env:SPRING_PROFILES_ACTIVE = "local"
.\gradlew.bat bootRun
```

## Test

```powershell
.\gradlew.bat test
```

PostgreSQL integration tests use Testcontainers and are skipped when Docker is unavailable.
