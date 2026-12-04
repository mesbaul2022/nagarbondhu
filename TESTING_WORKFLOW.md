# NagarBondhu — Testing Workflow, Red→Green TDD & Integration Checkpoints

This document records the automated verification architecture used across **NagarBondhu** (Java 21, Spring Boot 3.4.4, JUnit 5, Mockito, MockMvc, PostgreSQL 16, and GitHub Actions CI), including the intentional **Red→Green TDD** cycle and the **3 Unit-Pass → Integration-Fail → Manual-Fix** checkpoints demonstrating why isolated unit tests alone cannot replace full-stack integration tests.

---

## Test Suite Overview

| Layer | Package | Runner / Profile | Count | Purpose |
|---|---|---|---|---|
| **Unit Tests** | `com.nagarbondhu.unit` | `@ExtendWith(MockitoExtension.class)` (no Spring context) | **22** | Fast isolated business-logic & GoF pattern verification |
| **Integration Tests** | `com.nagarbondhu.integration` | `@SpringBootTest` + `MockMvc` (`test` profile, PostgreSQL 16) | **12** | Real HTTP routing, Spring Security JWT filter chain, Bean Validation, Jackson JSON, and PostgreSQL constraints |

### Local Commands
```bash
# Run all 22 isolated unit tests
./mvnw.cmd test -Dtest="com.nagarbondhu.unit.**.*Test"

# Run all 12 MockMvc + PostgreSQL integration tests
./mvnw.cmd test -Dtest="com.nagarbondhu.integration.**.*Test"
```

---

## Phase 7B — Intentional Red → Green TDD (Unit Test)

- **Branch:** `test/unit-complaint-patterns`
- **Pull Request:** `#14` — *Add 8 Complaint & Pattern Unit Tests + Red→Green TDD*
- **Author / Reviewer:** `SS-2020-2018` → reviewed by `YOswd`
- **Commit Proof:**
  1. **RED (`f1b1366`):** Added `ComplaintAccessProxy` unit test asserting that editing a complaint in `IN_PROGRESS` status throws `InvalidOperationException` (`409 Conflict`). Because the `PENDING`-only edit guard had not yet been enforced in that scenario, the test failed in CI as expected.
  2. **GREEN (`a2f77ef`):** Enforced the `ComplaintStatus.PENDING` guard in `ComplaintAccessProxy.updateComplaint(...)`, turning the suite green (`15` unit tests passing).

### PR & CI Proof
- **PR Link:** `https://github.com/mesbaul2022/nagarbondhu/pull/14`
- **CI Screenshot (Red → Green):** `<!-- Attach GitHub Actions failing check -> passing check screenshot here -->`

---

## Phase 8 — Unit-Pass → Integration-Fail → Manual-Fix Checkpoints

Each checkpoint below intentionally introduces a realistic integration boundary defect that **passes all 22 mocked unit tests** while **failing real MockMvc + PostgreSQL integration tests**, proving the defect in GitHub Actions CI before applying the targeted manual fix.

---

### Checkpoint #1 (Phase 8A): Spring Security `ROLE_` Authority Prefix Mismatch

- **Branch:** `test/integration-auth-admin`
- **Pull Request:** `#16` — *Add 5 Auth & Admin Integration Tests + Checkpoint #1*
- **Author / Reviewer:** `mesbaul2022` → reviewed by `SS-2020-2018`
- **Why Unit Tests Passed:** `AuthServiceTest` and `AdminServiceTest` mocked repositories and invoked service methods directly, bypassing `JwtAuthenticationFilter` and Spring Security's `hasRole('ADMIN')` expression check.
- **Why Integration Tests Failed (`0e68d03`):** `AdminControllerIntegrationTest` called `/api/v1/admin/**` through `MockMvc` with a valid `ADMIN` JWT, failing with **`403 Forbidden`** because `JwtAuthenticationFilter` constructed `SimpleGrantedAuthority` without the mandatory `ROLE_` prefix expected by Spring Security's `hasRole(...)`.
- **Manual Fix (`8b4fc71`):** Prepended `"ROLE_"` when hydrating JWT authorities in `JwtAuthenticationFilter`, turning all 5 Phase 8A integration tests green.

#### PR & CI Proof
- **PR Link:** `https://github.com/mesbaul2022/nagarbondhu/pull/16`
- **CI Screenshot (Unit Pass / Integration Fail → Fix):** `<!-- Attach Checkpoint #1 CI failure and green fix screenshots here -->`

---

### Checkpoint #2 (Phase 8B): PostgreSQL `tracking_no` `VARCHAR(20)` Constraint Violation

- **Branch:** `test/integration-complaint`
- **Pull Request:** `#17` — *Add 4 Complaint Integration Tests + Checkpoint #2*
- **Author / Reviewer:** `SS-2020-2018` → reviewed by `YOswd`
- **Why Unit Tests Passed:** `ComplaintServiceTest` and `DesignPatternsUnitTest` mocked `ComplaintRepository.save(...)` in memory, never hitting PostgreSQL column length checks.
- **Why Integration Tests Failed (`5f341ed`):** `ComplaintControllerIntegrationTest` persisted real `Complaint` rows to PostgreSQL 16 and failed with **`DataIntegrityViolationException`** because the generated tracking ID exceeded the `complaints.tracking_no` `VARCHAR(20)` column limit.
- **Manual Fix (`a60c23d`):** Aligned `TrackingIdGenerator` format to `NB-YYYY-NNNNN` (13 characters, safely within `VARCHAR(20)`), turning all 9 integration tests green.

#### PR & CI Proof
- **PR Link:** `https://github.com/mesbaul2022/nagarbondhu/pull/17`
- **CI Screenshot (Unit Pass / Integration Fail → Fix):** `<!-- Attach Checkpoint #2 CI failure and green fix screenshots here -->`

---

### Checkpoint #3 (Phase 8C): DTO JSON Field Mismatch (`status` vs. `targetStatus`)

- **Branch:** `test/integration-staff-e2e`
- **Pull Request:** `#TBD` — *Add 3 Staff & E2E Feedback Integration Tests + Checkpoint #3*
- **Author / Reviewer:** `YOswd` → reviewed by `mesbaul2022`
- **Why Unit Tests Passed:** `MaintenanceServiceTest` calls `MaintenanceService.updateComplaintStatus(id, ComplaintStatus, remarks, email)` directly with the enum value, completely decoupled from HTTP JSON serialization and `@Valid` DTO binding. All **22 unit tests pass**.
- **Why Integration Tests Fail (Commit 1):** `StatusUpdateRequest` temporarily declares `@NotNull private ComplaintStatus targetStatus` (and `MaintenanceController` reads `request.getTargetStatus()`), while clients and `MaintenanceControllerIntegrationTest` / `FeedbackControllerIntegrationTest` send JSON `{"status":"IN_PROGRESS","remarks":"Team on site"}`. Jackson leaves `targetStatus` as `null`, and `@Valid` rejects the request with **`400 Bad Request`**.
- **Manual Fix (Commit 2):** Rename `targetStatus` back to `status` in `StatusUpdateRequest.java` and update `MaintenanceController` to call `request.getStatus()`, aligning the HTTP JSON contract so all **22 unit tests** and all **12 integration tests** pass in CI.

#### PR & CI Proof
- **PR Link:** `#TBD`
- **CI Screenshot (Commit 1 — 22 Unit Pass / Integration 400 Fail):** `<!-- Attach Checkpoint #3 Commit 1 CI screenshot here -->`
- **CI Screenshot (Commit 2 — All Unit + Integration Tests Green):** `<!-- Attach Checkpoint #3 Commit 2 CI screenshot here -->`
