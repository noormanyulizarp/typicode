# Ajaib — JSONPlaceholder `/posts` BE API Automation Knowledge Base

Standalone backend API automation framework built with **Java 17**, **RestAssured**, **Jackson**, and **TestNG** to validate `GET https://jsonplaceholder.typicode.com/posts` (and `GET /posts?userId=1`), including strict JSON Schema contract checks, max-3 zero-wait retry protection for live API tests, and offline negative/edge-case validation tests.

---

## 1. Tech Stack & Pinned Versions

| Component | Version | Purpose |
|---|---|---|
| **Java** | `17` (`maven.compiler.release=17`) | Compilation target (verified on Maven `3.9.10` / OpenJDK `24.0.2`) |
| **Apache Maven** | `3.9.x` | Build & test execution (`maven-surefire-plugin:3.5.2`) |
| **RestAssured** | `5.5.1` | HTTP client, connect/socket timeouts, & response validation |
| **RestAssured JSON Schema Validator** | `5.5.1` | Strict Draft-04 JSON Schema validation (`posts-schema.json`) |
| **Apache Groovy** | `4.0.26` | Explicitly pinned (`groovy`, `groovy-json`, `groovy-xml`) for JDK 24 compatibility |
| **Jackson Databind** | `2.18.3` | Strict POJO deserialization with coercion & duplicate-key guards |
| **TestNG** | `7.10.2` | Test orchestration (`testng.xml`), groups, `@DataProvider`, `SoftAssert`, `IRetryAnalyzer` |

---

## 2. Project Structure

```text
ajaib/
├── .gitignore                                              # Excludes target/, test-output/, IDE & macOS files
├── pom.xml                                                 # Maven config, pinned deps, Surefire -> testng.xml
├── README.md                                               # Base knowledge & execution guide (this file)
├── SPEC.md                                                 # Approved API automation test specification
├── docs/
│   ├── REVIEWER_SPEC.md                                    # Supervisor / Architect review spec & improvement audit
│   ├── images/
│   │   ├── workflow-supervisor-implementor-step1.jpg       # Phase 1: Supervisor & Implementor spec review
│   │   └── workflow-supervisor-implementor-step2.jpg       # Phase 2: Post-implementation review & test execution
│   └── reports/
│       └── emailable-report.html                           # Committed TestNG emailable HTML execution report (33/33 PASS)
└── src/
    ├── main/java/com/ajaib/api/
    │   ├── config/ApiConfig.java                           # Base URI (-Dbase.uri), HTTP timeouts, fresh RequestSpec factory
    │   ├── models/Post.java                                # POJO + field constants (userId, id, title, body)
    │   └── clients/PostsClient.java                        # GET /posts, GET /posts?userId={id}, strict Jackson parser
    └── test/
        ├── java/com/ajaib/api/
        │   ├── assertions/PostsAssertions.java             # Reusable hard + SoftAssert validators & schema checks
        │   ├── config/TestGroups.java                      # Shared TestNG group constants (smoke, regression, edge-case)
        │   ├── listeners/
        │   │   ├── RetryAnalyzer.java                      # IRetryAnalyzer (MAX_RETRY_COUNT = 3, zero explicit waits)
        │   │   └── RetryListener.java                      # IAnnotationTransformer attaching RetryAnalyzer to regression tests
        │   └── tests/
        │       ├── PostsApiTest.java                       # Live API suite (TC-01 to TC-05 — 5 tests)
        │       └── PostsEdgeCaseTest.java                  # Offline negative/edge-case suite (EC-01 to EC-19 — 28 tests)
        └── resources/
            ├── schemas/posts-schema.json                   # Strict Draft-04 JSON Schema
            └── testng.xml                                  # TestNG suite + RetryListener + Live API & Edge-Case blocks
```

---

## 3. Prerequisites

- **JDK 17+** (verified locally with OpenJDK 23 / Homebrew OpenJDK 24)
- **Apache Maven 3.9+** (`mvn -version`)
- **Internet access** to `https://jsonplaceholder.typicode.com` for live API tests (`regression` / `smoke` groups). Edge-case tests (`edge-case` group) run completely offline.

