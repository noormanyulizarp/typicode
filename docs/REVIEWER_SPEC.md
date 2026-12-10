# Reviewer / Architect Specification & Improvement Audit

> **Role:** Test Engineer Architect (Supervisor / Reviewer)  
> **Scope:** Governance specification, code review audit, refactoring guardrails, and verification gates for `posts-api-automation`  
> **Companion Spec:** [SPEC.md](../SPEC.md)

---

## 1. Purpose & Supervision Contract

This specification defines the **Reviewer / Architect quality bar** applied across the dual-harness **Supervisor + Implementor** workflow for the JSONPlaceholder `/posts` BE automation repository:

```mermaid
flowchart LR
    REQ["User Requirements + Live API Ground Truth"] --> S1["Implementor: Draft SPEC.md"]
    S1 --> R1["Reviewer: Spec Audit (Contract, Schema, JDK, Scope)"]
    R1 --> IMPL["Implementor: Build Framework + Test Suites"]
    IMPL --> R2["Reviewer: Code Audit (Magic Literals, DRY, Retry, Imports)"]
    R2 --> REF["Reviewer: Refactor + Full Verification Gate"]
    REF --> DONE["Release-Ready Suite (33/33 Passed)"]
```

The Reviewer enforces two non-negotiable rules:
1. **Zero unverified assumptions:** Every contract rule is checked against live `GET https://jsonplaceholder.typicode.com/posts` and local JDK/Maven runtimes before sign-off.
2. **Zero context drift:** Any architectural change introduced during review or refactoring is synchronized back into `SPEC.md` and `README.md`.

---

## 2. Mandatory Reviewer Guardrails

All production test framework code and test suites must satisfy every guardrail below before merge:

| # | Guardrail | Rule | Verification Gate |
|---|---|---|---|
| **G-01** | **No Wildcard Imports** | Explicit single-class imports only across all `.java` files; zero `import ...*;` and zero unused imports. | `grep -rn "import .*\*;" src/` returns empty |
| **G-02** | **No Explicit Waits** | Zero `Thread.sleep`, `TimeUnit.*.sleep`, `LockSupport.parkNanos`, or busy-wait loops anywhere in retries, clients, or tests. | `grep -rnE "Thread\.sleep\|TimeUnit\..*\.sleep\|parkNanos" src/` returns empty |
| **G-03** | **Bounded Retry Mechanism** | `RetryAnalyzer` (`MAX_RETRY_COUNT = 3`) retries live `regression` tests immediately via `RetryListener`; offline `edge-case` tests are never retried. | Verified by unit test `EC-19` (`verifyRetryAnalyzerMaxRetriesAndListenerScope`) |
| **G-04** | **`SoftAssert` Discipline** | Instantiate a **fresh `new SoftAssert()`** inside each assertion/test invocation and conclude with `softAssert.assertAll()`. Use hard `Assert` only for fail-fast preconditions (`HTTP 200`, `Content-Type`, non-empty list/map). | Code inspection of `PostsAssertions` and `PostsEdgeCaseTest` |
| **G-05** | **Zero Magic Strings / Numbers** | Centralize JSON field names (`Post.FIELD_*`), TestNG groups (`TestGroups.*`), query/config keys (`ApiConfig.*`), HTTP status (`HttpURLConnection.HTTP_OK`), DataProvider names, and test fixture constants. | Code review across `src/main` and `src/test` |
| **G-06** | **Thread-Safe HTTP Spec & Timeouts** | `ApiConfig.getRequestSpec()` returns a fresh `RequestSpecification` per call with bounded connect (`5000ms`) and socket (`10000ms`) timeouts; failure logging enabled via `RestAssured.enableLoggingOfRequestAndResponseIfValidationFails()`. | Inspection of `ApiConfig` and `PostsApiTest#setUp` |
| **G-07** | **Strict Type & Schema Enforcement** | `Post` uses wrapper `Integer` types; `PostsClient` blocks scalar coercions (`""`, `"1"`, floats, booleans) and duplicate/unknown keys; `posts-schema.json` uses Draft-04 with `additionalProperties: false` and multiline-safe `pattern: "\\S"`. | Verified by `TC-05` + `EC-01`–`EC-15` |
| **G-08** | **Runtime & Build Reproducibility** | Explicit dependency versions pinned in `pom.xml`, including Apache Groovy `4.0.26` aligned with RestAssured `5.5.1` for local OpenJDK 24 compatibility while compiling to `--release 17`. | `mvn clean test` passes cleanly |

---

## 3. Architectural Review & Improvement Log

### Phase 1 — Specification Review (Before Implementation)

