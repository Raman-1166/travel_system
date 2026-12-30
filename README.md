# Travel System

**Travel System** (`travel_system`) is a full-stack corporate travel and expense web application. Employees can request trips, plan day-by-day itineraries, upload expense receipts, and track reimbursements — while Managers, Finance, and Admins handle approvals, policies, user access, and reporting from dedicated role portals.

---

## Live Deployment

| Service | Platform | URL |
| :--- | :--- | :--- |
| **Frontend** | Vercel (SPA) | https://travel-system-red.vercel.app |
| **Privacy Policy** | Vercel (Public Route) | https://travel-system-red.vercel.app/privacy |
| **Backend API** | Render (Docker, Free Tier) | https://travel-system-backend-yfn1.onrender.com |
| **Health Check** | Render (Public Endpoint) | `GET` https://travel-system-backend-yfn1.onrender.com/api/auth/health (`200 OK`) |
| **Database** | Aiven Cloud (MySQL) | Managed MySQL over SSL (`sslMode=REQUIRED`) |

> **Free-tier notes:** Render free-tier containers spin down when idle (first request may take ~30–60s; the Axios client uses a `60000` ms timeout), and the local container filesystem (`file_uploads/`) is ephemeral across restarts/redeploys.

---

## Key Capabilities

- **Role-Based Access Control (4 Portals):** Separate dashboards and routes for `ADMIN`, `EMPLOYEE`, `MANAGER`, and `FINANCE`, backed by stateless JWT authentication and database-verified active-user checks on every request.
- **Email/Password + Google Sign-In:** Users can sign in with email and password or **Continue with Google** (Google OAuth 2.0 ID Token verified server-side via `GoogleIdTokenVerifier`; consent screen published **In production** with a public `/privacy` page). First-time Google users confirm their **Full Name** and choose their **Department**, start as **active `EMPLOYEE`** accounts, and receive a JWT immediately.
- **Self-Registration (Active by Default):** New users register via `/register` with strong password rules (trimmed, minimum 8 characters) and department options (`Admin`, `Employee`, `Manager`, `Finance`). Self-registered accounts always receive **`Role.EMPLOYEE`** regardless of selected department and start **active**; Admins can deactivate or reactivate any user anytime from **Users**.
- **Travel Request & Policy Pipeline:** Employees draft, edit, delete, and submit trip requests. Submissions are evaluated against all active travel policies (budget limits), flagged as `POLICY_VALIDATION` if over any active policy's limit, and routed through Manager review followed by Finance approval.
- **Trip Itineraries:** Approved trips support day-by-day itineraries (location, activity, hotel, notes) with ownership checks — only the trip owner can modify or progress the trip, while Managers, Finance, and Admins have read access for review.
- **Secure Multi-Expense & Receipt Handling:**
  - Supports multiple expenses per trip across `FOOD`, `STAY`, `TRANSPORT`, and `MISCELLANEOUS` while a trip is in progress, completed, or in legacy `EXPENSE_SUBMITTED` state.
  - Receipts accept **PDF, JPG, and PNG only**, validated by both file extension and magic-byte content headers, and stored under server-generated UUID filenames.
  - Direct static access to `/file_uploads/**` is blocked; receipts are streamed via `/api/expenses/{expenseId}/receipt` only to the expense owner, Manager, Finance, or Admin.
- **Accurate Reimbursement Tracking:** Partial reimbursements never prematurely close an unfinished trip. A trip is flagged `reimbursed = true` only when all non-rejected expenses are reimbursed, and transitions to `REIMBURSED` only once the trip is also completed.
- **Administration & Analytics:** User management (`All` / `Active` / `Inactive` tabs with one-click activate/deactivate), policy management, audit log history, and role-specific charts and reports.

---

