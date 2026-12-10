# BE API Automation Test Specification — JSONPlaceholder `/posts`

## 1. Overview

This specification defines a standalone backend API test automation project using **Java 17**, **RestAssured**, **Jackson**, and **TestNG** to validate the `GET /posts` endpoint at `https://jsonplaceholder.typicode.com/posts` (and `GET /posts?userId=1`), including positive functional validations, strict JSON Schema enforcement, bounded retry handling for live tests, and offline negative/edge-case payload resilience.

### Target Stack & Environment
- **Language:** Java (`maven.compiler.release=17`, verified on Maven `3.9.10` / OpenJDK `24.0.2`)
- **Build Tool:** Apache Maven (`3.9.x`) with `maven-surefire-plugin` (`3.5.2`) wired to `src/test/resources/testng.xml`
- **HTTP Client / API Testing:** RestAssured (`5.5.1`) + `json-schema-validator` (`5.5.1`) + Jackson Databind (`2.18.3`) + Apache Groovy (`4.0.26` aligned for modern JDK runtime compatibility)
- **Test Framework:** TestNG (`7.10.2`) with `testng.xml` suite, group execution, `@DataProvider`, `SoftAssert`, and `IRetryAnalyzer`

---

## 2. Verified Live API Contract

Verified against `GET https://jsonplaceholder.typicode.com/posts` and `GET https://jsonplaceholder.typicode.com/posts?userId=1`:

| Property | Observed Live Value |
|---|---|
| **Endpoint** | `GET https://jsonplaceholder.typicode.com/posts` |
| **Filter Endpoint** | `GET https://jsonplaceholder.typicode.com/posts?userId=1` |
| **HTTP Status** | `200 OK` |
| **Content-Type** | `application/json; charset=utf-8` |
| **Total Records** | `100` posts (`10` posts when filtered by `?userId=1`) |
| **Distinct `userId`s** | `10` (`1` through `10`) |
| **Posts per `userId`** | `10` for every user (`{1: 10, 2: 10, ..., 10: 10}`) |
| **Unique `id` / `title` / `body`** | `100 / 100` globally, and `10 / 10` for `userId = 1` |

### Response Schema (per item)
```json
{
  "userId": 1,
  "id": 1,
  "title": "sunt aut facere repellat provident occaecati excepturi optio reprehenderit",
  "body": "quia et suscipit\nsuscipit recusandae..."
}
```

### Critical Deserialization, Network & Schema Safeguards
1. **Exact JSON keys:** camelCase `userId`, `id`, `title`, and `body` centralized as `Post.FIELD_*` constants.
2. **Wrapper types only:** `Post.java` uses `Integer userId` and `Integer id` (never primitive `int`) so missing/`null` values are never silently defaulted to `0`.
3. **Strict Jackson `ObjectMapper` in `PostsClient`:**
   - Rejects scalar coercion of empty strings (`"id": ""`), string numbers (`"id": "1"`), floats, or booleans into `Integer` (`CoercionAction.Fail`).
   - Rejects scalar coercion of integers, floats, or booleans into `String`.
   - Enables `JsonParser.Feature.STRICT_DUPLICATE_DETECTION`, `FAIL_ON_UNKNOWN_PROPERTIES`, and `FAIL_ON_READING_DUP_TREE_KEY`.
   - Rejects null, blank, or non-array payloads before deserialization.
4. **Multiline-safe JSON Schema pattern:** Live `body` fields contain `\n` newlines, so `posts-schema.json` uses JSON Schema Draft-04 with `"pattern": "\\S"` (at least one non-whitespace char) instead of `.*\\S.*`.
5. **Bounded Network & Retry Protection:** `ApiConfig` enforces `5000ms` connect and `10000ms` socket timeouts; `RetryAnalyzer` retries failed live `regression` tests up to `3` times immediately with zero explicit waits, attached via `RetryListener` in `testng.xml`.

---

## 3. Test Scenarios & Assertions

