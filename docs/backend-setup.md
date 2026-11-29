# Drops of Hope 2027 — Backend Setup Guide

Spring Boot REST API for the **Drops of Hope 2027** Blood Donation Campaign organized by **FCSC — SLIIT**.

## 1. Prerequisites

- **Java**: Java 17 LTS (`<java.version>17</java.version>` in `backend/pom.xml`)
- **Build Tool**: Apache Maven 3.9+ (or included Maven Wrapper `mvnw.cmd` / `./mvnw`)
- **Database**: PostgreSQL 18 (or PostgreSQL 15+)

## 2. Database Configuration

Create a PostgreSQL database named `doh_db` before starting the API server:

```sql
CREATE DATABASE doh_db;
```

Flyway is enabled (`classpath:db/migration`) and Hibernate runs in schema validation mode (`ddl-auto: validate`). Schema migrations will be added under `backend/src/main/resources/db/migration/` in subsequent steps.

## 3. Environment Variables

Never commit credentials or `.env` files to Git. Set the following variables in your shell or deployment environment:

| Variable | Default | Description |
| :--- | :--- | :--- |
| `SERVER_PORT` | `8081` | Backend HTTP port |
| `DB_HOST` | `localhost` | PostgreSQL host |
| `DB_PORT` | `5432` | PostgreSQL port |
| `DB_NAME` | `doh_db` | PostgreSQL database name |
| `DB_USERNAME` | `postgres` | PostgreSQL username |
| `DB_PASSWORD` | *(empty)* | PostgreSQL password (required when starting against PostgreSQL) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Comma-separated allowed frontend origins |

### PowerShell Example (Local Development)

```powershell
$env:DB_HOST="localhost"
$env:DB_PORT="5432"
$env:DB_NAME="doh_db"
$env:DB_USERNAME="postgres"
$env:DB_PASSWORD="<your-postgres-password>"
$env:CORS_ALLOWED_ORIGINS="http://localhost:5173"
```

## 4. Build & Test Commands

Run from `DOH/backend/`:

```powershell
# Compile project
.\mvnw.cmd clean compile

# Run tests
.\mvnw.cmd test
```

## 5. Starting the Backend

With PostgreSQL running and `doh_db` created:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

The API listens on `http://localhost:8081`.

## 6. Testing the Health Endpoint

### Application Health Endpoint

```powershell
Invoke-RestMethod http://localhost:8081/api/health
```

Expected JSON response (`200 OK`):

```json
{
  "status": "UP",
  "service": "Drops of Hope API"
}
```

### Spring Boot Actuator Health Endpoint

```powershell
Invoke-RestMethod http://localhost:8081/actuator/health
```

## 7. Brevo Transactional Email (SMTP) Setup

The notification system uses Brevo SMTP (`smtp-relay.brevo.com`, port `587`, `STARTTLS`) with sender display name `Drops of Hope 2027` and reads all credentials exclusively from environment variables (`BREVO_SMTP_LOGIN`, `BREVO_SMTP_KEY`, `MAIL_FROM_ADDRESS`). Never commit SMTP keys to Git.

Set credentials in PowerShell for the current terminal session (using masked input for the SMTP key):

```powershell
$env:BREVO_SMTP_LOGIN = "your-brevo-smtp-login@smtp-brevo.com"
$env:MAIL_FROM_ADDRESS = "your-verified-sender@yourdomain.lk"
$secureKey = Read-Host -Prompt "Enter BREVO_SMTP_KEY" -AsSecureString
$env:BREVO_SMTP_KEY = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
    [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureKey)
)
$secureKey.Dispose()
```

Optional overrides:
- `MAIL_FROM_NAME` (default: `Drops of Hope 2027`)
- `MAIL_REPLY_TO`
- `CAMPAIGN_SUPPORT_EMAIL` / `CAMPAIGN_SUPPORT_PHONE`
- `EMAIL_NOTIFICATIONS_ENABLED` (`true` / `false`)

If credentials are omitted in local development, startup succeeds cleanly and email jobs are safely recorded as `DELIVERY_DISABLED` without failing registrations or sending mail during startup.

## 8. Admin Account Bootstrap Setup

Admin accounts are stored in `admin_users` using BCrypt password hashes (`strength = 12`). Public admin registration endpoints do not exist.

To create the first admin account on startup cleanly without committing credentials to Git, set these environment variables once in PowerShell before starting the backend:

```powershell
$env:ADMIN_BOOTSTRAP_EMAIL = "admin@sliit.lk"
$env:ADMIN_BOOTSTRAP_NAME = "FCSC Organizer"
$secureAdminPw = Read-Host -Prompt "Enter initial ADMIN_BOOTSTRAP_PASSWORD (min 12 chars)" -AsSecureString
$env:ADMIN_BOOTSTRAP_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
    [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureAdminPw)
)
$secureAdminPw.Dispose()
```

Once created, remove `ADMIN_BOOTSTRAP_PASSWORD` from subsequent runs (`Remove-Item Env:ADMIN_BOOTSTRAP_PASSWORD`); `AdminBootstrapInitializer` skips initialization idempotently whenever `admin_users` already has an account.

## 9. Google Sheets Donor Export Configuration

To enable direct organizer sync from `/admin/donors` using a backend Google Service Account:

1. In Google Cloud Console, enable the **Google Sheets API** for your project.
2. Create a **Service Account** (no public permissions needed) and download its JSON key file outside the repository (never commit key files or credentials to Git).
3. Create a private Google Spreadsheet in the organizer Google account and share it (**Editor**) strictly with the service account email (`<name>@<project>.iam.gserviceaccount.com`). Never make the sheet public.
4. Set the backend environment variables in PowerShell before starting Spring Boot:

```powershell
$env:GOOGLE_SHEETS_ENABLED = "true"
$env:GOOGLE_SHEETS_SPREADSHEET_ID = "<spreadsheet-id-from-url>"
$env:GOOGLE_SHEETS_WORKSHEET_NAME = "Drops of Hope 2027 Donors"
$env:GOOGLE_SERVICE_ACCOUNT_JSON = "C:\secure-keys\doh-sheets-service-account.json"
```

Alternatively, for cloud deployments you can provide `GOOGLE_SERVICE_ACCOUNT_JSON_BASE64` instead of a file path. When credentials or `GOOGLE_SHEETS_SPREADSHEET_ID` are omitted, Google Sheets sync remains safely disabled in the UI while Excel `.xlsx` download continues working.