---

## 4. How to Run Tests

Run all commands from the project root (`/Users/noorman.prabowo/Workspace/ajaib`):

### Full Test Suite (33 tests: 5 Live API + 28 Edge-Case)
```bash
mvn clean test
```

### Run by TestNG Group
```bash
# All live API tests (TC-01 to TC-05 — 5 tests, with max-3 RetryAnalyzer active)
mvn test -Dgroups=regression

# Fast live smoke subset (TC-01, TC-04, TC-05 — 3 tests)
mvn test -Dgroups=smoke

# Offline negative & edge-case tests only (EC-01 to EC-19 — 28 tests, no network needed)
mvn test -Dgroups=edge-case
```

### Run a Specific Test Class or Method
```bash
# Single class
mvn test -Dtest=PostsApiTest

# Single test method
mvn test -Dtest=PostsApiTest#verifyNoDuplicatePostsForUserIdOne
```

### Override the Target Base URL
`ApiConfig.BASE_URI` defaults to `https://jsonplaceholder.typicode.com` and can be overridden via `-Dbase.uri`:
```bash
mvn test -Dgroups=regression -Dbase.uri=https://jsonplaceholder.typicode.com
```

### View Generated Test Reports
```bash
open target/surefire-reports/index.html
# Or compact summary report:
open target/surefire-reports/emailable-report.html
```

---

## 5. Test Coverage Matrix

### A. Live API Suite (`PostsApiTest.java`)

| ID | Test Method | Groups | What It Verifies |
|---|---|---|---|
| **TC-01** | `verifyAllPostsContainRequiredFields` | `smoke`, `regression` | HTTP `200`, JSON `Content-Type`, non-empty array, every post has `userId >= 1`, `id >= 1`, non-blank `title` & `body` (`SoftAssert`). |
| **TC-02** | `verifyNoDuplicatePostsForUserIdOne` | `regression` | Requirement 1: `userId = 1` has multiple posts (`>= 2`) with zero duplicate `id`, `title`, `body`, or full records; global `id` uniqueness across all posts; parity against `GET /posts?userId=1`. |
| **TC-03** | `verifyEachUserHasExactlyTenPosts` | `regression` | Requirement 2: Validates all `userId`s are non-null and positive, groups by `userId`, and asserts every user has **exact count `== 10`** via `SoftAssert`. |
| **TC-04** | `verifyMinimumTenUsersReturned` | `smoke`, `regression` | Requirement 3: Validates all `userId`s are non-null and positive, and asserts `distinctUserIds.size() >= 10`. |
| **TC-05** | `verifyPostsResponseMatchesStrictJsonSchema` | `smoke`, `regression` | HTTP `200` + full payload conforms strictly to `src/test/resources/schemas/posts-schema.json` (Draft-04, `additionalProperties: false`, `minItems: 1`, `pattern: "\\S"`). |

### B. Negative & Edge-Case Validation Suite (`PostsEdgeCaseTest.java` — `edge-case` group)

Runs directly against `PostsClient.parsePostsStrict(...)`, `posts-schema.json`, `PostsAssertions`, and `RetryAnalyzer`/`RetryListener` (no HTTP calls, executes in `< 1s`):

| Cases | Count | Scenarios Covered |
|---|---|---|
| **EC-01, EC-02, EC-04, EC-14** | 9 | Malformed JSON (`"id": ,`, `"body": }`, `"title": ,`, `"userId": ,`), invalid scalar types (`"id": ""`, `"id": "1"`, `"userId": "abc"`), empty/whitespace response body (`""`). |
| **EC-03, EC-05 – EC-13** | 13 | Null `id`/`body`/`title`, non-positive `userId=0`/`id=-1`, empty & whitespace-only `body`/`title`, missing `userId`/`id`/`body` keys, all-empty record (verifies `SoftAssert` reports all 4 fields), `[{}]`, and `[]`. |
| **EC-09 (grouping safety)** | 1 | Missing/null `userId` fails cleanly with assertion error instead of `NullPointerException` in `Collectors.groupingBy`. |
| **EC-15** | 1 | Single corrupted record (`record[42]`) mixed inside 100 valid posts fails and pinpoints exact index & fields. |
| **EC-16 – EC-18** | 3 | Negative business-rule proofs: duplicate `id`/`title`/`body` for `userId=1` (`EC-16`), users with `9` and `11` posts reported together (`EC-17`), and only `9` distinct users (`EC-18`). |
| **EC-19** | 1 | `RetryAnalyzer` max-3 retry bound (`MAX_RETRY_COUNT = 3`) & `RetryListener` targeting `regression` tests only (not `edge-case`). |

