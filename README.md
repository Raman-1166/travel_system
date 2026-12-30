# Travel System

**Travel System** (`travel_system`) is a full-stack corporate travel and expense web application. Employees can request trips, plan day-by-day itineraries, upload expense receipts, and track reimbursements — while Managers, Finance, and Admins handle approvals, policies, user access, and reporting from dedicated role portals.

---

## Key Capabilities

- **Role-Based Access Control (4 Portals):** Separate dashboards and routes for `ADMIN`, `EMPLOYEE`, `MANAGER`, and `FINANCE`, backed by stateless JWT authentication and database-verified active-user checks on every request.
- **Email/Password + Google Sign-In:** Users can log in with email and password or **Continue with Google** (ID Token verified on the backend via Google's official `GoogleIdTokenVerifier`). First-time Google users confirm their **Full Name** and choose their **Department**, then start as **inactive `EMPLOYEE`** accounts waiting for Admin approval.
- **Controlled Self-Registration:** New users register via `/register` with a department dropdown and strong password rules (trimmed, minimum 8 characters). Every self-registered account starts as an **inactive `EMPLOYEE`** and stays blocked until an Admin activates it from the **Inactive** tab.
- **Travel Request & Policy Pipeline:** Employees draft, edit, delete, and submit trip requests. Submissions are checked against active travel policies (budget limits), flagged if over budget, and routed through Manager review followed by Finance approval.
- **Trip Itineraries:** Approved trips support day-by-day itineraries (location, activity, hotel, notes) with ownership checks — only the trip owner can modify or progress the trip, while Managers, Finance, and Admins have read access for review.
- **Secure Multi-Expense & Receipt Handling:**
  - Supports multiple expenses per trip across `FOOD`, `STAY`, `TRANSPORT`, and `MISCELLANEOUS` while a trip is in progress, completed, or in legacy `EXPENSE_SUBMITTED` state.
  - Receipts accept **PDF, JPG, and PNG only**, validated by both file extension and magic-byte content headers, and stored under server-generated UUID filenames.
  - Direct static access to `/file_uploads/**` is blocked; receipts are streamed via `/api/expenses/{expenseId}/receipt` only to the expense owner, Manager, Finance, or Admin.
- **Accurate Reimbursement Tracking:** Partial reimbursements never prematurely close an unfinished trip. A trip is flagged `reimbursed = true` only when all non-rejected expenses are reimbursed, and transitions to `REIMBURSED` only once the trip is also completed.
- **Administration & Analytics:** User management (`All` / `Active` / `Inactive` tabs with one-click activation), policy management, audit log history, and role-specific charts and reports.

---

## Architecture & Stack

| Layer | Technologies |
| :--- | :--- |
| **Backend (`Backend/`)** | Java 17, Spring Boot `4.0.6`, Spring Security, Spring Data JPA (Hibernate), Bean Validation, `jjwt 0.11.5`, `google-api-client 2.9.4`, Lombok, Maven |
| **Database** | MySQL `8.0+` |
| **Frontend (`Frontend/`)** | React `19`, Vite `8`, Redux Toolkit `2.12`, React Router `7.15`, `@react-oauth/google`, Tailwind CSS `4.3`, Axios `1.16`, Recharts `3.8`, Lucide React, React Hot Toast |
| **Testing** | JUnit 5 + Mockito (`ReceiptUploadSecurityTest`, `ExpenseFlowTest`, `GoogleAuthTest`) |

---

## Repository Layout

```text
travel_system/
├── .gitignore
├── README.md
├── Backend/
│   ├── mvnw, mvnw.cmd, pom.xml
│   ├── file_uploads/.gitkeep          # Runtime receipts are gitignored
│   └── src/
│       ├── main/java/com/travel/
│       │   ├── config/                # Security rules, CORS, startup admin seed
│       │   ├── controller/            # REST endpoints (Auth, Admin, Employee, Manager, Finance, Itinerary, Receipts, Policies, Audit)
│       │   ├── dto/                   # Validated request/response models (no password leaks)
│       │   ├── entity/                # JPA entities (User, TravelRequest, Expense, Itinerary, TravelPolicy, AuditLog)
│       │   ├── enums/                 # Role, RequestStatus, ExpenseStatus, ExpenseCategory
│       │   ├── repository/            # Spring Data JPA repositories
│       │   ├── service/               # Core business rules & file/expense validation
│       │   └── util/                  # Env-backed JWT utility & active-user JWT filter
│       ├── main/resources/
│       │   └── application.properties
│       └── test/java/com/travel/      # Regression & security unit tests
└── Frontend/
    ├── package.json, vite.config.js, tailwind.config.js, eslint.config.js
    └── src/
        ├── app/store.js               # Redux store
        ├── components/layout/         # Navbar & role-specific sidebars
        ├── constants/departments.js   # Shared department dropdown options
        ├── features/auth/             # Login thunk & auth state slice
        ├── layouts/                   # Shared dashboard shell
        ├── pages/                     # Screens for auth, admin, employee, manager, finance
        ├── routes/ProtectedRoute.jsx  # Role-aware route guard
        ├── services/apiClient.js      # Axios instance with Bearer token & error handling
        └── utils/openReceipt.js       # Authenticated Blob receipt viewer
```

---

## Workflow Overview

### Trip Lifecycle
`DRAFT` → `SUBMITTED` / `POLICY_VALIDATION` → `MANAGER_REVIEW` → `FINANCE_REVIEW` → `FINANCE_APPROVED` → `ITINERARY_CREATED` → `TRAVEL_IN_PROGRESS` → `COMPLETED` → `REIMBURSED`

Requests can be `REJECTED`, `CANCELLED`, or `DISMISSED` during review. Expense submission and reimbursement progress independently per expense item (`SUBMITTED` → `FINANCE_APPROVED` / `REJECTED` → `REIMBURSED`), updating the parent trip's `expenseSubmitted` and `reimbursed` flags automatically.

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

### 2. Configure Environment Variables (PowerShell)
Set your MySQL password and a random JWT signing secret (at least 32 bytes — required at startup):

```powershell
$env:JAVA_HOME = "C:\path\to\jdk-17"
$env:SPRING_DATASOURCE_PASSWORD = "<your-mysql-password>"

$bytes = New-Object byte[] 48
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
```

*(Optional)* Override the database URL with `SPRING_DATASOURCE_URL` or the frontend API base URL with `VITE_API_BASE_URL` (defaults to `http://localhost:8080/api`).

*(Optional — Google Sign-In)* Create a **Web application** OAuth Client ID in Google Cloud Console (Authorized JavaScript origin: `http://localhost:5173`), then set:
- Backend env var: `$env:GOOGLE_CLIENT_ID = "<your-google-client-id>"`
- Frontend env file (`Frontend/.env.local`): `VITE_GOOGLE_CLIENT_ID=<your-google-client-id>`

### 3. Run the Backend
```powershell
cd Backend
.\mvnw.cmd spring-boot:run
```
Runs at `http://localhost:8080`.

### 4. Run the Frontend
```powershell
cd Frontend
npm install
npm run dev
```
Runs at `http://localhost:5173`.

---

## Default Seeded Admin (First Run Only)

When the `users` table does not contain this email, startup seeds a single Admin account for local setup:

- **Email:** `admin@test.com`
- **Password:** `admin123`

*(Change or replace this credential before any shared or deployed environment.)*

---

## Running Tests & Builds

```powershell
# Backend unit & security regression tests
cd Backend
.\mvnw.cmd test "-Dtest=ReceiptUploadSecurityTest,ExpenseFlowTest,GoogleAuthTest"

# Frontend lint & production build
cd Frontend
npm run lint
npm run build
```

---

## API Groups

| Base Path | Access | Purpose |
| :--- | :--- | :--- |
| `/api/auth/login`, `/api/auth/register`, `/api/auth/google`, `/api/auth/google/complete` | Public | Email/password login, self-registration (inactive `EMPLOYEE`), Google ID Token sign-in, and new Google user details completion |
| `/api/admin/**` | `ADMIN` | Users, activation, policies, requests, reports, audit logs |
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
- Inactive or deleted users are rejected on both login (`403`) and existing JWT usage (`401`).
- Self-registration never accepts a client-supplied `role`.
- Ownership checks guard travel request editing/submission, itinerary changes, expense submission, and receipt access.
- CORS is restricted to `http://localhost:5173`.