```mermaid
flowchart LR
    API["GET /posts and GET /posts?userId=1"] --> SCHEMA["JSON Syntax and Schema Gate"]
    SCHEMA --> POJO["Strict Parse List of Post"]
    POJO --> TC1["TC-01: Required Fields and Non-Empty Contract"]
    POJO --> TC2["TC-02: Duplication Check (userId = 1)"]
    POJO --> TC3["TC-03: Exact 10 Posts per User"]
    POJO --> TC4["TC-04: Minimum 10 Distinct Users"]
    API --> TC5["TC-05: Strict JSON Schema Validation"]
    DP["Edge-Case Payloads (@DataProvider)"] --> TC6["TC-06: Empty/Null/Malformed, Rule and Retry Edge Cases"]
```

### TC-01: Verify Response Contract & Required Non-Empty Fields
- **Class / Method:** `PostsApiTest#verifyAllPostsContainRequiredFields` (`groups = {TestGroups.SMOKE, TestGroups.REGRESSION}`)
- **Goal:** Ensure `GET /posts` returns HTTP `200`, valid JSON, and every returned post has non-null, valid, non-empty `userId`, `id`, `title`, and `body`.
- **Assertions:**
  1. HTTP status code equals `200`.
  2. `Content-Type` header contains `application/json`.
  3. Raw response body is non-null, non-blank, and parses cleanly via strict `PostsClient` parser.
  4. Response list is non-empty (`posts.size() > 0`).
  5. For every `Post` at index `i` (evaluated via `SoftAssert` in `PostsAssertions`):
     - `userId != null && userId >= 1`
     - `id != null && id >= 1`
     - `title != null && !title.isBlank()`
     - `body != null && !body.isBlank()`

---

### TC-02: Verify Duplication Rules for `userId = 1` *(Requirement 1)*
- **Class / Method:** `PostsApiTest#verifyNoDuplicatePostsForUserIdOne` (`groups = {TestGroups.REGRESSION}`)
- **Goal:** Validate duplication rules for `userId = 1` across both `GET /posts` (filtered by `userId == 1`) and `GET /posts?userId=1`.
- **Steps:**
  1. Fetch all posts via `PostsClient#getAllPosts()` and validate global `id` uniqueness and `userId = 1` duplication rules.
  2. Cross-check against `PostsClient#getPostsByUserId(1)` (verify HTTP `200`, all returned items belong to `userId = 1`, and records match the filtered slice from `GET /posts`).
- **Assertions (via `SoftAssert` in `PostsAssertions`):**
  1. Filtered list for `userId = 1` is non-empty and appears multiple times (`size >= 2`).
  2. **Unique `id`s:** Zero duplicate `id` values among `userId = 1` posts (and globally across `/posts`).
  3. **Unique `title`s:** Zero duplicate `title` values among `userId = 1` posts.
  4. **Unique `body` values:** Zero duplicate `body` values among `userId = 1` posts.
  5. **Unique full records:** Zero duplicate `(userId, id, title, body)` objects.

---

### TC-03: Verify Each User Submitted Exactly 10 Posts *(Requirement 2)*
- **Class / Method:** `PostsApiTest#verifyEachUserHasExactlyTenPosts` (`groups = {TestGroups.REGRESSION}`)
- **Goal:** Ensure every distinct `userId` in `GET /posts` has submitted exactly `10` posts.
- **Steps:**
  1. Fetch and strictly parse `List<Post>` from `GET /posts`.
  2. Verify no post has a `null` or non-positive `userId` before grouping (prevents `NullPointerException` in `Collectors.groupingBy`).
  3. Group posts by `userId` into `Map<Integer, List<Post>>`.
- **Assertions (via `SoftAssert`):**
  1. Grouped map is non-empty.
  2. For every `(userId, posts)` entry:
     - `posts.size() == 10`
     - Failure message: `[userId=<id>] Expected exactly 10 posts, but found <actual>`.
  3. `softAssert.assertAll()` reports **all** failing users in a single run.

---

### TC-04: Verify API Returns Posts for at Least 10 Users *(Requirement 3)*
- **Class / Method:** `PostsApiTest#verifyMinimumTenUsersReturned` (`groups = {TestGroups.SMOKE, TestGroups.REGRESSION}`)
- **Goal:** Ensure `GET /posts` returns posts for at least `10` distinct users.
- **Steps:**
  1. Fetch and strictly parse `List<Post>` from `GET /posts`.
  2. Verify all `userId` values are non-null and positive, then collect distinct `userId` values into a sorted `Set<Integer>`.
