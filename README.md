# Equilym Pathology Management System

A full-stack Pathology Management System built with **Angular 20**, **Spring Boot 3.5 (Java 17)**, **Spring Data JPA / Hibernate**, and **MySQL**. Spring Boot serves both the REST API and the production Angular bundle on a single port.

## Implemented Features

1. **Test Master (`#master`)**
   - Create and update pathology tests (`name`, `code`, `sampleType`, `normalRange`, `price`).
   - List existing tests sorted alphabetically, with edit and delete support (protected against deleting tests referenced by orders).
   - Search tests by name (case-insensitive partial match) with instant clear/reset.
2. **Test Orders (`#orders`)**
   - Create patient test orders (`patientName`, `phone`, `testId`, `orderDate`).
   - Automatically generate unique order numbers (`LAB-000001`, `LAB-000002`, ...) derived from the persisted database primary key.
   - List today's orders (using the configured lab time zone, default `Asia/Kolkata`) with filtering by order number, patient name, or phone, and click-through links to Result Entry.
3. **Result Entry (`#results`)**
   - Select any pending test order (via dropdown or direct `#results/{id}` link from Today's orders).
   - Enter test result value and optional technician notes.
   - Mark orders as `COMPLETED` atomically (using pessimistic locking + unique `order_id` constraint to prevent duplicate submissions).
   - View and search completed results for any completed order.
   - Download a formatted **PDF laboratory report** (`pathology-report-{orderNumber}.pdf`) for completed orders (blocked for pending orders).

---

## Prerequisites

- **JDK 17** (verified with OpenJDK 17)
- **Docker Desktop** (recommended for local MySQL 8.4) **or** a local **MySQL 8.x** installation
- **Node.js 20+ / 22+** and **npm** (only required for frontend development or rebuilding from source)
- **Python 3.10+** (optional, only for running `dev/seed_demo.py` or `tests/api_smoke.py`)

> **Note:** Maven (`mvnw.cmd`) and Angular CLI (`node_modules`) are managed locally by the project. Database credentials are never hardcoded and must be provided via `.env` or environment variables at runtime.

---

## Setup & Execution

### Option A: Run with Docker MySQL (Recommended)

1. **Create `.env` from `.env.example`** in the project root and set your chosen `MYSQL_USER`, `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD`, `DB_USER`, and `DB_PASSWORD` (`.env` is git-ignored).

2. **Start the MySQL 8.4 container**:
   ```powershell
   docker compose up -d
   docker compose ps
   ```
   Wait until the `equilym-pathology-mysql` container reports `(healthy)`. Data persists in the `mysql_data` Docker volume across container and backend restarts.

3. **Load environment variables and launch the Spring Boot JAR** in PowerShell:
   ```powershell
   Get-Content .\.env | ForEach-Object {
     if ($_ -match '^\s*([^#][^=]+)=(.*)$') {
       [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), 'Process')
     }
   }
   java -jar .\pathology-lab.jar
   ```
   Open [http://localhost:8080/](http://localhost:8080/). Hibernate (`spring.jpa.hibernate.ddl-auto=update`) automatically creates the `pathology_tests`, `test_orders`, and `test_results` tables on startup.

---

### Option B: Run with Your Local MySQL Server

1. **Create the database schema** in MySQL:
   ```sql
   CREATE DATABASE IF NOT EXISTS pathology_lab;
   ```
   Ensure your MySQL user has table creation, alteration, and read/write privileges on `pathology_lab`.

2. **Set environment variables and launch the packaged JAR** in PowerShell (from the project root):
   ```powershell
   $env:DB_URL = 'jdbc:mysql://localhost:3306/pathology_lab'
   $env:DB_USER = Read-Host 'MySQL username'
   $env:DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'MySQL password' -AsSecureString)).Password
   java -jar .\pathology-lab.jar
   ```
   Optional overrides:
   - `SERVER_PORT` (default: `8080`)
   - `LAB_ZONE` (default: `Asia/Kolkata`, controls the calendar date used for "Today's orders")
   - `LAB_NAME` (default: `Equilym Pathology Laboratory`, printed on generated PDF reports)

3. **Open the application** at [http://localhost:8080/](http://localhost:8080/). Hibernate (`spring.jpa.hibernate.ddl-auto=update`) automatically creates the `pathology_tests`, `test_orders`, and `test_results` tables on startup.

---

### Option C: Run with Portable MySQL ZIP (`Start-Demo.ps1`)

If you do not want to install MySQL as a Windows service, download and extract the **MySQL Community Server 8.4 Windows ZIP** (e.g., to `C:\tools\mysql-8.4.8-winx64`) and run:

```powershell
.\Start-Demo.ps1 -MySqlHome 'C:\tools\mysql-8.4.8-winx64'
```

This starts an isolated local MySQL instance on `127.0.0.1:33317` with fresh per-launch credentials, creates `pathology_lab`, and launches `pathology-lab.jar` on `http://127.0.0.1:8080/`. Keep the PowerShell window open while using the app; press `Ctrl+C` to shut down both the server and MySQL cleanly.

Optional flags: `-AppPort 8081 -DatabasePort 33319 -DataDirectory "$PWD\.demo-data"`.

---

### Option D: Run in Development Mode (Hot Reload)

1. **Start the Spring Boot backend** (PowerShell terminal 1):
   ```powershell
   $env:DB_URL = 'jdbc:mysql://localhost:3306/pathology_lab'
   $env:DB_USER = Read-Host 'MySQL username'
   $env:DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'MySQL password' -AsSecureString)).Password
   cd backend
   .\mvnw.cmd spring-boot:run
   ```

2. **Start the Angular dev server** (PowerShell terminal 2):
   ```powershell
   cd frontend
   npm.cmd ci
   npm.cmd start
   ```
   Open [http://localhost:4200/](http://localhost:4200/). `frontend/proxy.conf.json` forwards `/api/**` requests to `http://127.0.0.1:8080`.

---

## Build from Source

From the project root in PowerShell:

```powershell
cd frontend
npm.cmd ci
npm.cmd run build
cd ..\backend
.\mvnw.cmd -Pui clean package
cd ..
Copy-Item .\backend\target\pathology-lab-1.0.0.jar .\pathology-lab.jar -Force
```

---

## Testing & Verification

### 1. Backend Unit & WebMVC Tests (No MySQL required)
```powershell
cd backend
.\mvnw.cmd test
```
Runs `LabServiceTest` and `LabControllerTest` (validation, order number formatting, conflict handling, optional technician notes, and REST endpoints).

### 2. Frontend Type Check & Production Build
```powershell
cd frontend
.\node_modules\.bin\tsc.cmd --noEmit
npm.cmd run build
```

### 3. Live End-to-End API Smoke Suite (Requires running server + MySQL)
Against a disposable database instance:
```powershell
python .\tests\api_smoke.py --base http://127.0.0.1:8080
```
Checks catalogue CRUD, search, duplicate test codes (`409`), validation errors (`400`), unique order numbers, today's date filtering, referenced-test deletion protection (`409`), result entry, and concurrent completion requests (`201` + `409`).

### 4. Optional Demo Data Seeder
To populate realistic demonstration tests, orders (mixture of Pending and Completed for today), and completed results idempotently without modifying existing data:

- **Option 1 (Spring Boot `DemoDataSeeder` using existing services & repositories)**:
  Launch with `LAB_SEED_DEMO=true` (or `--lab.seed-demo=true`):
  ```powershell
  $env:LAB_SEED_DEMO = 'true'
  java -jar .\pathology-lab.jar
  ```
- **Option 2 (REST API Python seeder)**:
  With the server running, run:
  ```powershell
  python .\dev\seed_demo.py --base http://127.0.0.1:8080
  ```

---

## REST API Reference

| Method & Endpoint | Purpose |
|---|---|
| `GET /api/lab-date` | Current calendar date in the configured `LAB_ZONE` |
| `GET /api/tests?name=term` | List all tests or search by test name (case-insensitive) |
| `POST /api/tests` | Add a test (`name`, `code`, `sampleType`, `normalRange`, `price`) |
| `PUT /api/tests/{id}` | Update an existing test |
| `DELETE /api/tests/{id}` | Delete an unused test (`409` if referenced by any order) |
| `POST /api/orders` | Create an order (`patientName`, `phone`, `testId`, `orderDate`) |
| `GET /api/orders/today` | List orders where `orderDate` matches today's lab date |
| `GET /api/orders?status=PENDING` | List orders filtered by `PENDING` or `COMPLETED` (all orders if `status` is omitted) |
| `GET /api/orders/{id}` | Get order details and generated `orderNumber` |
| `POST /api/orders/{id}/result` | Save `resultValue` and optional `technicianNotes`, marking order `COMPLETED` |
| `GET /api/orders/{id}/result` | Fetch saved result details and completion timestamp |
| `GET /api/orders/{id}/report` | Download formatted PDF report for a `COMPLETED` order (`409` if `PENDING`) |

---

## Code & Functional Flow Overview

- **Frontend (`frontend/src/app/`)**:
  - `main.ts` & `shell.html`: Hash-based navigation across `#master`, `#orders`, and `#results` (`#results/{id}`).
  - `api.ts` & `screen.ts`: Centralized `HttpClient` service (`LabApi`) and shared `Screen` base class managing loading (`busy`), success (`notice`), and error (`error`) states.
  - `master.ts`, `orders.ts`, `results.ts`: Feature screens for Test Master, Test Orders, and Result Entry.
- **Backend (`backend/src/main/java/com/equilym/lab/`)**:
  - `controller/LabController.java`: REST endpoints with Jakarta Bean Validation (`@Valid`).
  - `service/LabService.java`: Transactional business logic, pessimistic row locking (`lockById`) on result completion, and conflict checks.
  - `entity/` & `repository/`: JPA entities (`PathologyTest`, `TestOrder`, `TestResult`) mapped to MySQL tables (`pathology_tests`, `test_orders`, `test_results`) with Spring Data JPA repositories.
  - `exception/ApiErrors.java`: Global `@RestControllerAdvice` returning consistent `{ "message": "..." }` error responses.