| Finding | Risk Identified | Resolution Enforced |
|---|---|---|
| **Field casing mismatch** | Prompt used `UserID`, `ID`, `Tittle`; live API returns camelCase `userId`, `id`, `title`, `body`. | Locked exact camelCase contract in `Post.java` and `posts-schema.json`. |
| **Requirement 1 ambiguity** | "Duplication based on `userId: 1`" could mean multiple entries OR zero duplicate posts. | Validated both multiple posts exist (`>= 2`), zero duplicate `id`/`title`/`body`/records within `userId = 1`, global `id` uniqueness across `/posts`, and parity with `GET /posts?userId=1`. |
| **NullPointerException & vacuous-pass traps** | Unboxing `userId == 1`, `Collectors.groupingBy(Post::getUserId)` on null keys, or counting `null`/`<= 0` in `Set<Integer>` for min-users check. | Enforced `Integer.valueOf(1).equals(...)`, hard non-empty guards, and `assertAllUserIdsValid(posts)` before grouping or counting. |
| **Local JDK 24 vs Groovy conflict** | Local `mvn` executes on Homebrew OpenJDK `24.0.2` while spec targeted Java 17 with unpinned `5.5.x` versions. | Pinned RestAssured `5.5.1`, Groovy `4.0.26`, Jackson `2.18.3`, TestNG `7.10.2`, Surefire `3.5.2`. |
| **Jackson silent coercion blind spot** | Default Jackson coerces `"id": "1"` to `1` and `""` to `null`. | Enforced `CoercionAction.Fail` in `PostsClient.createStrictObjectMapper()` and added `EC-04a`/`EC-04b`/`EC-04c` tests. |
| **Unbalanced negative test coverage** | Initial `TC-06` only tested field parsing, not business-rule assertions (`TC-02`–`TC-04`). | Expanded offline matrix with `EC-16` (duplicates), `EC-17` (9 vs 11 posts), `EC-18` (9 users), and `EC-19` (`RetryAnalyzer`/`RetryListener`). |

### Phase 2 — Post-Implementation Code Review & Refactoring

| Area | Before Refactor | After Reviewer Refactor |
|---|---|---|
| **Magic literals** | Raw `"smoke"`, `"regression"`, `"edge-case"`, `200`, `"userId"`, `'id'`, `42`, `101`, `9`, `10` scattered across classes. | Centralized in `TestGroups`, `Post.FIELD_*`, `ApiConfig`, `HttpURLConnection.HTTP_OK`, and named test constants. |
| **Duplicated code** | Repeated null/empty list checks (5x), `filterByUserId` streams (2x), duplicate-check blocks (4x), `!trim().isEmpty()` (5x), HTTP OK + parse pipeline (2x), `expectThrows + contains` loops (6x), raw JSON array strings (15x+). | Extracted `parseOkResponse`, `assertNonEmptyPosts`, `filterByUserId`, `assertNoDuplicates`, `isPositive`, `isNonBlank` (`isBlank()`), `assertNoGlobalDuplicateIds`, `assertAssertionErrorContains`, and `postArrayJson`. |
| **Unnecessary comments** | Redundant `// Utility class`, misleading "shared RequestSpecification" Javadoc, ASCII section banners, and obvious inline comments. | Stripped noisy comments; kept concise class Javadoc documenting intent and constraints. |
| **Retry & network resilience** | Missing `IRetryAnalyzer`, missing HTTP timeouts, missing `enableLoggingOfRequestAndResponseIfValidationFails()`, missing `.gitignore`. | Added `RetryAnalyzer` (`MAX_RETRY_COUNT = 3`, zero waits), `RetryListener` (handles both `null` and TestNG's `DisabledRetryAnalyzer.class` default), `5s`/`10s` HTTP timeouts, failure logging, `EC-19`, and `.gitignore`. |

---

## 4. Reusable Helper Inventory

| Class | Helper Method | Reused Across |
|---|---|---|
| `PostsClient` | `parseOkResponse(Response, String)` | `getAllPosts`, `getPostsByUserId` |
| `PostsAssertions` | `assertNonEmptyPosts(List<Post>, String)` | All 6 list-based assertion methods |
| `PostsAssertions` | `filterByUserId(List<Post>, int)` | `assertUserDuplicationRules`, `assertFilteredEndpointMatchesFullResponse` |
| `PostsAssertions` | `assertNoDuplicates(SoftAssert, List<Post>, Function, String, String)` | `id`, `title`, `body`, full record, and global `id` checks |
| `PostsAssertions` | `assertAllUserIdsValid(List<Post>)` | `assertEachUserHasExactPostCount`, `assertMinimumDistinctUsers` |
| `PostsAssertions` | `isPositive(Integer)` / `isNonBlank(String)` | HTTP body, raw JSON, required fields, and `userId` checks |
| `PostsEdgeCaseTest` | `assertAssertionErrorContains(String, ThrowingRunnable, String...)` | `EC-03`, `EC-05`–`EC-13`, `EC-09` grouping, `EC-15`, `EC-16`, `EC-17`, `EC-18` |
| `PostsEdgeCaseTest` | `postArrayJson(String, String, String, String)` | `EC-01`–`EC-08`, `EC-11` DataProvider rows |

---

## 5. Verification Gate (Sign-Off Criteria)

Run all checks from repository root before approving any PR/commit:

```bash
# 1. Confirm zero wildcard imports
grep -rn "import .*\*;" src/

# 2. Confirm zero explicit waits / sleeps
grep -rnE "Thread\.sleep|TimeUnit\..*\.sleep|parkNanos" src/

# 3. Full suite (33 tests: 5 live + 28 offline edge-case)
mvn clean test

# 4. Group isolation verification
mvn test -Dgroups=regression   # 5 tests
mvn test -Dgroups=smoke        # 3 tests
mvn test -Dgroups=edge-case    # 28 tests
```

**Verified Baseline:** `33 / 33 PASSED` (`0` failures, `0` errors, `0` skipped), `0` wildcard imports, `0` explicit waits.