- **Assertions:**
  1. `distinctUserIds.size() >= 10`
  2. Failure message: `Expected API to return posts for at least 10 distinct users, but found <actual> (users: <set>)`.

---

### TC-05: Strict JSON Schema Contract Validation (Live Response)
- **Class / Method:** `PostsApiTest#verifyPostsResponseMatchesStrictJsonSchema` (`groups = {TestGroups.SMOKE, TestGroups.REGRESSION}`)
- **Goal:** Validate the live `GET /posts` response directly against `src/test/resources/schemas/posts-schema.json` via RestAssured's `JsonSchemaValidator`.
- **Schema Rules (`posts-schema.json`, Draft-04):**
  - Root: `type: "array"`, `minItems: 1`
  - Items: `type: "object"`, `additionalProperties: false`, `required: ["userId", "id", "title", "body"]`
    - `userId`: `type: "integer"`, `minimum: 1`
    - `id`: `type: "integer"`, `minimum: 1`
    - `title`: `type: "string"`, `minLength: 1`, `pattern: "\\S"`
    - `body`: `type: "string"`, `minLength: 1`, `pattern: "\\S"`

---

### TC-06: Negative & Edge-Case Validation Suite (`PostsEdgeCaseTest`)
- **Class:** `PostsEdgeCaseTest.java` (`groups = {TestGroups.EDGE_CASE}`, driven by TestNG `@DataProvider`)
- **Execution Strategy:** Runs crafted bad payloads directly through `PostsClient`'s strict JSON parser, `posts-schema.json`, `PostsAssertions`, and `RetryAnalyzer`/`RetryListener` (offline, deterministic, `< 1s`).

#### Part A — Empty, Null, Missing & Malformed Field Payloads (`EC-01`–`EC-15`)

| Case ID | Scenario | Sample Bad Payload | Expected Behavior |
|---|---|---|---|
| **EC-01** | **Malformed JSON — empty value (`"id": ,`)** | `[{"userId": 1, "id": , "title": "abc", "body": "xyz"}]` | Rejected with JSON syntax/parse failure and schema rejection. |
| **EC-02** | **Malformed JSON — empty value on `body`/`title`/`userId`** | `[{"userId": 1, "id": 1, "title": "abc", "body": }]` | Rejected with JSON syntax/parse failure and schema rejection. |
| **EC-03** | **Null `id`** | `[{"userId": 1, "id": null, "title": "abc", "body": "xyz"}]` | Fails field validation (`'id'`) and strict schema. |
| **EC-04** | **Empty string `id` / wrong scalar type (`""`, `"1"`, `"abc"`)** | `[{"userId": 1, "id": "", "title": "abc", "body": "xyz"}]` | Rejected by strict Jackson non-coercion and JSON Schema. |
| **EC-05** | **Non-positive `userId` (`0`) or `id` (`-1`)** | `[{"userId": 0, "id": -1, "title": "abc", "body": "xyz"}]` | Fails field validation (`'userId'`, `'id'`) and schema. |
| **EC-06** | **Empty `body` (`""`) or whitespace-only (`"   \n\t"`)** | `[{"userId": 1, "id": 1, "title": "abc", "body": ""}]` | Fails field validation (`'body'`) and schema. |
| **EC-07** | **Null `body`** | `[{"userId": 1, "id": 1, "title": "abc", "body": null}]` | Fails field validation (`'body'`) and schema. |
| **EC-08** | **Empty / whitespace / null `title`** | `[{"userId": 1, "id": 1, "title": "   ", "body": "xyz"}]` | Fails field validation (`'title'`) and schema. |
| **EC-09** | **Null or missing `userId` (+ grouping safety)** | `[{"id": 1, "title": "abc", "body": "xyz"}]` | Fails validation cleanly without `NPE` during user grouping. |
| **EC-10** | **Missing required keys (e.g., no `id`, no `body`)** | `[{"userId": 1, "title": "abc"}]` | Fails schema & field validation reporting missing fields. |
| **EC-11** | **All fields empty / null in a record** | `[{"userId": null, "id": null, "title": "", "body": ""}]` | `SoftAssert` reports **all 4 field failures** (`userId`, `id`, `title`, `body`) together. |
| **EC-12** | **Empty object record** | `[{}]` | Fails schema & field validation reporting all 4 fields. |
| **EC-13** | **Empty response array** | `[]` | Fails non-empty array contract and schema. |
| **EC-14** | **Completely empty / whitespace HTTP response body** | `""` | Rejected before parsing and by schema validation. |
| **EC-15** | **Single bad record mixed inside valid records** | 100 posts with corrupted `record[42]` | Fails validation pinpointing exact `record[42]`, `'id'`, and `'body'`. |