---

## 6. Key Design Patterns & Guardrails

- **Retry Mechanism (Max 3 Retries, Zero Explicit Waits):**
  - `RetryAnalyzer` retries failed live API tests up to `3` times immediately (zero `Thread.sleep` or explicit waits).
  - `RetryListener` is registered in `testng.xml` and automatically attaches `RetryAnalyzer` only to `TestGroups.REGRESSION` tests.
  - Network calls are bounded strictly by HTTP timeouts (`5000ms` connect, `10000ms` socket) in `ApiConfig.getRequestSpec()`.
- **No Wildcard Imports & Zero Magic Constants:**
  - Every Java file uses explicit single-class imports only (zero `import ...*;`).
  - Field names (`Post.FIELD_*`), query params (`ApiConfig.USER_ID_QUERY_PARAM`), HTTP status (`HttpURLConnection.HTTP_OK`), and TestNG groups (`TestGroups.*`) are centralized constants.
- **No Silent Type Coercion:**
  - `Post.java` uses wrapper `Integer` types and `PostsClient.createStrictObjectMapper()` blocks string/empty-string/float/boolean coercions, unknown properties, and duplicate JSON keys.
- **Hard Preconditions + Fresh `SoftAssert`:**
  - Every `PostsAssertions` method checks fail-fast preconditions (`Assert`) first, then instantiates a local `new SoftAssert()` per invocation and finishes with `softAssert.assertAll()`.
- **Failure Diagnostics:**
  - `RestAssured.enableLoggingOfRequestAndResponseIfValidationFails()` prints request/response details automatically whenever a live API assertion fails.

---

## 7. Extending the Framework

1. **Add a new endpoint:** Add the path constant to `ApiConfig.java`, add client methods to `PostsClient.java` (or a new `<Resource>Client`), and reuse `ApiConfig.getRequestSpec()`.
2. **Add a new test case:** Add a `@Test(groups = {TestGroups.REGRESSION}, description = "...")` method in `PostsApiTest.java` (live) or `PostsEdgeCaseTest.java` (offline), reusing `PostsAssertions` helpers.
3. **Update schema rules:** Edit `src/test/resources/schemas/posts-schema.json` using **JSON Schema Draft-04** syntax.

---

## 8. Troubleshooting

- **Benign JDK 24 / SLF4J console notices:** On OpenJDK 24, Maven Guice/Guava print `sun.misc.Unsafe` deprecation warnings, and `slf4j-simple:2.0.17` with RestAssured's transitive SLF4J 1.x bridge prints a `StaticLoggerBinder` notice. Neither affects test execution (`BUILD SUCCESS`).

---

## 9. Multi-Agent Development Workflow & Human-in-the-Loop Approach

This project was built using a **Supervisor + Implementor** dual-harness strategy paired with explicit **Human-in-the-Loop checkpoints** designed to **prevent context drift** across specification, implementation, and verification:

```mermaid
flowchart LR
    H1["Human Checkpoint 1\nReview Spec &amp; Add Missing Reqs"]
    S1["Supervisor / Architect Harness\nSpec Audit &amp; Architecture Rules"]
    I1["Implementor Agent (Test Engineer)\nDraft Spec, Build Code &amp; Run Suite"]
    S2["Supervisor / Reviewer Harness\nCode Quality &amp; Hardening Audit"]
    H2["Human Checkpoint 2\nVerify Readability, pom.xml &amp; Structure"]

    I1 -->|Draft SPEC.md| S1
    S1 -->|Architectural Feedback| H1
    H1 -->|Approved Spec + Edge Cases| I1
    I1 -->|Implemented Code + Test Run| S2
    S2 -->|Refactored &amp; Hardened Code| H2
```