## Architecture & Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Backend (`Backend/`)** | Java `17` (Eclipse Temurin), Spring Boot `4.0.6`, Spring Security, Spring Data JPA (Hibernate), Bean Validation, `jjwt 0.11.5`, `google-api-client 2.9.4`, `mysql-connector-j`, Lombok, Maven `3.9` |
| **Database** | Aiven MySQL (production, `sslMode=REQUIRED`) / MySQL `8.0+` (local) |
| **Frontend (`Frontend/`)** | React `19.2`, Vite `8.0`, Redux Toolkit `2.12`, React Router `7.15`, `@react-oauth/google 0.13`, Tailwind CSS `4.3`, Axios `1.16`, Recharts `3.8`, Lucide React `1.14`, React Hot Toast `2.6`, ESLint `10.3` |
| **Auth & Security** | Stateless JWT, BCrypt password hashing, Google OAuth 2.0 ID Token verification, env-configured CORS (`ALLOWED_ORIGINS`) |
| **Deployment & Hosting** | **Vercel** (Frontend SPA via `Frontend/vercel.json`), **Render** (Backend Docker via `render.yaml` + multi-stage `Backend/Dockerfile`), **Aiven** (MySQL), **GitHub** (`Raman-1166/travel_system`) |
| **Testing** | JUnit 5 + Mockito (`EmployeeSecurityAndValidationTest`, `ExpenseFlowTest`, `GoogleAuthTest`, `ReceiptUploadSecurityTest`, `TravelManagementSystemApplicationTests`) |

---

## Repository Layout

```text
travel_system/
├── .gitignore
├── README.md
├── render.yaml                        # Render Blueprint (Docker web service)
├── Backend/
│   ├── Dockerfile                     # Multi-stage Maven + Eclipse Temurin 17 JRE (non-root)
│   ├── .dockerignore
│   ├── mvnw, mvnw.cmd, pom.xml
│   ├── file_uploads/.gitkeep          # Runtime receipts are gitignored
│   └── src/
│       ├── main/java/com/travel/
│       │   ├── config/                # SecurityConfig (CORS/JWT), FileUploadConfig, DataInitializer
│       │   ├── controller/            # Auth (incl. /health), Admin, Employee, Manager, Finance, Itinerary, Receipts, Policies, Audit
│       │   ├── dto/                   # Validated request/response models (no password leaks)
│       │   ├── entity/                # JPA entities (User, TravelRequest, Expense, Itinerary, TravelPolicy, AuditLog)
│       │   ├── enums/                 # Role, RequestStatus, ExpenseStatus, ExpenseCategory
│       │   ├── repository/            # Spring Data JPA repositories
│       │   ├── service/               # Core business rules, GoogleTokenVerifierService, receipt validation
│       │   └── util/                  # Env-backed JwtUtil & active-user JwtFilter
│       ├── main/resources/
│       │   └── application.properties
│       └── test/java/com/travel/      # Unit, security, and context tests
└── Frontend/
    ├── vercel.json                    # Vercel SPA rewrite to /index.html
    ├── package.json, vite.config.js, tailwind.config.js, eslint.config.js
    └── src/
        ├── app/store.js               # Redux store
        ├── components/auth/           # GoogleDetailsForm.jsx
        ├── components/layout/         # Navbar & role-specific sidebars
        ├── constants/departments.js   # Shared options: Admin, Employee, Manager, Finance
        ├── features/auth/             # Login, Google login & signup completion thunks/slice
        ├── layouts/                   # Shared dashboard shell
        ├── pages/
        │   ├── PrivacyPolicyPage.jsx  # Public /privacy route (for Google OAuth)
        │   ├── auth/                  # LoginPage, RegisterPage
        │   ├── admin/                 # Dashboard, Users, Policies, Requests, Approvals, Reports, Audit, Profile
        │   ├── employee/              # Dashboard, Requests, Itineraries, Expenses, Reimbursements, History, Profile
        │   ├── manager/               # Dashboard, Pending Approvals, Team Requests/History, Reports, Profile
        │   └── finance/               # Dashboard, Pending Approvals, Expenses, Reimbursements, Travel Requests, Reports, Profile
        ├── routes/ProtectedRoute.jsx  # Role-aware route guard
        ├── services/apiClient.js      # Axios instance (Bearer token, 60s cold-start timeout)
        └── utils/openReceipt.js       # Authenticated Blob receipt viewer
```

