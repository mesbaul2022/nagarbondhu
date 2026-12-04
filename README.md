# NagarBondhu — Smart Waterlogging & Municipal Maintenance Complaint Management System

[![Java](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.4-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Spring Security](https://img.shields.io/badge/Spring%20Security-6%20(JWT%20%2B%20Form)-6DB33F?logo=springsecurity&logoColor=white)](https://spring.io/projects/spring-security)
[![Docker](https://img.shields.io/badge/Docker-Multi--Stage%20%2B%20Compose-2496ED?logo=docker&logoColor=white)](https://www.docker.com/)
[![Prometheus](https://img.shields.io/badge/Prometheus-Metrics-E6522C?logo=prometheus&logoColor=white)](https://prometheus.io/)
[![Grafana](https://img.shields.io/badge/Grafana-Dashboard-F46800?logo=grafana&logoColor=white)](https://grafana.com/)
[![GitHub Actions](https://img.shields.io/badge/GitHub%20Actions-CI%2FCD-2088FF?logo=githubactions&logoColor=white)](https://github.com/mesbaul2022/nagarbondhu/actions)

**NagarBondhu** is a production-structured municipal civic issue reporting, team dispatch, and resolution tracking platform built for **CSE 3220**. Citizens report urban hazards (waterlogging, blocked drainage, damaged roads, broken streetlights, waste accumulation, and water supply issues) with photo evidence, administrators assign specialized maintenance squads and monitor analytics, field maintenance leads execute status transitions with completion proof, and the public can track every ticket in real time without logging in.

---

## 1. Live Deployments & Tech Stack

### Deployment URLs

| Environment | Provider | Status | Live URL |
| --- | --- | --- | --- |
| **Primary Deployment (Render)** | Render + Managed PostgreSQL | Active via `cd.yml` hook | `<PASTE_YOUR_RENDER_URL_HERE>` |
| **Secondary Deployment (Koyeb + Neon PostgreSQL)** | Koyeb + Neon Serverless PostgreSQL | Active via `cd.yml` / Git push | `<PASTE_YOUR_KOYEB_URL_HERE>` |
| **API Documentation** | Springdoc OpenAPI / Swagger UI | Active locally & in cloud | `/swagger-ui.html` |
| **Public Tracking Portal** | Thymeleaf Server-Side View | Active without login | `/track` |

### Tech Stack

| Layer | Technology |
| --- | --- |
| **Language & Runtime** | Java 21 (`eclipse-temurin:21-jre-alpine` in Docker) |
| **Backend Framework** | Spring Boot 3.4.4 (`Web`, `Data JPA`, `Security`, `Validation`, `Actuator`) |
| **Authentication & AuthZ** | Spring Security 6 Dual Chain, BCrypt, JJWT `0.12.6` (15m JWT + 7d SHA-256 Refresh Token) |
| **Frontend & Visualization** | Thymeleaf + `thymeleaf-extras-springsecurity6` + Bootstrap 5 + Chart.js |
| **Database** | PostgreSQL 16 (`nagarbondhu_db` runtime / `nagarbondhu_test` integration tests) |
| **API Docs** | `springdoc-openapi-starter-webmvc-ui` `2.8.5` |
| **Observability** | Spring Boot Actuator + Micrometer Prometheus + Grafana auto-provisioned dashboards |
| **Testing** | JUnit 5 + Mockito (22 isolated unit tests) + MockMvc & PostgreSQL 16 (12 integration tests) |
| **Containerization & CI/CD** | Multi-stage `Dockerfile`, `docker-compose.yml`, GitHub Actions (`ci.yml` & `cd.yml`) |

---

## 2. User Roles, RBAC Mapping & Seeded Accounts

All authorization checks enforce **both** `@PreAuthorize("hasRole(...)")` at the controller/method boundary **and** resource-level ownership or team-membership verification inside the Protection Proxy (`ComplaintAccessProxy`) and service layers (`FeedbackService`, `MaintenanceService`, `NotificationService`).

### Role Mapping (`roles.role_name`)

| Database Enum (`RoleName`) | UI Display Name | Responsibilities & Permissions |
| --- | --- | --- |
| `ADMIN` | **Administrator** | Manage users (`GET/POST/PUT/PATCH/DELETE /api/v1/users/**`), manage maintenance teams and M:M staff assignments (`/api/v1/teams/**`), assign teams & update priority (`/api/v1/admin/**`), view Chart.js analytics dashboard (`/admin/dashboard`). |
| `SELLER` | **Maintenance Staff** | View complaints assigned to their maintenance teams (`GET /api/v1/maintenance/assigned`), transition work orders (`PENDING/REOPENED -> IN_PROGRESS -> RESOLVED`), upload completion photos (`/maintenance/dashboard`). |
| `BUYER` | **Resident** | Submit complaints with evidence images, edit/delete own `PENDING` complaints, reopen `RESOLVED` complaints, submit 1–5 star feedback, manage notifications (`/resident/dashboard`). |

### Seeded Demo Accounts (`DataSeeder.java`)

Seeded automatically on startup by [DataSeeder.java](src/main/java/com/nagarbondhu/config/DataSeeder.java) along with 3 default maintenance squads (`Drainage Rapid Unit`, `Road Repair Squad`, `Streetlight & Waste Team`):

| Role | Display Name | Email | Password |
| --- | --- | --- | --- |
| `ADMIN` | System Administrator | `admin@nagarbondhu.gov.bd` | `Admin@123` |
| `SELLER` | Drainage Maintenance Lead | `drainage.staff@nagarbondhu.gov.bd` | `Staff@123` |
| `SELLER` | Road Maintenance Lead | `road.staff@nagarbondhu.gov.bd` | `Staff@123` |
| `BUYER` | Citizen Reporter | `resident@nagarbondhu.gov.bd` | `Resident@123` |

---

## 3. System Architecture Diagram

```mermaid
flowchart TD
    Client["Browser / Postman / Swagger Client"] --> Security["Spring Security 6 Dual SecurityFilterChain"]

    subgraph SecurityLayer["Security & Authentication"]
        Security -->|"Order 1: /api/** (Stateless)"| JwtFilter["JwtAuthenticationFilter + JwtService"]
        Security -->|"Order 2: /** (Session)"| FormLogin["Form Login + Thymeleaf Security"]
    end

    JwtFilter --> RestControllers["REST Controllers (/api/v1/**)"]
    FormLogin --> WebControllers["Thymeleaf Web Controllers (/, /track, /resident, /maintenance, /admin)"]

    subgraph ApplicationLayer["Business Services & 5 GoF Design Patterns"]
        RestControllers --> Proxy["Protection Proxy: ComplaintAccessProxy"]
        WebControllers --> Proxy
        RestControllers --> Services["AuthService, UserService, AdminService, MaintenanceService, FeedbackService, NotificationService"]
        WebControllers --> Services
        Proxy --> ComplaintSvc["ComplaintServiceImpl"]
        ComplaintSvc --> Factory["Factory: ComplaintFactory"]
        Factory --> Singleton["Singleton: TrackingIdGenerator"]
        Factory --> Flyweight["Flyweight: CategoryMetadataFlyweightFactory"]
        ComplaintSvc --> Flyweight
        Services --> Adapter["Adapter: NotificationDispatcher -> InAppNotificationAdapter & EmailNotificationAdapter"]
    end

    ComplaintSvc --> Repos["9 Spring Data JPA Repositories"]
    Services --> Repos
    Adapter --> Repos
    Repos --> Postgres[("PostgreSQL 16 (11 Tables)")]

    ComplaintSvc --> Uploads[("Uploads Volume (/app/uploads)")]
    Actuator["Spring Boot Actuator (/actuator/prometheus)"] --> Prometheus["Prometheus (Scrape 10s)"]
    Prometheus --> Grafana["Grafana Auto-Provisioned Dashboard"]

    GitHub["GitHub Repository (main & develop)"] --> Actions["GitHub Actions (ci.yml & cd.yml)"]
    Actions -->|"Unit Tests + Integration Tests + Docker Build"| Cloud["Render (Primary) & Koyeb + Neon (Secondary)"]
```

---

## 4. Database ER Diagram (11 PostgreSQL Tables)

All 11 JPA entities under `com.nagarbondhu.entity` map to PostgreSQL 16 tables demonstrating **`1:M`**, **`M:1`**, **`M:M`**, and **`1:1`** relationships:

```mermaid
erDiagram
    roles {
        bigint id PK
        varchar role_name UK
    }

    users {
        bigint id PK
        varchar name
        varchar email UK
        varchar password
        varchar phone
        boolean active
        timestamp created_at
    }

    user_roles {
        bigint user_id PK,FK
        bigint role_id PK,FK
    }

    refresh_tokens {
        bigint id PK
        varchar token_hash UK
        bigint user_id FK
        timestamp expires_at
        boolean revoked
    }

    maintenance_teams {
        bigint id PK
        varchar team_name UK
        varchar category
        varchar contact_phone
        varchar zone
        boolean active
    }

    team_members {
        bigint team_id PK,FK
        bigint user_id PK,FK
    }

    complaints {
        bigint id PK
        varchar tracking_no UK
        varchar title
        text description
        varchar category
        varchar location
        varchar ward_no
        varchar status
        varchar priority
        bigint reporter_id FK
        bigint assigned_team_id FK
        timestamp created_at
        timestamp updated_at
        timestamp resolved_at
    }

    complaint_images {
        bigint id PK
        bigint complaint_id FK
        varchar image_url
        varchar image_type
        timestamp uploaded_at
    }

    complaint_history {
        bigint id PK
        bigint complaint_id FK
        bigint updated_by_id FK
        varchar old_status
        varchar new_status
        varchar remarks
        timestamp changed_at
    }

    notifications {
        bigint id PK
        bigint user_id FK
        bigint complaint_id FK
        varchar message
        boolean is_read
        timestamp created_at
    }

    feedback {
        bigint id PK
        bigint complaint_id UK,FK
        bigint user_id FK
        int rating
        text comment
        boolean issue_resolved_confirmed
        timestamp created_at
    }

    users ||--o{ user_roles : "M:M via user_roles"
    roles ||--o{ user_roles : "M:M via user_roles"
    users ||--o{ refresh_tokens : "1:M owns"
    users ||--o{ team_members : "M:M via team_members"
    maintenance_teams ||--o{ team_members : "M:M via team_members"
    users ||--o{ complaints : "1:M reports"
    maintenance_teams ||--o{ complaints : "1:M assigned"
    complaints ||--o{ complaint_images : "1:M attachments"
    complaints ||--o{ complaint_history : "1:M audit log"
    users ||--o{ complaint_history : "1:M authored by"
    users ||--o{ notifications : "1:M receives"
    complaints ||--o{ notifications : "1:M triggers"
    complaints ||--o| feedback : "1:1 rated"
    users ||--o{ feedback : "1:M submits"
```

---

## 5. Design Patterns Implemented (Lab Syllabus — 5 GoF Patterns)

All patterns reside in `com.nagarbondhu.pattern.*` with explicit Javadoc documenting their GoF category and participant roles:

| Pattern | Category | Implementation Files | GoF Roles & Why Applied |
| --- | --- | --- | --- |
| **Singleton** | Creational | [TrackingIdGenerator.java](src/main/java/com/nagarbondhu/pattern/singleton/TrackingIdGenerator.java)<br>[TrackingIdInitializer.java](src/main/java/com/nagarbondhu/config/TrackingIdInitializer.java) | **Singleton:** Thread-safe double-checked locking with `AtomicLong` generating unique `NB-<year>-%05d` tracking IDs; `syncCounter(long)` synchronizes with PostgreSQL at startup to prevent collisions across restarts. |
| **Factory** | Creational | [ComplaintFactory.java](src/main/java/com/nagarbondhu/pattern/factory/ComplaintFactory.java) | **Factory / Creator:** Centralizes `Complaint` instantiation by combining `TrackingIdGenerator.getInstance()` with Flyweight category defaults and enforcing initial `PENDING` status. |
| **Flyweight** | Structural | [CategoryMetadata.java](src/main/java/com/nagarbondhu/pattern/flyweight/CategoryMetadata.java)<br>[CategoryMetadataFlyweightFactory.java](src/main/java/com/nagarbondhu/pattern/flyweight/CategoryMetadataFlyweightFactory.java) | **ConcreteFlyweight & FlyweightFactory:** Caches immutable intrinsic category metadata (`displayName`, `defaultPriority`, `slaHours`, `badgeColor`) per `ComplaintCategory` in a `ConcurrentHashMap` for shared reuse. |
| **Proxy** | Structural | [ComplaintOperations.java](src/main/java/com/nagarbondhu/pattern/proxy/ComplaintOperations.java)<br>[ComplaintAccessProxy.java](src/main/java/com/nagarbondhu/pattern/proxy/ComplaintAccessProxy.java) | **Subject & Protection Proxy:** Guards `ComplaintServiceImpl` (`RealSubject`) by enforcing reporter/team/`ADMIN` read access, reporter/`ADMIN` ownership + `PENDING` status for edits/deletes, and `RESOLVED` status for reopens (`403`/`409`). |
| **Adapter** | Structural | [NotificationChannel.java](src/main/java/com/nagarbondhu/pattern/adapter/NotificationChannel.java)<br>[InAppNotificationAdapter.java](src/main/java/com/nagarbondhu/pattern/adapter/InAppNotificationAdapter.java)<br>[EmailNotificationAdapter.java](src/main/java/com/nagarbondhu/pattern/adapter/EmailNotificationAdapter.java)<br>[LegacyEmailClient.java](src/main/java/com/nagarbondhu/pattern/adapter/LegacyEmailClient.java)<br>[NotificationDispatcher.java](src/main/java/com/nagarbondhu/pattern/adapter/NotificationDispatcher.java) | **Target, Adapters, Adaptee & Client:** Unifies PostgreSQL in-app notifications (`NotificationRepository`) and `LegacyEmailClient.sendPlainEmail(...)` behind `NotificationChannel` so services dispatch alerts cleanly across all channels. |

---

## 6. REST API Endpoint Reference

Interactive OpenAPI 3 / Swagger UI is available at **`/swagger-ui.html`** (configured in [OpenApiConfig.java](src/main/java/com/nagarbondhu/config/OpenApiConfig.java) with Bearer JWT support).

### `AuthController` (`/api/v1/auth`)

| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `POST` | `/api/v1/auth/register` | Public | Register a new `BUYER` resident account (`201 Created` + JWT & refresh token) |
| `POST` | `/api/v1/auth/login` | Public | Authenticate with email/password (`200 OK` + JWT & refresh token) |
| `POST` | `/api/v1/auth/refresh` | Public | Rotate valid SHA-256 refresh token and issue new access token |
| `POST` | `/api/v1/auth/logout` | Authenticated | Revoke refresh token and clear security context (`204 No Content`) |

### `UserController` (`/api/v1/users`)

| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/api/v1/users/me` | Authenticated | Get currently logged-in user's profile |
| `PUT` | `/api/v1/users/me` | Authenticated | Update own name and phone number |
| `GET` | `/api/v1/users` | `ADMIN` | List all registered users |
| `POST` | `/api/v1/users` | `ADMIN` | Create a user with assigned roles (`201 Created`) |
| `GET` | `/api/v1/users/{id}` | `ADMIN` | Retrieve user details by ID |
| `PUT` | `/api/v1/users/{id}` | `ADMIN` | Update user profile, password, or roles |
| `PATCH` | `/api/v1/users/{id}/status` | `ADMIN` | Activate or deactivate a user account |
| `DELETE` | `/api/v1/users/{id}` | `ADMIN` | Delete user and associated refresh tokens (`204 No Content`) |

### `ComplaintController` (`/api/v1/complaints`)

| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `POST` | `/api/v1/complaints` | `BUYER` | Create complaint via `ComplaintFactory` & log initial `PENDING` history (`201 Created`) |
| `GET` | `/api/v1/complaints` | `BUYER` | List logged-in resident's own complaints |
| `GET` | `/api/v1/complaints/{id}` | `BUYER`, `SELLER`, `ADMIN` | Get complaint details (Proxy allows reporter, assigned team member, or `ADMIN`) |
| `PUT` | `/api/v1/complaints/{id}` | `BUYER` | Update complaint via `ComplaintAccessProxy` (owner/`ADMIN` & `PENDING` status only) |
| `DELETE` | `/api/v1/complaints/{id}` | `BUYER` | Delete complaint via `ComplaintAccessProxy` (owner/`ADMIN` & `PENDING` status only, `204`) |
| `POST` | `/api/v1/complaints/{id}/images` | `BUYER` | Upload `EVIDENCE` image (`.jpg`, `.jpeg`, `.png`, `.webp` up to 5MB, `201 Created`) |
| `POST` | `/api/v1/complaints/{id}/reopen` | `BUYER` | Reopen `RESOLVED` complaint (`RESOLVED -> REOPENED`) via `ComplaintAccessProxy` |
| `GET` | `/api/v1/complaints/track/{trackingNo}` | Public | Public tracking payload with status, assigned team, images, and `complaint_history` |

### `MaintenanceTeamController` (`/api/v1/teams`)

| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/api/v1/teams` | `ADMIN` | List all maintenance teams |
| `POST` | `/api/v1/teams` | `ADMIN` | Create a maintenance team (`201 Created`) |
| `GET` | `/api/v1/teams/{id}` | `ADMIN` | Get maintenance team with assigned `SELLER` members |
| `PUT` | `/api/v1/teams/{id}` | `ADMIN` | Update team name, category, zone, contact phone, or active state |
| `DELETE` | `/api/v1/teams/{id}` | `ADMIN` | Delete maintenance team (`204 No Content`) |
| `POST` | `/api/v1/teams/{id}/members/{userId}` | `ADMIN` | Add a `SELLER` user to `team_members` (`409` if user lacks `SELLER` role) |
| `DELETE` | `/api/v1/teams/{id}/members/{userId}` | `ADMIN` | Remove user from `team_members` |

### `AdminController` (`/api/v1/admin`)

| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/api/v1/admin/complaints` | `ADMIN` | Filter complaints by optional `status`, `category`, `priority`, and `wardNo` |
| `POST` | `/api/v1/admin/complaints/{id}/assign` | `ADMIN` | Assign maintenance team, log `ComplaintHistory`, and dispatch notifications |
| `PATCH` | `/api/v1/admin/complaints/{id}/priority` | `ADMIN` | Update complaint priority and log `ComplaintHistory` |
| `GET` | `/api/v1/admin/dashboard` | `ADMIN` | Return aggregated counts, category/status maps, top areas, monthly stats, team metrics, and avg resolution hours |

### `MaintenanceController` (`/api/v1/maintenance`)

| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/api/v1/maintenance/assigned` | `SELLER` | List complaints assigned to any team containing the authenticated `SELLER` |
| `PATCH` | `/api/v1/maintenance/complaints/{id}/status` | `SELLER` | Enforce team membership (`403`) & transition `PENDING/REOPENED -> IN_PROGRESS -> RESOLVED` (`409` if invalid) |
| `POST` | `/api/v1/maintenance/complaints/{id}/completion-image` | `SELLER` | Upload `COMPLETION` photo (`201 Created`) after team membership check |

### `FeedbackController` (`/api/v1/feedback`) & `NotificationController` (`/api/v1/notifications`)

| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `POST` | `/api/v1/feedback` | `BUYER` | Submit 1–5 star rating, comment, and `issueResolvedConfirmed` on own `RESOLVED` complaint (`201`) |
| `GET` | `/api/v1/feedback/complaint/{complaintId}` | Authenticated | Retrieve feedback DTO for a complaint |
| `GET` | `/api/v1/notifications` | Authenticated | List current user's notifications and `unreadCount` |
| `PATCH` | `/api/v1/notifications/{id}/read` | Authenticated | Mark own notification as read (owner check enforced) |

*(Thymeleaf UI routes are served by `AuthWebController`, `ResidentWebController`, `MaintenanceWebController`, and `AdminWebController` at `/`, `/login`, `/register`, `/profile`, `/track`, `/track/{trackingNo}`, `/resident/dashboard`, `/maintenance/dashboard`, and `/admin/dashboard`.)*

---

## 7. Automated Testing & Engineering Workflow Proof

The test suite comprises **22 isolated unit tests** (`com.nagarbondhu.unit`, `@ExtendWith(MockitoExtension.class)`) and **12 MockMvc + PostgreSQL integration tests** (`com.nagarbondhu.integration`, `@SpringBootTest` + `test` profile), totaling **34 core tests** (plus [NagarBondhuSanityTest.java](src/test/java/com/nagarbondhu/NagarBondhuSanityTest.java)). See [TESTING_WORKFLOW.md](TESTING_WORKFLOW.md) for full details.

### Test Suite Breakdown (22 Unit + 12 Integration = 34 Tests)

| Layer | Test Class | Count | Coverage Summary |
| --- | --- | --- | --- |
| **Unit** | [AuthServiceTest.java](src/test/java/com/nagarbondhu/unit/AuthServiceTest.java) | 4 | Resident registration BCrypt + `BUYER` role, duplicate email conflict, login tokens, expired/revoked refresh rejection |
| **Unit** | [UserServiceTest.java](src/test/java/com/nagarbondhu/unit/UserServiceTest.java) | 3 | User block/status toggle, `ResourceNotFoundException` on missing ID, ordered token + user deletion |
| **Unit** | [ComplaintServiceTest.java](src/test/java/com/nagarbondhu/unit/ComplaintServiceTest.java) | 5 | `ComplaintFactory` + initial `PENDING` history, tracking timeline sorting, missing ID 404, `PENDING` update, `RESOLVED -> REOPENED` |
| **Unit** | [DesignPatternsUnitTest.java](src/test/java/com/nagarbondhu/unit/DesignPatternsUnitTest.java) | 3 | `TrackingIdGenerator` Singleton uniqueness, `CategoryMetadataFlyweightFactory` instance reuse (`assertSame`), `ComplaintAccessProxy` 409/403 guards |
| **Unit** | [AdminServiceTest.java](src/test/java/com/nagarbondhu/unit/AdminServiceTest.java) | 3 | Team assignment + `NotificationDispatcher` fan-out, priority update + history, dashboard aggregation metrics |
| **Unit** | [MaintenanceServiceTest.java](src/test/java/com/nagarbondhu/unit/MaintenanceServiceTest.java) | 2 | Assigned `SELLER` `PENDING -> IN_PROGRESS -> RESOLVED` transitions (`resolvedAt`), unassigned `SELLER` 403 block |
| **Unit** | [FeedbackServiceTest.java](src/test/java/com/nagarbondhu/unit/FeedbackServiceTest.java) | 2 | Owner 5-star feedback on `RESOLVED` complaint, rejection (`InvalidOperationException`) on `PENDING` complaint |
| **Integration** | [AuthControllerIntegrationTest.java](src/test/java/com/nagarbondhu/integration/AuthControllerIntegrationTest.java) | 3 | Full `register -> login -> refresh -> logout` flow, invalid password 401, deactivated user rejection |
| **Integration** | [AdminControllerIntegrationTest.java](src/test/java/com/nagarbondhu/integration/AdminControllerIntegrationTest.java) | 2 | `ADMIN` team assignment & dashboard analytics 200, `BUYER` accessing `/api/v1/admin/dashboard` 403 |
| **Integration** | [ComplaintControllerIntegrationTest.java](src/test/java/com/nagarbondhu/integration/ComplaintControllerIntegrationTest.java) | 4 | `BUYER` 201 create + PostgreSQL history, public `/track/{trackingNo}` 200, `SELLER` create 403, blank title 400 `fieldErrors` |
| **Integration** | [MaintenanceControllerIntegrationTest.java](src/test/java/com/nagarbondhu/integration/MaintenanceControllerIntegrationTest.java) | 2 | Assigned `SELLER` `PATCH` status 200 + PostgreSQL notification persisted, unassigned `SELLER` 403 |
| **Integration** | [FeedbackControllerIntegrationTest.java](src/test/java/com/nagarbondhu/integration/FeedbackControllerIntegrationTest.java) | 1 | Full E2E lifecycle: `BUYER` submit -> `ADMIN` assign -> `SELLER` `IN_PROGRESS` -> `RESOLVED` -> `BUYER` 5-star feedback & `GET` 200 |

### Lab Engineering Proof PRs (Red->Green TDD, Merge Conflict & 3 Integration Checkpoints)

| Milestone | Branch & PR | Author -> Reviewer | Defect / Scenario Demonstrated | Resolution Commit |
| --- | --- | --- | --- | --- |
| **Intentional Merge Conflict** | `feature/notifications-adapter` ([PR #6](https://github.com/mesbaul2022/nagarbondhu/pull/6)) | `YOswd` -> `SS-2020-2018` | Parallel edits from Phase 5A (`PR #5`) and Phase 5B collided on `ComplaintResponse.java` & `ComplaintServiceImpl.java`. | `c860aa6` / `92426c7`: Preserved all 4 Phase 5 fields (`feedbackRating`, `reopened`, `notificationCount`, `lastNotificationMessage`). |
| **Red -> Green Unit TDD** | `test/unit-complaint-patterns` ([PR #14](https://github.com/mesbaul2022/nagarbondhu/pull/14)) | `SS-2020-2018` -> `YOswd` | **Red (`f1b1366`):** `DesignPatternsUnitTest` failed when `ComplaintAccessProxy` lacked the `status != PENDING` edit check. | **Green (`a2f77ef`):** Restored `PENDING`-only guard; all 15 unit tests passed. |
| **Checkpoint #1 (Auth Filter)** | `test/integration-auth-admin` ([PR #16](https://github.com/mesbaul2022/nagarbondhu/pull/16)) | `mesbaul2022` -> `SS-2020-2018` | **22 Unit Pass / IT Fail (`0e68d03`):** `JwtAuthenticationFilter` omitted `"ROLE_"` prefix -> `MockMvc` failed with `403 Forbidden`. | **Fix (`8b4fc71`):** Prepended `"ROLE_"` when hydrating authorities. |
| **Checkpoint #2 (DB Constraint)** | `test/integration-complaint` ([PR #17](https://github.com/mesbaul2022/nagarbondhu/pull/17)) | `SS-2020-2018` -> `YOswd` | **22 Unit Pass / IT Fail (`5f341ed`):** 22-char `NAGARBONDHU-2026-00001` ID passed Mockito tests but failed PostgreSQL `VARCHAR(20)` (`DataIntegrityViolationException`). | **Fix (`a60c23d`):** Restored 13-char `NB-%d-%05d` format. |
| **Checkpoint #3 (JSON Contract)** | `test/integration-staff-e2e` ([PR #18](https://github.com/mesbaul2022/nagarbondhu/pull/18)) | `YOswd` -> `mesbaul2022` | **22 Unit Pass / IT Fail (`d4b5d5a`):** `StatusUpdateRequest` field renamed to `targetStatus` broke HTTP JSON payload `{"status":"IN_PROGRESS"}` (`400 Bad Request`). | **Fix (`9c5be29`):** Aligned DTO field back to `status`; all 34 tests green. |

---

## 8. Local Setup & Docker Run Instructions

### Option A: Full Stack via Docker Compose (Recommended)

1. **Create your local `.env` from `.env.example`** (never commit `.env`):
   ```bash
   cp .env.example .env
   ```
   *(On Windows PowerShell: `Copy-Item .env.example .env`)*
2. **Build and launch PostgreSQL 16, Spring Boot App, Prometheus, and Grafana:**
   ```bash
   docker compose up --build -d
   ```
3. **Verify health and stop when done:**
   ```bash
   curl http://localhost:8080/actuator/health
   docker compose down
   ```

| Service | Container Port | URL | Credentials / Notes |
| --- | --- | --- | --- |
| **NagarBondhu App** | `8080` (`${APP_PORT:-8080}`) | `http://localhost:8080` | Web UI & REST API |
| **Swagger UI** | `8080` | `http://localhost:8080/swagger-ui.html` | Interactive OpenAPI docs |
| **Actuator Health & Metrics** | `8080` | `http://localhost:8080/actuator/health`<br>`http://localhost:8080/actuator/prometheus` | Health details & Micrometer scrape target |
| **Prometheus** | `9090` | `http://localhost:9090` | Scrapes `app:8080/actuator/prometheus` every `10s` |
| **Grafana** | `3000` | `http://localhost:3000` | Credentials from `.env` (`GF_SECURITY_ADMIN_USER` / `GF_SECURITY_ADMIN_PASSWORD`) |

### Option B: Run Locally with Maven Wrapper & PostgreSQL 16

Ensure PostgreSQL 16 has `nagarbondhu_db` and `nagarbondhu_test` databases owned by `nagarbondhu_user` (matching `.env.example` / `application.yml`). By default, `application.yml` listens on `PORT:8081`:

```powershell
# Run application locally (defaults to http://localhost:8081)
./mvnw.cmd spring-boot:run

# Run isolated unit tests (22 tests)
./mvnw.cmd test -Dtest="com.nagarbondhu.unit.**.*Test"

# Run MockMvc + PostgreSQL integration tests (12 tests)
./mvnw.cmd test -Dtest="com.nagarbondhu.integration.**.*Test"

# Run full build and test suite
./mvnw.cmd clean test
```

---

## 9. Git Workflow, Conventional Commits & CI/CD Pipeline

### Branching & Review Policy
- **`main`**: Protected production branch; requires Pull Request review and passing CI status checks before merge.
- **`develop`**: Integration branch receiving all cross-reviewed feature, fix, test, CI, and documentation PRs.
- **Short-lived branches**: `feature/*`, `fix/*`, `test/*`, `ci/*`, `docs/*` — every commit uses Conventional Commits (`feat`, `fix`, `test`, `build`, `ci`, `docs`, `refactor`, `chore`), and PRs are reviewed and merged by a different team member via [pull_request_template.md](.github/pull_request_template.md).

### 3-Member Team Contribution Breakdown

| Member | GitHub Handle | Primary Ownership & Merged Pull Requests |
| --- | --- | --- |
| **Member 1** | `mesbaul2022` | Project scaffold, 11 PostgreSQL entities & exception handler (`#1`), Dual SecurityFilterChain + JWT/Refresh auth + User CRUD (`#2`), Auth/Layout UI & stabilization (`#7`, `#10`), Auth/User unit tests (`#13`), CI/CD workflows & PR template (`#11`, `#12`, `#21`), Auth/Admin integration tests + Checkpoint #1 (`#16`). |
| **Member 2** | `SS-2020-2018` | 4 GoF patterns (Singleton, Flyweight, Factory, Proxy) + Complaint CRUD & public tracking (`#3`), Feedback & Reopen API (`#5`), Public tracking & Resident dashboard UI (`#8`), Complaint/Pattern unit tests + Red->Green TDD (`#14`), Complaint integration tests + Checkpoint #2 (`#17`), Multi-stage Dockerfile & Docker Compose (`#19`), Comprehensive `README.md` (`Phase 10B`). |
| **Member 3** | `YOswd` | Maintenance Teams M:M CRUD, Admin analytics API & Staff workflow (`#4`), Adapter pattern notifications + Intentional merge conflict resolution (`#6`), Admin Chart.js & Staff UI (`#9`), Admin/Staff/Feedback unit tests (`#15`), Staff/E2E integration tests + `TESTING_WORKFLOW.md` + Checkpoint #3 (`#18`), Prometheus + Grafana observability (`#20`), Cloud deployment docs (`Phase 10C`). |

### GitHub Actions CI & CD Pipelines
- **CI ([ci.yml](.github/workflows/ci.yml)):** Runs on `push` and `pull_request` targeting `develop` or `main`. Executes **`unit-tests`** (22 Mockito tests) and **`integration-tests`** (12 MockMvc tests against a `postgres:16-alpine` service container) in parallel, publishes Markdown test summaries to `$GITHUB_STEP_SUMMARY`, and gates **`docker-build`** (`docker build -t nagarbondhu:ci .`).
- **CD ([cd.yml](.github/workflows/cd.yml)):** Runs on `push` to `main` (or `workflow_dispatch`). Executes **`verify-all-tests`** (`./mvnw -B clean test` against PostgreSQL 16) before **`deploy-production`**, which triggers `RENDER_DEPLOY_HOOK_URL` (primary) and optionally `KOYEB_DEPLOY_HOOK_URL` (secondary) via GitHub Repository Secrets.

---

## Monitoring & Observability

NagarBondhu ships with production-ready observability backed by **Spring Boot Actuator**, **Micrometer Prometheus**, and an **auto-provisioned Grafana dashboard**.

### 1. Spring Boot Actuator Endpoints

Configured in [application.yml](src/main/resources/application.yml) (`management.endpoints.web.exposure.include: health,info,metrics,prometheus`, `show-details: always`, and `percentiles-histogram.http.server.requests: true`) and permitted publicly in [SecurityConfig.java](src/main/java/com/nagarbondhu/security/SecurityConfig.java):

| Endpoint | Access | Purpose |
| --- | --- | --- |
| `GET /actuator/health` | Public | Liveness/readiness probe with PostgreSQL `db`, `diskSpace`, `ping`, and `ssl` component details (`200 OK` / `UP`). |
| `GET /actuator/metrics` | Authenticated | JSON index of all JVM, Tomcat, HikariCP, HTTP, and custom Micrometer metric names. |
| `GET /actuator/prometheus` | Public | OpenMetrics / Prometheus text exposition format scraped by Prometheus every `10s`. |

### 2. Custom Micrometer Business Metrics & Prometheus Scraping

- **Business Metric Recorder:** [ComplaintMetricsRecorder.java](src/main/java/com/nagarbondhu/config/ComplaintMetricsRecorder.java) registers two counters via `MeterRegistry`:
  - `nagarbondhu_complaints_created_total` (tagged with `category`, incremented inside `ComplaintServiceImpl.createComplaint`)
  - `nagarbondhu_complaints_resolved_total` (tagged with `team`, incremented inside `MaintenanceService.updateComplaintStatus` when transitioning to `RESOLVED`)
- **Prometheus Scrape Architecture:** [monitoring/prometheus/prometheus.yml](monitoring/prometheus/prometheus.yml) configures `scrape_interval: 10s` with job `nagarbondhu-app` targeting `app:8080` at `/actuator/prometheus` over the shared `nagarbondhu-net` Docker bridge network. The Prometheus UI and targets API are exposed on **port `9090`** (`http://localhost:9090` and `http://localhost:9090/api/v1/targets`).

### 3. Auto-Provisioned Grafana Dashboard (`http://localhost:3000`)

When running `docker compose up --build -d`, Grafana boots on **`http://localhost:3000`** with zero manual import steps:

1. **Datasource Provisioning:** [datasource.yml](monitoring/grafana/provisioning/datasources/datasource.yml) registers Prometheus (`http://prometheus:9090`) with `uid: prometheus` and `isDefault: true`.
2. **Dashboard Provider:** [dashboard.yml](monitoring/grafana/provisioning/dashboards/dashboard.yml) watches `/etc/grafana/provisioning/dashboards`.
3. **Pre-Built Dashboard:** [nagarbondhu-dashboard.json](monitoring/grafana/provisioning/dashboards/nagarbondhu-dashboard.json) loads **"NagarBondhu — System & Municipal Operations Dashboard"** (`uid: nagarbondhu-ops`), refreshing every `10s`. Sign in using `GF_SECURITY_ADMIN_USER` / `GF_SECURITY_ADMIN_PASSWORD` from `.env`.

#### Dashboard PromQL Panels (6 Panels)

| # | Panel Title | PromQL Expression | Metric Source |
| --- | --- | --- | --- |
| 1 | **HTTP Request Rate (req/s)** | `sum(rate(http_server_requests_seconds_count[1m]))` | Spring MVC / Actuator HTTP timer |
| 2 | **HTTP P95 Response Latency (s)** | `histogram_quantile(0.95, sum(rate(http_server_requests_seconds_bucket[5m])) by (le))` | Actuator percentile histogram (`http.server.requests`) |
| 3 | **JVM Heap Memory Used (MB)** | `sum(jvm_memory_used_bytes{area="heap"}) / 1024 / 1024` | Micrometer JVM memory binder |
| 4 | **HikariCP Active DB Connections** | `hikaricp_connections_active` | HikariCP connection pool metrics |
| 5 | **Complaints Created by Category** | `sum by (category) (nagarbondhu_complaints_created_total)` *(dashboard uses `nagarbondhu_complaints_created_total or nagarbondhu_complaints_total` for Spring Boot 3.4 Prometheus Client 1.x naming compatibility)* | `ComplaintMetricsRecorder.recordComplaintCreated` |
| 6 | **Complaints Resolved by Team** | `sum by (team) (nagarbondhu_complaints_resolved_total)` | `ComplaintMetricsRecorder.recordComplaintResolved` |

---

## Dual Cloud Deployment

NagarBondhu runs identically across both cloud providers using the multi-stage [Dockerfile](Dockerfile) (`eclipse-temurin:21-jre-alpine`, non-root user `nagarbondhu`, `PORT=8080`) with zero hardcoded secrets.

### 1. Environment Variables Matrix

| Variable | Render (Primary) | Koyeb + Neon (Secondary) | Notes |
| --- | --- | --- | --- |
| `PORT` | `8080` *(or Render injected `$PORT`)* | `8080` | Matched by `server.port: ${PORT:8081}` in [application.yml](src/main/resources/application.yml) |
| `DB_URL` | `jdbc:postgresql://<render-db-host>:5432/<db_name>` | `jdbc:postgresql://<neon-endpoint-host>/<db_name>?sslmode=require` | Neon **requires** `?sslmode=require` on the JDBC URL |
| `DB_USERNAME` | Render Managed PostgreSQL user | Neon role/user | Read from environment variable |
| `DB_PASSWORD` | Render Managed PostgreSQL password | Neon password | Stored as platform secret |
| `JWT_SECRET` | 32+ char HS256 secret | 32+ char HS256 secret | Never commit real secrets to Git |
| `JWT_EXPIRATION_MS` | `900000` | `900000` | 15-minute access token TTL |
| `JWT_REFRESH_EXPIRATION_MS` | `604800000` | `604800000` | 7-day SHA-256 refresh token TTL |
| `APP_UPLOAD_DIR` | `/app/uploads` | `/app/uploads` | Matches writable `/app/uploads` directory in [Dockerfile](Dockerfile) |

### 2. Primary Deployment — Render + Managed PostgreSQL

1. **Create Managed PostgreSQL on Render:** Provision a PostgreSQL 16 instance in Render and copy its internal/external host, database name, username, and password to construct `jdbc:postgresql://<render-db-host>:5432/<db_name>`.
2. **Create Docker Web Service on Render:**
   - Connect the GitHub repository (`main` branch) and choose **Runtime: Docker** (uses root [Dockerfile](Dockerfile)).
   - Disable auto-deploy if relying strictly on CI-gated deployments via GitHub Actions.
   - Add all environment variables from the matrix above under **Environment → Environment Variables**.
3. **Configure Healthcheck:** Set **Health Check Path** to `/actuator/health` (returns HTTP `200 OK` with `{"status":"UP"}`).
4. **Wire GitHub Actions Deploy Hook:** Copy the service's **Deploy Hook URL** from Render Settings and store it in GitHub Repository Secrets as `RENDER_DEPLOY_HOOK_URL`.

### 3. Secondary Deployment — Koyeb + Neon PostgreSQL

1. **Create Neon Serverless PostgreSQL Database:**
   - Provision a PostgreSQL 16 project in Neon and copy the connection parameters.
   - Format the JDBC URL **with TLS enforced**:
     ```text
     jdbc:postgresql://<neon-host>.aws.neon.tech/nagarbondhu_db?sslmode=require
     ```
2. **Create Koyeb Docker Service:**
   - Connect the GitHub repository (`main` branch) and select **Builder: Dockerfile** (`Dockerfile` at repo root, exposed port `8080`).
   - Configure all variables from the Environment Variables Matrix (using the `?sslmode=require` Neon `DB_URL`).
3. **Configure Healthcheck:** Set Koyeb's HTTP health check on port `8080` to **`GET /actuator/health`** (matching the container `HEALTHCHECK` inside [Dockerfile](Dockerfile)).
4. **Optional Automated Hook:** Add Koyeb's webhook URL to GitHub Repository Secrets as `KOYEB_DEPLOY_HOOK_URL` to trigger secondary redeploys alongside Render.

### 4. CI-Gated Deployment Pipeline (`cd.yml`)

Deployments to production are strictly gated in [.github/workflows/cd.yml](.github/workflows/cd.yml):
1. Triggered on `push` to `main` (or manual `workflow_dispatch`).
2. Job **`verify-all-tests`** spins up a `postgres:16-alpine` service container (`nagarbondhu_test`) and executes `./mvnw -B clean test` (all **22 unit tests** + **12 integration tests** + sanity check).
3. Job **`deploy-production`** declares `needs: verify-all-tests`, so `curl -fsS -X POST "$RENDER_DEPLOY_HOOK_URL"` (and optional `KOYEB_DEPLOY_HOOK_URL`) **only executes if every test passes**. Any test failure blocks cloud deployment automatically.