- **Supervisor / Architect Harness (Reviewer — Left):** Acts as the architecture and domain-knowledge reviewer. Before any code is written, it audits `SPEC.md` for structural flaws, edge-case gaps, schema strictness, and runtime compatibility issues. After implementation, it reviews the resulting code again against engineering quality standards.
- **Implementor Agent (Builder / Test Engineer — Right):** Owns drafting/updating `SPEC.md`, implementing the framework strictly according to the approved architecture, and executing the Maven/TestNG test suite.
- **Spec-Anchored Turn-by-Turn Loop:** Communication between both harnesses is anchored to `SPEC.md` as the shared contract (`Spec Draft → Supervisor Review → Human Spec Review → Implementor Build → Supervisor Code Review → Human Architecture Audit`). While this turn-by-turn loop can be automated for higher velocity, this repository demonstrates a real turn-by-turn execution example.

### Where the Human Sits in the Loop (Approach)

1. **Human Checkpoint 1 — Spec Review & Missing Requirements Discovery:**
   - Once the initial specification (`SPEC.md`) is ready, the human reads and reviews it from a real QA and product perspective.
   - Identifies and adds requirements or edge cases missed during automated drafting (for example, malformed JSON such as `"id": ,`, empty `body`, or all-fields-empty records).
2. **Human Checkpoint 2 — Post-Implementation Audit (Readability, Dependencies & Core Architecture):**
   - Once implementation and automated code review finish, the human directly inspects the generated code to ensure it matches the spec and remains clean and readable.
   - Verifies foundational architecture decisions: checks `pom.xml` to confirm `rest-assured`, `testng`, and `jackson-databind` are properly imported with valid pinned versions, and validates that the folder/package structure adheres strictly to the approved design.

### Phase 1 — Spec Review & Alignment (Supervisor vs. Implementor)

![Supervisor and Implementor Spec Review](docs/images/workflow-supervisor-implementor-step1.jpg)

> **Left:** Supervisor / Architect harness reviewing `SPEC.md` and surfacing architectural, schema, coercion, and edge-case gaps.  
> **Right:** Implementor (Test Engineer) harness incorporating the feedback while strictly preserving the approved project structure.

### Phase 2 — Live Test Verification & Autonomous Code-Quality Review

While the primary objective is verifying the core live `/posts` test cases:

| Status | Method | Duration | Description |
|---|---|---:|---|
| **PASS** | `verifyAllPostsContainRequiredFields` | 760 ms | TC-01: HTTP 200 JSON & non-empty `userId`, `id`, `title`, `body` |
| **PASS** | `verifyNoDuplicatePostsForUserIdOne` | 362 ms | TC-02: `userId = 1` duplication checks + `GET /posts?userId=1` cross-check |
| **PASS** | `verifyEachUserHasExactlyTenPosts` | 119 ms | TC-03: Every user submitted exactly 10 posts |
| **PASS** | `verifyMinimumTenUsersReturned` | 108 ms | TC-04: At least 10 distinct users returned |
| **PASS** | `verifyPostsResponseMatchesStrictJsonSchema` | 244 ms | TC-05: Strict `src/test/resources/schemas/posts-schema.json` validation |

Beyond functional test pass/fail checks, the **Supervisor / Reviewer harness** independently reviews the implementation against **human-defined engineering knowledge and code-quality standards**:

- **Retry Mechanism & Hardening:** Added `RetryAnalyzer` (`MAX_RETRY_COUNT = 3`, zero explicit waits) + `RetryListener` scoped to live `regression` tests, `EC-19` retry verification, HTTP connect/socket timeouts (`5s`/`10s`), and `enableLoggingOfRequestAndResponseIfValidationFails()`.
- **Zero Wildcard Imports:** Enforced explicit single-class imports across every Java source and test file.
- **Minimal, Meaningful Comments:** Removed redundant inline comments and noisy section banners, keeping only concise class-level Javadoc where it adds real design context.
- **Minimal Magic Strings & Magic Numbers:** Extracted shared constants (`TestGroups`, `Post.FIELD_*`, `ApiConfig` query/property/timeout constants, `HttpURLConnection.HTTP_OK`, and named test fixture constants).
- **DRY Reusable Helpers:** Consolidated repeated parsing, filtering, duplicate-detection, and assertion error-checking logic into clean reusable helpers across `PostsClient`, `PostsAssertions`, and `PostsEdgeCaseTest`.

![Supervisor Post-Implementation Code Review and Implementor Execution](docs/images/workflow-supervisor-implementor-step2.jpg)

> **Left:** Reviewer / higher-rank Supervisor agent autonomously auditing code quality, refactoring magic strings/numbers/duplication/comments, and hardening retry + HTTP timeout behavior.  
> **Right:** Implementor & runner agent executing verification, creating gradual commits, and publishing the repository and specification.

---

## 10. Verified Test Execution Report

- **Command:** `mvn test`
- **Build Result:** `BUILD SUCCESS` (`TestNG suite: 2.055 s`)
- **Summary:** **33 / 33 PASSED** (`0` Failures, `0` Errors, `0` Skipped)
- **Full TestNG Emailable HTML Report Snapshot:** [docs/reports/emailable-report.html](docs/reports/emailable-report.html)

### Live Posts API Tests (`PostsApiTest.java` — 5/5 PASS, `1,651 ms`)

| Status | Method | Duration | Description |
|---|---|---:|---|
| **PASS** | `verifyAllPostsContainRequiredFields` | 608 ms | TC-01: HTTP 200 JSON & non-empty `userId`, `id`, `title`, `body` |
| **PASS** | `verifyNoDuplicatePostsForUserIdOne` | 299 ms | TC-02: `userId = 1` duplication checks, global ID uniqueness & `GET /posts?userId=1` parity |
| **PASS** | `verifyEachUserHasExactlyTenPosts` | 104 ms | TC-03: Every user submitted exactly 10 posts based on `userId` |
| **PASS** | `verifyMinimumTenUsersReturned` | 118 ms | TC-04: At least 10 distinct users returned |
| **PASS** | `verifyPostsResponseMatchesStrictJsonSchema` | 296 ms | TC-05: Strict `src/test/resources/schemas/posts-schema.json` validation |

### Negative & Edge Case Tests (`PostsEdgeCaseTest.java` — 28/28 PASS, `62 ms`)