---

## Workflow Overview

### Trip Lifecycle
`DRAFT` → `SUBMITTED` / `POLICY_VALIDATION` → `MANAGER_REVIEW` → `FINANCE_REVIEW` → `FINANCE_APPROVED` → `ITINERARY_CREATED` → `TRAVEL_IN_PROGRESS` → `COMPLETED` → `REIMBURSED`

Requests can be `REJECTED`, `CANCELLED`, or `DISMISSED` during review. Expense submission and reimbursement progress independently per expense item (`SUBMITTED` → `FINANCE_APPROVED` / `REJECTED` → `REIMBURSED`), updating the parent trip's `expenseSubmitted` and `reimbursed` flags automatically.

---

## Environment Variables

### Backend (Render / Local)
| Variable | Required | Purpose |
| :--- | :--- | :--- |
| `SPRING_DATASOURCE_URL` | Yes | JDBC URL (`jdbc:mysql://localhost:3306/travel_management_system` locally; `jdbc:mysql://<host>:<port>/defaultdb?sslMode=REQUIRED` for Aiven) |
| `SPRING_DATASOURCE_USERNAME` | Yes | MySQL username (e.g., `avnadmin` on Aiven) |
| `SPRING_DATASOURCE_PASSWORD` | Yes | MySQL password |
| `JWT_SECRET` | Yes | Random signing secret (minimum 32 bytes; fails fast on startup if missing/short) |
| `ALLOWED_ORIGINS` | Yes (prod) | Comma-separated CORS origins with no trailing slash (e.g., `https://travel-system-red.vercel.app`) |
| `ADMIN_EMAIL` | Empty DB | Initial admin email used when seeding an empty database |
| `ADMIN_PASSWORD` | Empty DB | Initial admin password, min 8 characters (BCrypt-hashed; never overwrites an existing admin) |
| `GOOGLE_CLIENT_ID` | Google Auth | Google OAuth 2.0 Web Client ID for verifying ID tokens |
| `PORT` | No | HTTP port (defaults to `8080`; injected automatically by Render) |

### Frontend (Vercel / `Frontend/.env.local`)
Mark `VITE_*` variables as **Config** (not Secret) in Vercel because Vite bundles them into client JavaScript at build time:

| Variable | Purpose |
| :--- | :--- |
| `VITE_API_BASE_URL` | Backend API base URL **ending in `/api`** (e.g., `https://travel-system-backend-yfn1.onrender.com/api`; defaults to `http://localhost:8080/api`) |
| `VITE_GOOGLE_CLIENT_ID` | Google OAuth 2.0 Web Client ID (must match backend `GOOGLE_CLIENT_ID`) |

---

## Local Setup

### Prerequisites
- **Java 17** (`JAVA_HOME` pointing to JDK 17)
- **Node.js 20+** and npm
- **MySQL 8.0+** running on `localhost:3306`

### 1. Create the Database
```sql
CREATE DATABASE travel_management_system;
```
Tables are created automatically on startup (`spring.jpa.hibernate.ddl-auto=update`).

### 2. Set Backend Env Vars (PowerShell Example)
```powershell
$env:JAVA_HOME = "C:\path\to\jdk-17"
$env:SPRING_DATASOURCE_URL = "jdbc:mysql://localhost:3306/travel_management_system"
$env:SPRING_DATASOURCE_USERNAME = "root"
$env:SPRING_DATASOURCE_PASSWORD = "<your-mysql-password>"
$env:ALLOWED_ORIGINS = "http://localhost:5173"
$env:ADMIN_EMAIL = "<your-admin-email>"
$env:ADMIN_PASSWORD = "<strong-password-min-8-chars>"

$bytes = New-Object byte[] 48
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
```