#### Part B — Negative Business-Rule & Framework Guardrail Checks (`EC-16`–`EC-19`)

| Case ID | Scenario | Sample Bad Input | Expected Behavior |
|---|---|---|---|
| **EC-16** | **Duplicate post `id` / `title` / `body` for `userId = 1`** | Two posts for `userId = 1` sharing `id`, `title`, or `body` | `PostsAssertions` duplication check fails and names every duplicated dimension. |
| **EC-17** | **User has != 10 posts (e.g., 9 and 11)** | User `1` has 9 posts, User `2` has 11 posts | `PostsAssertions` exact-10 check fails reporting both `[userId=1]` and `[userId=2]`. |
| **EC-18** | **Fewer than 10 distinct users (e.g., 9 users)** | Posts belonging only to `userId` `1..9` | `PostsAssertions` minimum-10-users check fails reporting `found 9`. |
| **EC-19** | **RetryAnalyzer max-3 bound & RetryListener group targeting** | Simulated retry calls + `TestAnnotation` for `regression` vs `edge-case` | Confirms max 3 retries and that `RetryListener` attaches only to `regression` tests. |

---

## 4. Project Architecture

```text
.
├── .gitignore
├── pom.xml
├── README.md
├── SPEC.md
├── docs/
│   ├── REVIEWER_SPEC.md                    # Supervisor / Architect governance spec & improvement audit
│   └── images/
│       ├── workflow-supervisor-implementor-step1.jpg
│       └── workflow-supervisor-implementor-step2.jpg
└── src/
    ├── main/java/com/ajaib/api/
    │   ├── config/
    │   │   └── ApiConfig.java              # Base URI (-Dbase.uri), HTTP timeouts & RequestSpec factory
    │   ├── models/
    │   │   └── Post.java                   # POJO: Integer userId, Integer id, String title, String body + field constants
    │   └── clients/
    │       └── PostsClient.java            # GET /posts, GET /posts?userId={id}, strict JSON parser
    └── test/
        ├── java/com/ajaib/api/
        │   ├── assertions/
        │   │   └── PostsAssertions.java    # Reusable SoftAssert helpers + schema/field/duplication checks
        │   ├── config/
        │   │   └── TestGroups.java         # Shared TestNG group constants (smoke, regression, edge-case)
        │   ├── listeners/
        │   │   ├── RetryAnalyzer.java      # IRetryAnalyzer (MAX_RETRY_COUNT = 3, zero explicit waits)
        │   │   └── RetryListener.java      # IAnnotationTransformer attaching RetryAnalyzer to regression tests
        │   └── tests/
        │       ├── PostsApiTest.java       # Live API tests (TC-01 to TC-05)
        │       └── PostsEdgeCaseTest.java  # Negative/edge-case tests (TC-06: EC-01 to EC-19)
        └── resources/
            ├── schemas/
            │   └── posts-schema.json       # Strict Draft-04 JSON Schema for GET /posts
            └── testng.xml                  # TestNG suite definition + RetryListener
```

---

## 5. Execution & Verification Plan

1. Run the full TestNG suite via Maven (`testng.xml` — 33 tests total):
   ```bash
   mvn clean test
   ```
2. Run by TestNG group:
   ```bash
   mvn test -Dgroups=smoke       # 3 live smoke tests
   mvn test -Dgroups=regression  # 5 live API tests (with RetryAnalyzer active)
   mvn test -Dgroups=edge-case   # 28 offline negative & edge-case tests
   ```
3. Confirm all `33` tests pass (`0` failures, `0` errors, `0` skipped) and inspect TestNG reports at `target/surefire-reports/index.html`.

> For Reviewer / Architect guardrails (zero wildcard imports, zero magic literals, zero explicit waits, reusable helper inventory, and review audit history), see [docs/REVIEWER_SPEC.md](docs/REVIEWER_SPEC.md).