| Status | Method | Duration | Edge Case |
|---|---|---:|---|
| **PASS** | `verifyMalformedOrUnparseablePayloadsAreRejected` | 2 ms | EC-01: Malformed JSON with empty value on `id` (`"id": ,`) |
| **PASS** | `verifyMalformedOrUnparseablePayloadsAreRejected` | 1 ms | EC-02a: Malformed JSON with empty value on `body` (`"body": `) |
| **PASS** | `verifyMalformedOrUnparseablePayloadsAreRejected` | 0 ms | EC-02b: Malformed JSON with empty value on `title` (`"title": ,`) |
| **PASS** | `verifyMalformedOrUnparseablePayloadsAreRejected` | 1 ms | EC-02c: Malformed JSON with empty value on `userId` (`"userId": ,`) |
| **PASS** | `verifyMalformedOrUnparseablePayloadsAreRejected` | 2 ms | EC-04a: Empty string for integer `id` (`"id": ""`) |
| **PASS** | `verifyMalformedOrUnparseablePayloadsAreRejected` | 2 ms | EC-04b: Stringified integer for `id` (`"id": "1"`) |
| **PASS** | `verifyMalformedOrUnparseablePayloadsAreRejected` | 2 ms | EC-04c: Non-numeric string for `userId` (`"userId": "abc"`) |
| **PASS** | `verifyMalformedOrUnparseablePayloadsAreRejected` | 0 ms | EC-14a: Completely empty HTTP response body (`""`) |
| **PASS** | `verifyMalformedOrUnparseablePayloadsAreRejected` | 0 ms | EC-14b: Whitespace-only HTTP response body |
| **PASS** | `verifyInvalidOrEmptyFieldPayloadsFailValidation` | 9 ms | EC-03: Null `id` |
| **PASS** | `verifyInvalidOrEmptyFieldPayloadsFailValidation` | 6 ms | EC-05: Non-positive `userId` (`0`) and `id` (`-1`) |
| **PASS** | `verifyInvalidOrEmptyFieldPayloadsFailValidation` | 4 ms | EC-06a: Empty `body` string (`""`) |
| **PASS** | `verifyInvalidOrEmptyFieldPayloadsFailValidation` | 5 ms | EC-06b: Whitespace-only `body` |
| **PASS** | `verifyInvalidOrEmptyFieldPayloadsFailValidation` | 3 ms | EC-07: Null `body` |
| **PASS** | `verifyInvalidOrEmptyFieldPayloadsFailValidation` | 3 ms | EC-08a: Whitespace-only `title` |
| **PASS** | `verifyInvalidOrEmptyFieldPayloadsFailValidation` | 2 ms | EC-08b: Empty `title` string (`""`) |
| **PASS** | `verifyInvalidOrEmptyFieldPayloadsFailValidation` | 3 ms | EC-08c: Null `title` |
| **PASS** | `verifyInvalidOrEmptyFieldPayloadsFailValidation` | 2 ms | EC-09: Missing `userId` key |
| **PASS** | `verifyInvalidOrEmptyFieldPayloadsFailValidation` | 2 ms | EC-10: Missing required `id` and `body` keys |
| **PASS** | `verifyInvalidOrEmptyFieldPayloadsFailValidation` | 2 ms | EC-11: All fields empty or null in a record |
| **PASS** | `verifyInvalidOrEmptyFieldPayloadsFailValidation` | 2 ms | EC-12: Empty JSON object record (`[{}]`) |
| **PASS** | `verifyInvalidOrEmptyFieldPayloadsFailValidation` | 2 ms | EC-13: Empty JSON response array (`[]`) |
| **PASS** | `verifyNullUserIdDoesNotThrowNullPointerExceptionOnGrouping` | 0 ms | EC-09 (grouping safety): Null/missing `userId` fails cleanly without `NPE` |
| **PASS** | `verifySingleBadRecordAmongValidRecordsPinpointsIndex` | 1 ms | EC-15: Corrupted `record[42]` mixed in valid records pinpointed |
| **PASS** | `verifyDuplicatePostsForUserIdOneAreDetected` | 1 ms | EC-16: Duplicate `id`, `title`, `body`, and full record for `userId = 1` detected |
| **PASS** | `verifyUserWithIncorrectPostCountIsDetected` | 0 ms | EC-17: Users with 9 and 11 posts both reported by `SoftAssert` |
| **PASS** | `verifyFewerThanMinimumDistinctUsersIsDetected` | 1 ms | EC-18: Fewer than 10 distinct users (9) detected |
| **PASS** | `verifyRetryAnalyzerMaxRetriesAndListenerScope` | 1 ms | EC-19: `RetryAnalyzer` max 3 retries & `RetryListener` targets `regression` only |

### Core Suite Files

- `pom.xml`
- `src/main/java/com/ajaib/api/config/ApiConfig.java`
- `src/main/java/com/ajaib/api/models/Post.java`
- `src/main/java/com/ajaib/api/clients/PostsClient.java`
- `src/test/java/com/ajaib/api/assertions/PostsAssertions.java`
- `src/test/java/com/ajaib/api/config/TestGroups.java`
- `src/test/java/com/ajaib/api/listeners/RetryAnalyzer.java`
- `src/test/java/com/ajaib/api/listeners/RetryListener.java`
- `src/test/java/com/ajaib/api/tests/PostsApiTest.java`
- `src/test/java/com/ajaib/api/tests/PostsEdgeCaseTest.java`
- `src/test/resources/schemas/posts-schema.json`
- `src/test/resources/testng.xml`