### 3. Run the Backend
```powershell
cd Backend
.\mvnw.cmd spring-boot:run
```
Runs at `http://localhost:8080`. Health check: `GET http://localhost:8080/api/auth/health` → `200 OK`.

### 4. Run the Frontend
```powershell
cd Frontend
npm install
npm run dev
```
Runs at `http://localhost:5173`.

---

## Production Deployment Summary

1. **Aiven MySQL:** Create a MySQL service and convert its `mysql://` URI into JDBC format:
   `jdbc:mysql://<host>:<port>/defaultdb?sslMode=REQUIRED` (with username and password in separate env vars).
2. **Render (Backend):** Deploy `Raman-1166/travel_system` as a Blueprint (`render.yaml` builds `./Backend/Dockerfile`). Set all backend env vars above (`ALLOWED_ORIGINS` = live Vercel URL, no trailing `/`).
3. **Vercel (Frontend):** Import `Raman-1166/travel_system` with **Root Directory:** `Frontend` and **Framework Preset:** `Vite`. Add `VITE_API_BASE_URL` (must end with `/api`) and `VITE_GOOGLE_CLIENT_ID` as **Config** variables, then deploy.
4. **Google Cloud Console (OAuth):**
   - **Authorized JavaScript origins:** add your Vercel origin (e.g., `https://travel-system-red.vercel.app`, no trailing `/`).
   - **Branding:** set Homepage (`https://travel-system-red.vercel.app`) and Privacy Policy (`https://travel-system-red.vercel.app/privacy`).
   - **Audience:** publish app to **In production**.

---

## Running Tests & Builds

```powershell
# Backend unit & security regression tests (22 tests)
cd Backend
.\mvnw.cmd test "-Dtest=EmployeeSecurityAndValidationTest,ExpenseFlowTest,GoogleAuthTest,ReceiptUploadSecurityTest"

# Frontend lint & production build
cd Frontend
npm run lint
npm run build
```

---

## API Groups

| Base Path | Access | Purpose |
| :--- | :--- | :--- |
| `/api/auth/health` | Public | Health check (`GET`, returns `200 "OK"`) |
| `/api/auth/login`, `/api/auth/register`, `/api/auth/google`, `/api/auth/google/complete` | Public | Email/password login, self-registration (active `EMPLOYEE`), Google ID Token sign-in, and new Google user details completion (returns JWT) |
| `/api/admin/**` | `ADMIN` | Users, activate/deactivate toggle, policies, requests, reports, audit logs |
| `/api/employee/**` | `EMPLOYEE`, `ADMIN` | Own travel requests, expenses, dashboard, profile |
| `/api/manager/**` | `MANAGER` | Pending approvals, reviews, team history & activity, profile |
| `/api/finance/**` | `FINANCE` | Travel/expense approvals, reimbursements, financial reports |
| `/api/itinerary/**` | Owner (write); Owner / `MANAGER` / `FINANCE` / `ADMIN` (read) | Day-by-day plans, start & complete trip |
| `/api/expenses/{id}/receipt` | Owner / `MANAGER` / `FINANCE` / `ADMIN` | Authenticated receipt streaming (PDF/JPG/PNG) |
| `/api/policies` | Authenticated | View travel policies |

---

## Security Highlights

- Passwords stored using **BCrypt only** (no plain-text fallback) and excluded from all API JSON responses.
- `JWT_SECRET` is loaded strictly from the environment and validated on startup (fails fast if missing or under 32 bytes).
- Deactivated or deleted users are rejected on both login (`403`) and existing JWT usage (`401`).
- Self-registration and Google signup never accept a client-supplied `role` — new accounts are always `Role.EMPLOYEE` (only Admin can change roles).
- Ownership checks guard travel request editing/submission, itinerary changes, expense submission, and receipt access.
- CORS is restricted strictly to the origins configured via `ALLOWED_ORIGINS`.
- Multi-stage Docker runtime image runs as non-root user `appuser`.
