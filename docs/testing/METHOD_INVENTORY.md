# ROMS Backend — Phase 1: Template Analysis & Method Inventory

> **Scope:** Read-only scan of `roms-backend/docs/test-template/Report5_Unit Test.xls` and all **307** production `.java` files under `roms-backend/src/main/java/com/roms/`.  
> **Phase 1 Restrictions Respected:** No production code modified, no JUnit tests written, no test cases generated, no unsupported business rules invented.

---

## PART A: Excel Template Analysis (`Report5_Unit Test.xls`)

### 1. Overview & File Format
- **Source File:** `roms-backend/docs/test-template/Report5_Unit Test.xls` (legacy Microsoft Excel 97–2003 `.xls` BIFF8 format, untouched).
- **Total Sheets:** **8** (`Guideline`, `Cover`, `Functions`, `Statistics`, `Function 1`, `Function 2`, `Function3`, `Example`).
- **Format Compatibility Note:** Python `openpyxl` only writes `.xlsx` (not `.xls`). For Phase 2/output generation, we can either:
  - Generate an exact **`.xlsx` equivalent** (preserving all sheet layouts, merged regions, formulas, column widths, fonts, colors, borders, and wrap settings), **or**
  - Use **Apache POI `HSSFWorkbook`** (already present via `poi-5.3.0` in `pom.xml`) if `.xls` binary output is strictly required.

### 2. Sheet-by-Sheet Structure & Purpose

| # | Sheet Name | Purpose | Key Regions & Layout |
|---|---|---|---|
| 1 | `Guideline` | Instructions on how to fill and interpret the Unit Test document. | Single wide column (`A`, width `119.3` chars), light-green background (`#CCFFCC`), 48 rows covering Overview, KLOC norm, Condition (Precondition + N/A/B inputs), Confirmation (Return/Exception/Log), and Result (`P`/`F` or `OK`/`NG`). |
| 2 | `Cover` | Project metadata & document change log. | Title `UNIT TEST DOCUMENT` (`B2:F2`, 20pt bold); Metadata (`A4:F6`: Project Name, Project Code, Document Code `=B5&"_"&"XXX"&"_"&"vx.x"`, Creator, Issue Date, Version); Change History table (`A10:F11` with navy header `#000080`). |
| 3 | `Functions` | Master index of classes/functions under test + KLOC norm. | Title `Function List` (`E2`); Project Name (`=Cover!B4`), Project Code (`=Cover!B5`), `Normal number of Test cases/KLOC` (`E6`, default `100`), `Test Environment Setup Description` (`E7:H7`). Table (`A10:H...`, header `#333399`): `No`, `Requirement Name`, `Class Name`, `Function Name`, `Function Code(Optional)`, `Sheet Name`, `Description`, `Pre-Condition`. |
| 4 | `Statistics` | Automated overview of test execution & coverage across all functions. | Title `UNIT TEST REPORT` (`A2:I2`); Header metadata (`A4:I7`); Summary table (`A11:I14`, navy header `#000080`): `No`, `Function code`, `Passed`, `Failed`, `Untested`, `N`, `A`, `B`, `Total Test Cases`; `Sub total` row (`B17:I17`); Coverage metrics (`B19:E23`). |
| 5–7 | `Function 1`, `Function 2`, `Function3` | Per-function Unit Test Case matrices (1 sheet per function). | Header block (`Rows 2–7`), Test Case Matrix (`Rows 9–42`), columns `A:D` for labels/values, `E` spacer (`1.8` chars), `F:T` (15 default UTCID columns `UTCID01`..`UTCID15`, expandable up to `HQ`/`HT`). |
| 8 | `Example` | Filled sample function sheet (quadratic/triangle-style numeric example `a, b, c`). | Same structure as `Function 1` (`Rows 2–48`), demonstrating `O` markers, `Return` list values, `Log message`, and `N`/`A`/`B` classification. |

### 3. Organization of Function Information, Condition, Confirm, and Result (Function Sheets)

1. **Function Information (`Rows 2–5`):**
   - `Function Code` (`C2:E2` = `=Functions!E11`), `Function Name` (`L2:T2` = `=Functions!D11`)
   - `Created By` (`C3:E3`), `Executed By` (`L3:N3`)
   - `Lines of code` (`C4:D4`), `Lack of test cases` (`L4:T4` = `=IF(Functions!E6<>"N/A",SUM(C4*Functions!E6/1000,-O7),"N/A")`)
   - `Test requirement` (`C5:T5`)
2. **Per-Function Summary (`Rows 6–7`):**
   - `Passed` (`A7`): `=COUNTIF(F40:HQ40,"P")`
   - `Failed` (`C7`): `=COUNTIF(F40:HQ40,"F")`
   - `Untested` (`F7`): `=SUM(O7,-A7,-C7)`
   - `N` (`L7`): `=COUNTIF(E39:HQ39,"N")`
   - `A` (`M7`): `=COUNTIF(E39:HQ39,"A")`
   - `B` (`N7`): `=COUNTIF(E39:HQ39,"B")`
   - `Total Test Cases` (`O7`): `=COUNTA(E9:HT9)`
3. **Test Case Matrix (`Rows 9–42`):**
   - **Header Row (`Row 9`):** `UTCID01`, `UTCID02`, ... in `F9:T9` (navy `#000080`, bold 8pt, height `45–46.5pt`).
   - **Condition (`Rows 10–30`):** `A10 = "Condition"`. Sub-groups in `B` (bold 8pt): `Precondition`, followed by each input parameter/field (`Input1`, `Input2`, ...). Specific values/predicates are listed in `D` (right-aligned), and marked with `"O"` (bold 12pt, centered) in the corresponding `UTCID` column(s).
   - **Confirm (`Rows 31–38`):** `A31 = "Confirm"`. Sub-groups in `B`: `Return`, `Exception`, `Log message`. Expected values in `D` (right-aligned), marked with `"O"` in matching `UTCID` columns.
   - **Result (`Rows 39–42`):** `A39 = "Result"`.
     - `Row 39`: `Type(N : Normal, A : Abnormal, B : Boundary)` -> values `N`, `A`, or `B` (centered).
     - `Row 40`: `Passed/Failed` -> values `P` or `F` (centered; blank = Untested).
     - `Row 41`: `Executed Date` (`MM/DD`).
     - `Row 42`: `Defect ID` (row height `80pt`).

### 4. Test Case Types & Statistics Formulas

- **Test Case Types:**
  - **Normal (`N`):** Valid inputs/preconditions verifying standard business workflows.
  - **Abnormal (`A`):** Invalid inputs/states/exceptions.
  - **Boundary (`B`):** Upper/lower limits, zero, empty, null, boundary dates/counts.
  - *(Note: Phase 1 also identifies **Edge Cases (`E`)**; when mapping into the Excel template, non-overlapping Edge Cases are tagged as `A`, `B`, or `N` depending on whether they test an exception/invalid state, a limit/null boundary, or a rare valid combination.)*
- **`Statistics` Sheet Formulas:**
  - Per-function row `r` pulls `A7, C7, F7, L7, M7, N7, O7` from that function's sheet (e.g., `='Function 1'!A7`).
  - `Sub total` (`Row 17`): `=SUM(C10:C16)` .. `=SUM(I10:I16)` (**Template Caveat:** when adding >5 functions, the `Sub total` row must move down and its `SUM(...)` range must be expanded!).
  - `Test coverage` (`D19`): `=(C17+D17)*100/(I17)` (`%` of executed TCs over total).
  - `Test successful coverage` (`D20`): `=C17*100/(I17)` (`%` of passed TCs over total).
  - `Normal case` (`D21`): `=F17*100/I17`
  - `Abnormal case` (`D22`): `=G17*100/I17`
  - `Boundary case` (`D23`): `=H17*100/I17`

### 5. Formatting, Styles & Column Widths
- **Colors:** Dark Navy (`#000080`) for `Cover`/`Statistics` headers and `Function` sheet section banners (`Condition`, `Confirm`, `Result`, `UTCID` row); Slate Blue (`#333399`) for `Functions` table header; Light Green (`#CCFFCC`) for `Guideline`.
- **Fonts:** 20pt Bold (Sheet titles), 12pt Bold (mark `"O"`), 10pt Regular/Bold (`Cover`/`Functions`/`Statistics`), 8pt Regular/Bold (`Function` sheets).
- **Function Sheet Column Widths:** `A=6.8–8.2`, `B=13.3`, `C=10.8`, `D=11.3`, `E=1.8` (spacer), `F..U=2.8` (narrow checkbox columns for `"O"`, `N/A/B`, `P/F`).

---

## PART B: Backend Source Code Scan & Summary Counts

### 1. Grand Total Metrics

| Metric | Count | Notes |
|---|---:|---|
| **Total Production `.java` Files Scanned** | **307** | 100% of `roms-backend/src/main/java/com/roms/**` |
| **Total Concrete Methods + Logic Ctors + Repo Signatures** | **706** | Excludes 157 pure service interface contracts, 114 plain/no-arg ctors, and Lombok-generated methods |
| **`UNIT_TEST_CANDIDATE`** | **221** (31.3%) | Independent business/validation/mapping/security/parsing logic testable with JUnit 5 + Mockito |
| **`INTEGRATION_TEST_CANDIDATE`** | **181** (25.6%) | Requires DB/JPA queries, pessimistic locks, Redis, Spring Security filter chain, TX lifecycle, or external SDK/OS printers |
| **`NOT_PRIORITY`** | **304** (43.1%) | Simple delegates, trivial getters/factories, standard derived JPA queries, pure config beans, and private helpers covered via callers |

### 2. Breakdown by Layer / Package

| Package / Group | Files | Methods / Signatures Analyzed | `UNIT_TEST_CANDIDATE` | `INTEGRATION_TEST_CANDIDATE` | `NOT_PRIORITY` |
|---|---:|---:|---:|---:|---:|
| `com.roms` + `common` + `config` + `exception` + `security` + `websocket` + `integration` | 38 | 112 | 48 | 6 | 58 |
| `controller` | 26 | 126 | 20 | 92 | 14 |
| `entity` | 25 | 13 *(+24 plain ctors)* | 13 | 0 | 0 |
| `enums` | 9 | 0 | 0 | 0 | 0 |
| `repository` | 25 | 150 | 0 | 76 | 74 |
| `mapper` | 13 | 29 | 24 | 0 | 5 |
| `dto` | 102 | 23 *(+49 plain ctors)* | 5 | 0 | 18 |
| `service` + `service/impl` (A–M) | 42 | 146 *(+80 iface contracts)* | 58 | 1 | 87 |
| `service` + `service/impl` (O–Z) | 27 | 108 *(+77 iface contracts)* | 53 | 6 | 49 |
| **TOTAL** | **307** | **706** | **221** | **181** | **304** |

---

## PART C: Critical Business Methods (Highest Priority for Unit Testing)

1. **Order & Kitchen Lifecycle:**
   - `OrderServiceImpl`: `createOrder`, `cancelOrder`, `cancelOrderItem`, `completeOrderItem`, `returnSessionDirectSaleItems` (BOM aggregation, deadlock-safe lock ordering, proportional stock restoration, partial-cancel split, direct-sale return delta).
   - `KitchenServiceImpl`: `acceptOrder`, `cookAll`, `readyAll`, `updateOrderItemStatus` (FIFO, strict state transitions, RBAC per transition, parent cascade).
2. **Billing & Promotions:**
   - `BillServiceImpl`: `getBillPreview`, `checkout`, `getBills` (VAT inclusive/exclusive, tax-rate grouping & `HALF_UP` rounding, promotion validation & locking, split payment reconciliation).
   - `PromotionServiceImpl`: `createPromotion`, `updatePromotion`, `getValidPromotions`, `computeStatusBadge` (date boundaries, `maxUses` limits, `PERCENT` vs `FIXED_AMOUNT`).
3. **Menu Availability, BOM & Excel Importers:**
   - `MenuAvailabilityServiceImpl`: `updateMenuStatus`, `checkSellability`, `autoPauseMenuItemsWithInsufficientStock`.
   - `MenuExcelServiceImpl.importMenu` (2-sheet validation, cross-category conflicts, SHA-256 duplicate confirmation token).
   - `MenuItemExcelServiceImpl.importMenuItems` & `IngredientExcelServiceImpl.importIngredients` (row-level error tolerance, upsert semantics).
   - `MenuItemImageServiceImpl.uploadImage` (magic-byte MIME verification, Cloudinary rollback compensation).
   - `MenuItemServiceImpl`: `getMenuItems`, `getMenuItem`, `createMenuItem`, `updateMenuItem` (RBAC visibility, BOM gating, tax fallback).
4. **Inventory, Purchases & Sessions:**
   - `PurchaseServiceImpl`: `createPurchase`, `correctPurchaseItem` (deadlock-safe locking, delta stock adjustment).
   - `InventoryCheckServiceImpl.createInventoryCheck` (discrepancy adjustment & auto-pause).
   - `ServiceSessionServiceImpl`: `openSession`, `closeSession`, `transferTable`.
   - `TableServiceImpl`: `createTable`, `updateTable`, `updateTableStatus`; `AreaServiceImpl`: `createArea`, `updateArea`, `updateAreaStatus`.
5. **Security, Auth, WebSocket & AI:**
   - `AuthServiceImpl`: `login`, `refresh`, `forgotPassword`, `verifyOtp`, `resetPassword`; `UserServiceImpl`: `createUser`, `updateUser`, `updateUserStatus`, `deleteUser`, `changePassword`.
   - `JwtTokenProvider`, `JwtAuthenticationFilter`, `TokenHashUtil`, `WebSocketAuthChannelInterceptor`, `StompDestinations`.
   - `AiAssistantServiceImpl.getRecommendations` & `DashboardServiceImpl` (`getOverview`, `getBestSellingDishes`, `getDailyTrends`).
   - `GlobalExceptionHandler` (all 13 handlers).

---

## PART D: Unclear Business Rules (`NEED CONFIRMATION`)

1. **Allergy safety fallback (`AiAssistantServiceImpl.recommendFromMenuItems`):** When all available dishes contain the diner's allergen, the code falls back to `nonAllergicItems = availableItems` (recommending allergenic dishes). Should this return an empty list with an allergy warning instead?
2. **BOM-less MenuItem sellability (`AiAssistantServiceImpl` vs `MenuAvailabilityServiceImpl`):** `AiAssistantServiceImpl.checkLiveSellability` returns `true` when `recipeItems` is empty, whereas `MenuAvailabilityServiceImpl.checkSellability` returns `false` ("no BOM"). Also in `MenuAvailabilityServiceImpl.checkSellability`, if a recipe has `quantityRequired <= 0`, `maxPossibleQuantity` evaluates to `0` even when `sellable == true`.
3. **Butter normalization bug (`AiAssistantServiceImpl.normalize`):** Replaces `\bbơ\b` before `"bơ tỏi"`, making `"butter_toi"` unreachable in `matchesIngredient`.
4. **Returned quantities in Dashboard & Bill:**
   - `OrderItemRepository` (`sumRevenueBetweenDates`, `sumRevenueGroupedByDate`, `findTopSellingDishes`) sums `oi.quantity` without subtracting `oi.returnedQuantity`. Should returned direct-sale items be deducted?
   - `BillServiceImpl.checkout` generates `billCode` via `findMaxSequenceForDate + 1` without a global date-sequence lock (concurrent checkouts across different tables could collide).
5. **Order cancellation & direct-sale return guards (`OrderServiceImpl`):**
   - `createOrder`: defaults `taxRate` to `8.00` when `menuItem.taxCategory == null`, and allows duplicate `menuItemId` lines in one order.
   - `cancelOrder`: skips non-`PENDING` items instead of blocking if a `PENDING` order somehow contains `COOKING`/`READY` items; `cancelOrderItem` does not check `session.status == ACTIVE` or `order.status == PENDING`.
   - `returnSessionDirectSaleItems`: negative `delta` (reducing returned qty) deducts stock without rejecting `newBalance < 0`.
6. **Session closing rule (`ServiceSessionServiceImpl.closeSession` vs Javadoc):** Javadoc states sessions with `COMPLETED` or `CANCELLED` orders can close, but code checks `existsByServiceSessionIdAndStatusNot(CANCELLED)` (blocking `COMPLETED` orders without a bill). Also `transferTable` has no in-service `TABLE_ACCOUNT` role check.
7. **Catalog deletion & Excel import gaps:**
   - `CatalogDeletionServiceImpl.deleteMenuItem` permanently deletes Cloudinary images & recipes even when soft-deleting an item referenced by historical `OrderItem`s (and retains unused `menuItemInUse()`).
   - `MenuItemExcelServiceImpl.importMenuItems` lacks `CatalogAccess.requireOwner()` and `MenuContextInvalidator.afterCommit()` (unlike `MenuExcelServiceImpl` and `MenuItemServiceImpl`).
   - `IngredientExcelServiceImpl` & `MenuItemExcelServiceImpl`: malformed non-numeric stock/VAT strings silently default to `0` / `8.00` instead of reporting a row error; duplicate names within the same Excel file are not pre-checked.
8. **User & Table lifecycle inconsistencies (`UserServiceImpl` & `TableServiceImpl`):**
   - `UserServiceImpl.updateUser` does not check `table.getIsActive()` when linking a `TABLE_ACCOUNT` (unlike `createUser`), and only revokes sessions on password change (not role/table change).
   - `UserServiceImpl.deleteUser` soft-deletes without clearing `user.setTable(null)`.
   - `TableServiceImpl.createTable` uses case-sensitive `existsByTableCode` and `updateTableStatus` does not reject `isActive == null`.
9. **Auth, Refresh & OTP edges:**
   - `AuthServiceImpl.refresh` accepts `deviceId` but never validates it against `session.getDeviceId()`.
   - `RefreshTokenServiceImpl.rotateSession` (`expiresAt.isBefore(now)`) vs `findActiveSession` (`expiresAt.isAfter(now)`) differ at `expiresAt == now`.
   - `OtpRedisServiceImpl.storeOtp` maps null/blank email to `otp::hash`.
10. **Settings, Dashboard, Promotion & Tax:**
    - `RestaurantSettingServiceImpl.getSettings` is `@Transactional(readOnly = true)` yet calls `save(...)` when the table is empty.
    - `DashboardServiceImpl.getBestSellingDishes` silently resets `limit <= 0 || > 100` to `5`.
    - `PromotionServiceImpl` does not reject `discountValue <= 0` in service and allows editing promotions that already have `usedCount > 0`.
    - `TaxCategoryServiceImpl` has no upper bound (e.g. `> 100%`) on `rate`.
    - `PurchaseServiceImpl.getPurchases` does not reject `fromDate > toDate`.
11. **Security, Controller & Mapper nuances:**
    - `CatalogDeletionController`, `MenuItemImageController`, and `CategoryController` have no method-level `@PreAuthorize` (relying on service-level `CatalogAccess.requireOwner()` or `SecurityConfig`).
    - `OrderController.cancelOrder` is missing `@Valid` on `CancelOrderRequest`.
    - `UserController.getUsers` has no upper cap on `size` (unlike `ServiceSessionController` and `TableController` which cap at `100`), and `ServiceSessionController`/`TableController`/`UserController` accept arbitrary `sort` property names without an allowlist.
    - `StompDestinations.isAuthorizedToSubscribe` allows `OWNER` on any non-null destination and any role on `/user/...` and `/queue/notifications...`.
    - `UserMapper.toResponse` catches broad `Exception` (masking DB errors as `canDeactivate = true`).

---

## PART E: Detailed Method Inventory, Classification & Test Scenarios

### 1. Infrastructure & Cross-Cutting (`com.roms`, `common`, `config`, `exception`, `security`, `websocket`, `integration`) — 38 Files, 112 Methods

| Package | Class / Interface | Method / Logic Ctor | Classification | Reason / Key Scenarios (N/A/B/E) |
|---|---|---|---|---|
| `com.roms` | `RomsBackendApplication` | `main(String[])` | `NOT_PRIORITY` | Standard Spring Boot entry point |
| `common` | `ApiResponse<T>` | `success(T)`, `success(String,T)`, `error(...)` (5) | `NOT_PRIORITY` | Trivial static response wrappers |
| `common` | `ErrorPayload` | `of(String)`, `of(String,Object)` (2) | `NOT_PRIORITY` | Trivial static factory wrappers |
| `common` | `FinancialReportExcelUtil` | `generateDailyFinancialReportExcel(...)` | `UNIT_TEST_CANDIDATE` | Pure Apache POI `.xlsx` generation, `HALF_UP` rounding, totals row. **N:** Multi-day records -> valid `.xlsx` + totals; **A:** Null element in list -> NPE (`NEED CONFIRMATION`); **B:** Empty list -> headers + `0` totals; **E:** Null `records`/`startDate` (`"Đầu kỳ"`)/`endDate` (today)/null money fields -> `0`, width clamping `[4200, 255*256]` |
| `common` | `FinancialReportExcelUtil` | `safeAmount`, `setMoneyCell`, `setThinBorders` (3) | `NOT_PRIORITY` | Private helpers covered via `generateDailyFinancialReportExcel` |
| `common` | `PageResponse<T>` | `PageResponse(5-arg)`, `from(Page)`, `from(Page,Function)` (3) | `UNIT_TEST_CANDIDATE` | Null `content` -> `emptyList()`, null `Page` -> zeroed `PageResponse`, stream mapping. **N:** Valid `PageImpl`; **A:** Null `mapper` on non-null page -> NPE; **B:** `Page.empty()`; **E:** Null `springPage` or null `content` |
| `config` | `CloudinaryConfig`, `GeminiConfig`, `WebConfig`, `WebSocketConfig` | `@Bean` / config methods (6) | `NOT_PRIORITY` | Pure Spring `@Bean` / registration wiring |
| `config` | `RedisConfig` | `redisConnectionFactory(...)` | `UNIT_TEST_CANDIDATE` | `REDIS_URL` cleaning, URI parsing, `userInfo` split, `rediss` SSL, host/port fallback. **N:** `redis://user:pass@host:6380` & standalone fallback; **A:** Invalid URI -> `IllegalArgumentException`; **B:** Omitted port -> `6379`; **E:** `rediss://:pass@host`, `redis-cli -u "..."` |
| `config` | `RedisConfig` | `stringRedisTemplate`, `redisTemplate`, `cleanRedisUrl` (3) | `NOT_PRIORITY` | Pure `@Bean` templates + private helper |
| `config` | `SecurityConfig` | `securityFilterChain(HttpSecurity)` | `INTEGRATION_TEST_CANDIDATE` | Requires Spring Security filter chain (`MockMvc`) for route matchers & 401/403 JSON handlers |
| `config` | `SecurityConfig` | `passwordEncoder()`, `authenticationManager(...)` (2) | `NOT_PRIORITY` | Trivial 1-line `@Bean` configs |
| `exception` | `BusinessRuleException` | `BusinessRuleException(2-arg)`, `(3-arg)` (2) | `UNIT_TEST_CANDIDATE` | Auto-detects `code` vs `message` via `isErrorCode`. **N:** `(code, msg)` & `(msg, code)`; **B:** `"A"` vs `"a"`; **E:** Both/neither match `isErrorCode`, null args |
| `exception` | `BusinessRuleException` | `isErrorCode`, `resolveCode`, `resolveMessage` (3) | `NOT_PRIORITY` | Private helpers covered via constructors |
| `exception` | `GlobalExceptionHandler` | 13 `@ExceptionHandler` methods | `UNIT_TEST_CANDIDATE` | Independent HTTP status/code/message/details mapping (400, 401, 403, 404, 409, 500). **N:** Each exception maps to expected status & `ApiResponse.error`; **B:** Empty `FieldErrors`; **E:** Duplicate field errors overwrite (`NEED CONFIRMATION`), `handleGenericException` masks internal message |
| `security` | `JwtAuthenticationFilter` | `doFilterInternal(...)` | `UNIT_TEST_CANDIDATE` | Bearer extraction, JWT validation, active user + active DB session check, `try/catch` safety. **N:** Valid token + active user + active session -> sets `SecurityContext`; **A:** Missing/invalid token, inactive user, revoked/expired session, repo exception -> continues chain unauthenticated; **B:** `expiresAt == now` -> rejected |
| `security` | `JwtAuthenticationFilter` | `extractToken` (1) | `NOT_PRIORITY` | Private helper covered via `doFilterInternal` |
| `security` | `JwtTokenProvider` | `init`, `generateAccessToken`(x2), `parseClaims`, `validateToken`, `getUserId`, `getRole`, `getSessionId` (8) | `UNIT_TEST_CANDIDATE` | JJWT HS256 signing/parsing & key length (`>= 32` bytes). **N:** Generate & parse claims/role/userId/sid; **A:** `<32` byte secret (`IllegalStateException`), expired/tampered/malformed JWT (`JwtException`/`false`), non-numeric `sub`/`sid`; **B:** Exact 32-byte vs 31-byte secret, `exp=0`; **E:** Multi-byte UTF-8 secret, numeric vs String `sid` |
| `security` | `SecurityUtils` | `getCurrentUserPrincipal()` | `UNIT_TEST_CANDIDATE` | `SecurityContextHolder` inspection. **N:** Authenticated `UserPrincipal` -> `Optional.of`; **A:** Null auth / unauthenticated / anonymous String -> `Optional.empty()` |
| `security` | `SecurityUtils` | `getCurrentUserId`, `Role`, `SessionId`, `TableId` (4) | `NOT_PRIORITY` | 1-line `Optional.map` delegates |
| `security` | `TokenHashUtil` | `generateRandomToken`, `sha256`, `matches` (3) | `UNIT_TEST_CANDIDATE` | `SecureRandom` Base64 (43 chars), SHA-256 hex, constant-time `MessageDigest.isEqual`. **N:** Hash & match; **A:** `null` to `sha256` -> `IllegalArgumentException`, mismatch -> `false`; **B:** `""`; **E:** `null` args to `matches` -> `false`, uppercase hex -> `false` |
| `security` | `UserPrincipal` | `create(User, Long)`, `getAuthorities()` (2) | `UNIT_TEST_CANDIDATE` | Null-safe `tableId`, `Boolean.TRUE.equals(isActive)`, `"ROLE_" + role.name()`. **N:** Active user w/ table; **A:** `user==null` or `role==null` -> NPE; **E:** `table==null`, `isActive==null` |
| `security` | `UserPrincipal` | 6 simple getters (`getPassword`, `getUsername`, etc.) | `NOT_PRIORITY` | Simple field/constant getters |
| `websocket` | `OrderEventPublisher` | `publishOrderCreated`, `StatusChanged`, `ItemStatusChanged`, `DishReady` (4) | `UNIT_TEST_CANDIDATE` | Null-safe field extraction, topic routing, `COMPLETED`/`CANCELLED` ready-dish removal. **N:** Full order/item -> publishes to kitchen & session topics (+ ready-dishes on `READY`/`COMPLETED`/`CANCELLED`); **B:** `totalItems=0`; **E:** Null `serviceSession`/`table`/`menuItem` |
| `websocket` | `StompDestinations` | `sessionOrders`, `extractSessionId`, `isAuthorizedToSubscribe` (3) | `UNIT_TEST_CANDIDATE` | Regex extraction & WebSocket RBAC matrix. **N:** Role/topic access (`OWNER`, `KITCHEN_STAFF`, `SERVICE_STAFF`, `TABLE_ACCOUNT` own table); **A:** `null` sessionId (`IllegalArgumentException`), cross-table `TABLE_ACCOUNT` -> `false`; **B:** `0L`; **E:** Overflow sessionId in regex -> `null`, `/user/...` & `OWNER` (`NEED CONFIRMATION`) |
| `websocket` | `StompDestinations` | 7 static constant getters | `NOT_PRIORITY` | Trivial 1-line getters |
| `websocket` | `StompEventPublisher` | `publishAfterCommit`, `publishToUserAfterCommit` (2) | `INTEGRATION_TEST_CANDIDATE` | Relies on Spring `TransactionSynchronizationManager` commit/rollback lifecycle |
| `websocket` | `StompEventPublisher` | `send`, `sendToUser` (2) | `UNIT_TEST_CANDIDATE` | Wraps `SimpMessagingTemplate` in `try/catch` so broker errors don't crash caller. **N:** Delegates send; **A:** `MessagingException` caught & logged |
| `websocket` | `WebSocketAuthChannelInterceptor` | `preSend(Message, MessageChannel)` | `UNIT_TEST_CANDIDATE` | `CONNECT` (JWT + active user + active session + header mutability) & `SUBSCRIBE` (RBAC + session table lookup). **N:** Valid CONNECT & SUBSCRIBE; **A:** Missing token (`AuthenticationCredentialsNotFoundException`), invalid/expired session (`BadCredentialsException`), unauthorized subscribe (`AccessDeniedException`); **B:** `expiresAt == now`; **E:** Null accessor, immutable accessor, non-existent sessionId |
| `websocket` | `WebSocketAuthChannelInterceptor` | `handleConnect`, `handleSubscribe` (2) | `NOT_PRIORITY` | Private helpers covered via `preSend` |
| `integration` | `CloudinaryClientAdapter` / `Impl` | `upload`, `delete` (2 impl + 2 iface) | `INTEGRATION_TEST_CANDIDATE` (impl) / `NOT_PRIORITY` (iface + `requireConfigured`) | Calls external Cloudinary SDK (`upload`/`destroy`) + `https://` & length validation |
| `integration` | `GeminiClientAdapter` / `Impl` | `GeminiClientAdapterImpl(3-arg)`, `isConfigured()` (2) | `UNIT_TEST_CANDIDATE` | Trims `apiKey` & `model`, blank `model` defaults to `"gemini-1.5-flash"`. **N:** Valid key/model; **B:** Blank/null `apiKey` -> `isConfigured()=false` |
| `integration` | `GeminiClientAdapterImpl` | `generateContent(GeminiGenerateRequest)` | `INTEGRATION_TEST_CANDIDATE` | HTTP POST to Google Gemini API via `RestClient` |
| `integration` | `GeminiClientAdapterImpl` + DTOs | `generateText`(x2), `GeminiContent`/`Request` factories (6) + 4 iface decls | `NOT_PRIORITY` | Trivial 2-line delegates / static factories / interface contracts |
| `integration.dto` | `GeminiGenerateResponse` | `getFirstText()` | `UNIT_TEST_CANDIDATE` | Nested null/empty-list extraction. **N:** Returns first text; **B:** Empty `candidates`/`parts` -> `""`; **E:** Null `candidates`/`content`/`parts`/`text` -> `""`, null element -> NPE (`NEED CONFIRMATION`) |

---

### 2. Data Layer (`entity`, `enums`, `repository`, `mapper`, `dto`) — 174 Files

- **`enums/` (9 files, 0 methods):** Pure enum constants (`DiscountType`, `MenuItemStatus`, `OrderItemStatus`, `OrderStatus`, `PaymentMethod`, `ServiceSessionStatus`, `StockMovementType`, `StockStatus`, `UserRole`).
- **`entity/` (25 files):**
  - `UNIT_TEST_CANDIDATE` (13): `ServiceSession.ensureSessionCode()` (`@PrePersist` `"S-" + 12 hex` when null/blank) + 12 explicit defaulting constructors (`Category` 7-arg & 8-arg, `Ingredient` 8-arg, `MenuItem` 9-arg, `MenuItemImage` 6-arg, `Order` 9-arg, `OrderItem` 12-arg, `Purchase` 7-arg, `RestaurantTable` 7-arg, `ServiceSession` 8-arg, `User` 10-arg & 11-arg).
  - `NOT_PRIORITY` (24 plain/no-arg constructors excluded from candidate counts).
- **`repository/` (25 interfaces, 150 signatures):**
  - `INTEGRATION_TEST_CANDIDATE` (76): Custom `@Query` (JPQL/native SQL, `JOIN FETCH`, SpEL filters, `SUM`/`GROUP BY` aggregations, `@Modifying` bulk updates) and `@Lock(PESSIMISTIC_WRITE)` methods across `AreaRepository`(1), `BillRepository`(4), `CategoryRepository`(2), `ExpenseRepository`(3), `IngredientRepository`(5), `MenuItemImageRepository`(1), `MenuItemRepository`(8), `OrderItemRepository`(9), `OrderRepository`(6), `PromotionRepository`(5), `PurchaseRepository`(2), `RecipeItemRepository`(6), `RefreshTokenRepository`(2), `RestaurantTableRepository`(3), `ServiceSessionRepository`(3), `TableTransferHistoryRepository`(1), `UserRepository`(2), etc.
  - `NOT_PRIORITY` (74): Standard Spring Data JPA derived queries (`findBy...`, `existsBy...`, `countBy...`).
- **`mapper/` (13 files, 29 explicit methods/ctors):**
  - `UNIT_TEST_CANDIDATE` (24):
    - `CategoryMapper.updateEntity` (trim + NPE on null)
    - `ExpenseMapper`: `toResponse` (`CANCELLED` vs `ACTIVE` from `cancelledAt`), `toEntity` (null guard + trim), `updateEntity` (null fallback on `name`)
    - `IngredientMapper`: `toEntity` (`currentStock=0`, `isActive=true`, trim), `toResponse`, `computeStockStatus` (`null/<=0 -> OUT_OF_STOCK`, `<=min -> LOW`, else `NORMAL`)
    - `InventoryCheckMapper`: `toItemResponse`, `toResponse` (null `items -> emptyList`)
    - `MenuItemMapper`: `toReadResponse`, `updateEntity` (conditional `isDirectSale`/`status` + trim), `toResponse`
    - `PurchaseMapper`: `toItemResponse`, `toResponse`, `toDetailResponse`
    - `RecipeItemMapper`: `toItemResponse`, `toResponse`
    - `StockMovementMapper.toResponse` (4 nullable reference FKs)
    - `TableMapper`: `toResponse`, `toResponseWithStatus` (`OUT_OF_SERVICE` > `OCCUPIED` > `EMPTY`), `toSessionResponse`, `toTransferHistoryResponse`
    - `UserMapper`: `toResponse` (optional `ServiceSessionRepository`, `try/catch`, `tableRealtimeStatus`, `canDeactivate` for `TABLE_ACCOUNT`), `toProfileResponse`
  - `NOT_PRIORITY` (5): `CategoryMapper.toResponse`, `MenuItemImageMapper.toResponse`, `RestaurantSettingMapper.toResponse`, `TaxCategoryMapper.toResponse`, `UserMapper(ctor)`.
- **`dto/` (102 files / 107 types):**
  - `UNIT_TEST_CANDIDATE` (5): `AiRecommendationRequest.getEffectiveMessage()` (blank/null `message` falls back to `query`), `MenuExcelImportError.formatted()` (null `row`/`column` handling), `AiRecommendationItem(7-arg)` (`isSellable` defaults `true`), `AiRecommendationResponse()` & `(2-arg)` (`recommendations` defaults `ArrayList`).
  - `NOT_PRIORITY` (18 explicit Jackson/alias getters + 49 plain constructors).

---

### 3. Controllers (`com.roms.controller`) — 26 Files, 126 Methods

- **`UNIT_TEST_CANDIDATE` (20 methods with controller-level logic):**
  1. `AiAssistantController.getRecommendations` — null request body fallback to `new AiRecommendationRequest()`.
  2. `AuthController`: `login` (`deviceId` fallback to `User-Agent` + HttpOnly `Set-Cookie`), `refresh` (cookie blank/null check -> `UnauthorizedException` + `User-Agent` + cookie rotation), `logout` (cookie clearing `Max-Age=0` + `204`).
  3. `DashboardController.exportDailyReportExcel` — `.xlsx` headers & dynamic `LocalDate.now()` filename.
  4. `IngredientController`: `downloadTemplate`, `exportIngredients` — `.xlsx` `Content-Type` & `Content-Disposition` headers.
  5. `InventoryCheckController.createInventoryCheck` — null-safe `currentUser != null ? currentUser.getId() : null`.
  6. `MenuExcelController`: `template` (`.xlsx` download headers), `invalidUpload` (`@ExceptionHandler` -> `400 VALIDATION_ERROR`).
  7. `MenuItemController`: `downloadTemplate`, `exportMenuItems` (`.xlsx` download headers).
  8. `MenuItemImageController.invalidUpload` — `@ExceptionHandler` -> `400 VALIDATION_ERROR`.
  9. `PurchaseController.createPurchase` — null-safe `currentUser` ID extraction.
  10. `ServiceSessionController`: `getSessions` (custom `sort[]` array branching + `page>=0` & `size in [1,100]` clamping), `getTransferHistory` (`page/size` clamping + hardcoded `DESC transferredAt`).
  11. `StaffCallController`: `callStaff` (`TABLE_ACCOUNT` table ownership check + repo lookup + `StaffCallEvent` STOMP), `acknowledgeStaffCall` (repo lookup + `StaffCallAckEvent` STOMP).
  12. `TableController.getTables` — custom `sort[]` branching + `page/size` clamping.
  13. `UserController.getUsers` — custom `sort[]` branching + `page/size` lower-bound clamping (no upper cap).
- **`INTEGRATION_TEST_CANDIDATE` (92 methods):** Pure 1-line service delegates protected by `@PreAuthorize`, `@Valid`, `@Validated` (`@Min`), `@DateTimeFormat`, `MultipartFile` binding, `Pageable`/`Page` JSON serialization, or `Location` URI creation across `AreaController`(4), `AuthController`(4), `BillController`(7), `CategoryController`(2), `DashboardController`(3), `ExpenseController`(5), `IngredientController`(8), `InventoryCheckController`(2), `KitchenController`(6), `MenuAvailabilityController`(2), `MenuExcelController`(2), `MenuItemController`(3), `MenuItemImageController`(1), `OrderController`(5), `PromotionController`(7), `PurchaseController`(3), `RecipeItemController`(5), `RestaurantSettingController`(2), `ServiceSessionController`(6), `StockMovementController`(1), `TableController`(5), `TaxCategoryController`(1), `UserController`(8).
- **`NOT_PRIORITY` (14 methods):** 12 trivial 1-line public delegates without `@PreAuthorize`/`@Valid` (`CatalogDeletionController` 2, `CategoryController` 2, `MenuItemController` 2, `MenuItemImageController` 1, `OrderController` 2, `RestaurantSettingController` 1, `TaxCategoryController` 2) + 2 private cookie helpers in `AuthController`.

---

### 4. Service Layer (A–M) — 42 Files (20 Interfaces, 22 Concrete Classes), 146 Concrete Methods

# ROMS Service Layer Audit Report (A–M) — Part 1 of 2

> **Scope scanned (read-only):** `d:\FPT_Uni\SEP_ban2\roms-backend\src\main\java\com\roms\service\` and `impl\` for all Java files starting with **A through M**.  
> **Note on `EmailService*` & helper classes:** `EmailService.java` / `EmailServiceImpl.java` start with `E` (within A–M, though omitted from the example prefix list), and `service/impl/` also contains two non-interface helper classes (`CatalogAccess.java`, `MenuContextInvalidator.java`). Both are included and explicitly broken out in the counts below so nothing is missed or double-counted.

---

## 1. Exact File & Method Inventory Counts

### 1.1 File Counts
| Category | Count | Details |
|---|---:|---|
| **Service Interfaces (`service/`)** | **20** | 19 matching explicit prefixes (`AiAssistant*`..`Menu*`) + `EmailService` |
| **Impl Classes (`service/impl/*Impl.java`)** | **20** | 1-to-1 implementations of the 20 interfaces |
| **Non-Impl Helper/Component Classes (`service/impl/`)** | **2** | `CatalogAccess` (package-private utility), `MenuContextInvalidator` (`@Component`) |
| **Total Java Files Scanned** | **42** | 20 interfaces + 22 classes in `impl/` |

### 1.2 Method Counts (No Double-Counting)
*Note: Constructors, anonymous `TransactionSynchronization.afterCommit()` overrides, and inner DTO/record boilerplate are excluded from method counts and noted per class.*

| Metric | Count | Breakdown |
|---|---:|---|
| **Interface Contract Methods** (no default bodies) | **80** | 79 across the 19 listed-prefix interfaces + 1 in `EmailService` |
| **Impl `@Override` Methods** | **80** | Exact 1-to-1 implementations of the 80 interface contracts |
| **Helper Public/Package-Private Methods** | **2** | `CatalogAccess.requireOwner()`, `MenuContextInvalidator.afterCommit()` |
| **Private Helper Methods in `impl/`** | **64** | Internal helpers across 13 impl classes |
| **Total Methods in `impl/`** | **146** | **82** callable (public/package-private) + **64** private helpers |

### 1.3 Per-Class Count & Classification Summary

| Interface (Contracts) | Impl / Class | Public/Pkg Methods | Private Methods | Total Impl Methods | UNIT_TEST_CANDIDATE | INTEGRATION_TEST_CANDIDATE | NOT_PRIORITY |
|---|---|---:|---:|---:|---:|---:|---:|
| `AiAssistantService` (1) | `AiAssistantServiceImpl` | 1 | 18 | 19 | 1 | 0 | 18 (private helpers) |
| `AreaService` (4) | `AreaServiceImpl` | 4 | 1 | 5 | 4 | 0 | 1 (private helper) |
| `AuthService` (7) | `AuthServiceImpl` | 7 | 0 | 7 | 6 | 0 | 1 (`getProfile`) |
| `BillService` (7) | `BillServiceImpl` | 7 | 1 | 8 | 3 | 0 | 5 (2 lookups, 2 overloads, 1 private) |
| — | `CatalogAccess` | 1 | 0 | 1 | 1 | 0 | 0 |
| `CatalogDeletionService` (2) | `CatalogDeletionServiceImpl` | 2 | 3 | 5 | 2 | 0 | 3 (private helpers) |
| `CategoryService` (4) | `CategoryServiceImpl` | 4 | 2 | 6 | 3 | 0 | 3 (`createCategory`, 2 private) |
| `DashboardService` (4) | `DashboardServiceImpl` | 4 | 2 | 6 | 3 | 0 | 3 (`exportDailyReportExcel`, 2 private) |
| `EmailService` (1) | `EmailServiceImpl` | 1 | 0 | 1 | 1 | 0 | 0 |
| `ExpenseService` (5) | `ExpenseServiceImpl` | 5 | 0 | 5 | 3 | 0 | 2 (`createExpense`, `getExpenseById`) |
| `IngredientExcelService` (3) | `IngredientExcelServiceImpl` | 3 | 5 | 8 | 2 | 0 | 6 (`generateTemplate`, 5 private) |
| `IngredientService` (7) | `IngredientServiceImpl` | 7 | 0 | 7 | 5 | 0 | 2 (`getIngredients`, `getIngredientById`) |
| `InventoryCheckService` (3) | `InventoryCheckServiceImpl` | 3 | 0 | 3 | 1 | 0 | 2 (`getInventoryChecks`, `getInventoryCheckById`) |
| `KitchenService` (6) | `KitchenServiceImpl` | 6 | 4 | 10 | 5 | 0 | 5 (`getKitchenOrderById`, 4 private) |
| `MenuAvailabilityService` (3) | `MenuAvailabilityServiceImpl` | 3 | 0 | 3 | 3 | 0 | 0 |
| `MenuContextCacheService` (6) | `MenuContextCacheServiceImpl` | 6 | 0 | 6 | 4 | 0 | 2 (`saveMenuContext(1-arg)`, `getDefaultTtlSeconds`) |
| — | `MenuContextInvalidator` | 1 | 0 | 1 | 0 | 1 | 0 |
| `MenuContextService` (3) | `MenuContextServiceImpl` | 3 | 1 | 4 | 2 | 0 | 2 (`invalidateContext`, 1 private) |
| `MenuExcelService` (4) | `MenuExcelServiceImpl` | 4 | 10 | 14 | 1 | 0 | 13 (`preview`, `template`, 1-arg overload, 10 private) |
| `MenuItemExcelService` (3) | `MenuItemExcelServiceImpl` | 3 | 8 | 11 | 2 | 0 | 9 (`generateTemplate`, 8 private) |
| `MenuItemImageService` (2) | `MenuItemImageServiceImpl` | 2 | 3 | 5 | 2 | 0 | 3 (private helpers) |
| `MenuItemService` (5) | `MenuItemServiceImpl` | 5 | 6 | 11 | 4 | 0 | 7 (4-arg overload, 6 private) |
| **TOTAL (20 interfaces, 80 contracts)** | **22 classes** | **82** | **64** | **146** | **58** | **1** | **87** (23 public + 64 private) |

*(Private helper methods are classified `NOT_PRIORITY` as standalone targets because they are exercised through their public `UNIT_TEST_CANDIDATE` callers, with their branches explicitly covered in those callers' N/A/B/E scenarios.)*

---

## 2. Detailed Breakdown: Classes A through E

### 2.1 `AiAssistantService` / `AiAssistantServiceImpl`
- **Dependencies:** `GeminiClientAdapter`, `MenuContextService`, `MenuItemRepository`, `RecipeItemRepository`, `ObjectMapper`
- **Inner types:** `AiRawResponse`, `AiRawItem` (POJOs)
- **Public Method (1):**
  - `public AiRecommendationResponse getRecommendations(AiRecommendationRequest request)` (`@Transactional(readOnly = true)`)
    - **Purpose:** Recommends sellable dishes or answers diner questions using Gemini AI with DB live-sellability filtering, falling back to a rule-based DB recommender on unconfigured/failed/unparseable AI responses.
    - **Params & Return:** `(AiRecommendationRequest request)` -> `AiRecommendationResponse`
    - **Exceptions:** Catches all `Exception` from Gemini/JSON parsing and falls back; no checked/unchecked thrown intentionally.
    - **Branching:** `request != null`; `geminiClientAdapter.isConfigured()`; try/catch Gemini call; `parsedResponse != null`; `recommendations` non-empty; `menuItemId != null && > 0`; `DISCONTINUED` filter; `checkLiveSellability`; `reason` empty fallback; `aiMessage` blank fallback; delegates to `recommendFromMenuItems`.
    - **Business Rules:** (1) Never return `DISCONTINUED` or non-sellable dishes; (2) Validate AI-returned IDs against DB; (3) If Gemini fails/unconfigured, run DB fallback (greeting/chit-chat -> empty list; restaurant info -> polite refusal + empty list; allergen exclusion; specific ingredient/dish search -> exact match or empty list; general/combo scoring).
    - **Classification:** `UNIT_TEST_CANDIDATE` — Rich orchestration, fallback, live-sellability filtering, scoring, allergy filtering, and text normalization logic.
    - **Test Scenarios:**
      - **N1:** Configured Gemini returns valid JSON with 2 `AVAILABLE` & stocked `menuItemId`s -> returns both with `isSellable=true`, AI message & reasons.
      - **N2:** Gemini unconfigured (`isConfigured()=false`) + specific ingredient query ("món có thịt bò") -> returns matching stocked beef dishes with ingredient reason.
      - **N3:** Gemini unconfigured + general combo query (`partySize=4`, "gia đình") -> selects balanced combo up to 4 items across categories.
      - **A1:** Gemini throws runtime/timeout exception -> logs warning, activates DB fallback seamlessly.
      - **A2:** Gemini returns invalid JSON / markdown-fenced malformed JSON -> `parseAiResponse` returns `null`, triggers DB fallback.
      - **A3:** Gemini hallucinates non-existent `menuItemId` or `DISCONTINUED` item or out-of-stock item -> filtered out from `recommendations`.
      - **A4:** Specific ingredient query for unavailable ingredient ("cá hồi") -> returns polite "not available" message and empty `recommendations`.
      - **A5:** Restaurant info query ("wifi pass", "mấy giờ mở cửa") or greeting ("xin chào") -> returns reply with empty `recommendations`.
      - **B1:** `partySize = 0` or negative -> treated as `0` (not family combo unless keyword matches); `partySize = 3` -> combo up to 3 items; `partySize = 4` -> combo up to 4 items.
      - **B2:** AI returns >4 vs 0 recommendations; specific search caps at 4 (`recommendations.size() >= 4 break`).
      - **E1:** `request == null` or all fields null/blank -> treated as greeting/chit-chat, no NPE.
      - **E2:** Gemini returns valid JSON with empty `message` and empty `recommendations` -> uses default polite message `"Dạ, em có thể giúp gì thêm cho quý khách ạ?"`.
      - **E3 (Risk / NEED CONFIRMATION):** All available items contain user's `allergies` -> code falls back to `nonAllergicItems = availableItems` (recommends allergenic food!). **NEED CONFIRMATION:** Should this return empty list with allergy warning instead?
      - **E4 (NEED CONFIRMATION):** `MenuItem` has NO `recipeItems` -> `AiAssistantServiceImpl.checkLiveSellability` returns `true`, whereas `MenuAvailabilityServiceImpl.checkSellability` returns `false` (requires BOM). Confirm intended behavior.
      - **E5 (Bug/Edge):** `normalize("bơ tỏi")` replaces `\bbơ\b` before `bơ tỏi` -> yields `"b_butter toi"`, so `matchesIngredient` check for `"butter_toi"` is unreachable.
- **Private Helpers (18, all `NOT_PRIORITY` — exercised via `getRecommendations`):**
  - `recommendFromMenuItems(AiRecommendationRequest)` — DB fallback engine (branches: empty availableItems, greeting, info query, ingredient map + inference fallback, allergy filter, specific search vs combo/general scoring).
  - `isGreetingOrChitChat(String)` — greeting keyword matcher.
  - `isRestaurantInfoQuery(String)` — info/policy keyword matcher.
  - `getRestaurantInfoReply()` — constant string.
  - `isSpecificIngredientOrDishQuery(String)` — regex/keyword check for ingredient/dish queries.
  - `findMatchingIngredient(MenuItem, List<String>, String)` — checks recipe ingredients -> name -> description.
  - `matchesIngredient(String, String)` — pairwise synonym/keyword matching.
  - `calculateScore(...)` — scores featured, drinks, seafood, vegetarian, no-spicy, spicy, token matches.
  - `containsAllergy(MenuItem, String, List<String>)` — checks tôm, hải sản, bò, gà, cay/ớt against ingredients, name, description.
  - `matchesWord(String, String)` — `\bword\b` regex matcher.
  - `generateIntroMessage(...)` — selects intro string by intent flags.
  - `generateDishReason(MenuItem, String, String)` — template reason by matched ingredient or hardcoded dish names.
  - `inferIngredientsFromNameAndDesc(String, String)` — keyword heuristic when `recipe_items` is empty.
  - `checkLiveSellability(MenuItem)` — `AVAILABLE` + active ingredients + `currentStock >= quantityRequired`.
  - `normalize(String)` — lowercase, butter token substitution, NFD accent strip, `đ->d`.
  - `buildSystemInstruction()` — static text block.
  - `buildUserPrompt(AiRecommendationRequest, String)` — builds prompt with `history` (truncates assistant >300 chars), preferences, partySize, allergies, budget.
  - `parseAiResponse(String)` — strips ```` ```json ```` / ```` ``` ```` fences, deserializes via `ObjectMapper`.

---

### 2.2 `AreaService` / `AreaServiceImpl`
- **Dependencies:** `AreaRepository`, `RestaurantTableRepository`
- **Public Methods (4):**
  1. `public List<AreaResponse> getAreas(Boolean isActive)` (`@Transactional(readOnly = true)`)
     - **Purpose:** Lists areas ordered by name with active table counts.
     - **Params & Return:** `(Boolean isActive)` -> `List<AreaResponse>`
     - **Exceptions:** None explicitly thrown.
     - **Branching:** `isActive == null` / `Boolean.TRUE.equals(isActive)` / `else` (`false`).
     - **Business Rules:** Single `GROUP BY` query avoids N+1 for `activeTableCount`; defaults to `0L` if no active tables.
     - **Classification:** `UNIT_TEST_CANDIDATE` — 3-way filter branch + map aggregation.
     - **Scenarios:** **N1:** `isActive=null` returns all areas with mapped counts. **N2:** `isActive=true` / `false` calls corresponding repo methods. **E1:** Area has no entry in `countActiveTablesGroupByArea` -> defaults to `0L`. **E2:** Empty area list -> returns `[]`.
  2. `public AreaResponse createArea(CreateAreaRequest request)` (`@Transactional`)
     - **Purpose:** Creates an active area with unique trimmed name.
     - **Params & Return:** `(CreateAreaRequest request)` -> `AreaResponse`
     - **Exceptions:** `BusinessRuleException("DUPLICATE_AREA_NAME")`
     - **Branching:** `existsByNameIgnoreCase`; try/catch `DataIntegrityViolationException`.
     - **Business Rules:** Name is trimmed; case-insensitive uniqueness; new area starts `isActive=true`, `activeTableCount=0`.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Duplicate check + concurrency exception translation.
     - **Scenarios:** **N1:** Valid unique name (with surrounding spaces) -> trims, saves, returns `isActive=true, activeTableCount=0`. **A1:** `existsByNameIgnoreCase` returns true -> throws `BusinessRuleException(DUPLICATE_AREA_NAME)`. **E1 (Race condition):** `existsByNameIgnoreCase` returns false, `saveAndFlush` throws `DataIntegrityViolationException` -> translated to `BusinessRuleException(DUPLICATE_AREA_NAME)`.
  3. `public AreaResponse updateArea(Long id, UpdateAreaRequest request)` (`@Transactional`)
     - **Purpose:** Renames an existing area under pessimistic lock.
     - **Params & Return:** `(Long id, UpdateAreaRequest request)` -> `AreaResponse`
     - **Exceptions:** `ResourceNotFoundException`, `BusinessRuleException("DUPLICATE_AREA_NAME")`
     - **Branching:** `findByIdForUpdate` empty; `existsByNameIgnoreCaseAndIdNot`; try/catch `DataIntegrityViolationException`.
     - **Business Rules:** Locks row for update; allows keeping same name (id excluded); trims name; computes active table count.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Lock + duplicate check excluding self + DB constraint fallback.
     - **Scenarios:** **N1:** Valid update to new name -> saved and returned with active table count. **N2:** Same name (different case) on same ID -> allowed (`existsByNameIgnoreCaseAndIdNot=false`). **A1:** Non-existent ID -> `ResourceNotFoundException`. **A2:** Name collides with another area -> `BusinessRuleException(DUPLICATE_AREA_NAME)`. **E1:** Concurrent rename causes `DataIntegrityViolationException` -> `BusinessRuleException(DUPLICATE_AREA_NAME)`.
  4. `public AreaResponse updateAreaStatus(Long id, UpdateAreaStatusRequest request)` (`@Transactional`)
     - **Purpose:** Activates or deactivates an area under pessimistic lock.
     - **Params & Return:** `(Long id, UpdateAreaStatusRequest request)` -> `AreaResponse`
     - **Exceptions:** `ResourceNotFoundException`, `BusinessRuleException("AREA_HAS_ACTIVE_TABLES")`
     - **Branching:** `findByIdForUpdate` empty; `Boolean.FALSE.equals(request.getIsActive()) && activeCount > 0`.
     - **Business Rules:** Cannot deactivate an area that still has `activeCount > 0` active tables; lock prevents concurrent table assignment race.
     - **Classification:** `UNIT_TEST_CANDIDATE` — State guard with active-table invariant.
     - **Scenarios:** **N1:** Deactivate area with `activeCount == 0` -> succeeds. **N2:** Activate area regardless of `activeCount` -> succeeds. **A1:** Area not found -> `ResourceNotFoundException`. **A2:** Deactivate area with `activeCount >= 1` -> `BusinessRuleException(AREA_HAS_ACTIVE_TABLES)`. **B1:** `activeCount == 0` vs `1` when `isActive=false`. **E1 (NEED CONFIRMATION):** `request.getIsActive() == null` -> neither `FALSE` nor `TRUE`; sets `area.setIsActive(null)` if DTO lacks `@NotNull`.
- **Private Helper (1, `NOT_PRIORITY`):** `toResponse(Area, long)` — pure DTO builder.

---

### 2.3 `AuthService` / `AuthServiceImpl`
- **Dependencies:** `UserRepository`, `RefreshTokenService`, `JwtTokenProvider`, `PasswordEncoder`, `JwtProperties`, `OtpRedisService`, `EmailService`
- **Public Methods (7):**
  1. `public AuthResult login(LoginRequest request, String deviceId)` (`@Transactional`)
     - **Purpose:** Authenticates user and issues access + refresh tokens.
     - **Params & Return:** `(LoginRequest request, String deviceId)` -> `AuthResult`
     - **Exceptions:** `UnauthorizedException`
     - **Branching:** User not found; `!passwordEncoder.matches`; `!Boolean.TRUE.equals(user.getIsActive())`; `role == TABLE_ACCOUNT` vs staff expiry.
     - **Business Rules:** Tablet accounts (`TABLE_ACCOUNT`) get tablet refresh TTL, other roles get staff TTL; inactive users rejected.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Security checks + role-based TTL branching.
     - **Scenarios:** **N1:** Active staff user with valid credentials -> staff `expiryDays`, session created, JWT generated. **N2:** Active `TABLE_ACCOUNT` -> tablet `expiryDays` (`maxAgeSeconds = expiryDays * 86400`). **A1:** Unknown username -> `UnauthorizedException("Invalid username or password")`. **A2:** Wrong password -> `UnauthorizedException("Invalid username or password")`. **A3:** Inactive user (`isActive=false` or `null`) -> `UnauthorizedException("Account is inactive")`. **E1:** `deviceId` is `null` -> delegated to `refreshTokenService.createSession` without error.
  2. `public AuthResult refresh(String rawRefreshToken, String deviceId)` (`@Transactional`)
     - **Purpose:** Validates and rotates refresh token, issuing a new access + refresh token pair.
     - **Params & Return:** `(String rawRefreshToken, String deviceId)` -> `AuthResult`
     - **Exceptions:** `UnauthorizedException`
     - **Branching:** `rawRefreshToken` null/blank; session not found; `revokedAt != null`; `expiresAt.isBefore(now)`; `!isActive`; `TABLE_ACCOUNT` vs staff TTL.
     - **Business Rules:** Rejects blank, unknown, revoked, or expired tokens and inactive users; rotates session in DB; trims raw token before SHA-256 hashing.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Token validation, expiry/revocation state checks, rotation.
     - **Scenarios:** **N1:** Valid active staff refresh token (with whitespace around it) -> trims, hashes, rotates session, returns new tokens. **N2:** Valid `TABLE_ACCOUNT` refresh token -> uses tablet TTL. **A1:** `rawRefreshToken` is `null` or `"   "` -> `UnauthorizedException("Refresh token is required")`. **A2:** Hash not found -> `UnauthorizedException("Invalid refresh token")`. **A3:** `revokedAt != null` -> `UnauthorizedException("Session has been revoked")`. **A4:** `expiresAt` in past -> `UnauthorizedException("Session has expired")`. **A5:** User inactive -> `UnauthorizedException("Account is inactive")`. **B1:** `expiresAt` 1s in past vs 1s in future. **E1 (NEED CONFIRMATION):** `deviceId` parameter is unused in `refresh` — confirm whether mismatched `deviceId` should be rejected.
  3. `public void logout(UserPrincipal principal)` (`@Transactional`)
     - **Purpose:** Revokes the current user's session on logout.
     - **Params & Return:** `(UserPrincipal principal)` -> `void`
     - **Exceptions:** None.
     - **Branching:** `principal != null && principal.getSessionId() != null`.
     - **Business Rules:** No-op if principal or `sessionId` is null.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Null-safe guard + revocation call.
     - **Scenarios:** **N1:** Principal with `sessionId` -> calls `revokeSession(sessionId)`. **E1:** `principal == null` -> no-op. **E2:** `principal.getSessionId() == null` -> no-op.
  4. `public UserProfileResponse getProfile(Long userId)` (`@Transactional(readOnly = true)`)
     - **Purpose:** Fetches user profile by ID.
     - **Params & Return:** `(Long userId)` -> `UserProfileResponse`
     - **Exceptions:** `ResourceNotFoundException`
     - **Branching:** `orElseThrow`; ternary `user.getTable() != null`.
     - **Business Rules:** Populates `tableId` only if user is linked to a table.
     - **Classification:** `NOT_PRIORITY` — Simple single-row lookup and DTO mapping.
  5. `public void forgotPassword(ForgotPasswordRequest request)`
     - **Purpose:** Generates 6-digit OTP, stores SHA-256 hash in Redis, and emails OTP for active users.
     - **Params & Return:** `(ForgotPasswordRequest request)` -> `void`
     - **Exceptions:** None caught (propagates if Redis/mail throws, though `EmailServiceImpl` catches mail exceptions).
     - **Branching:** `userRepository.findByEmail` present; `Boolean.TRUE.equals(user.getIsActive())`.
     - **Business Rules:** Normalizes email (`trim().toLowerCase(Locale.ROOT)`); prevents user enumeration by silently succeeding when email does not exist or account is inactive; 6-digit zero-padded OTP.
     - **Classification:** `UNIT_TEST_CANDIDATE` — User enumeration prevention & OTP generation/storage flow.
     - **Scenarios:** **N1:** Active user with mixed-case/spaced email -> normalized, 6-digit OTP hashed & stored in Redis, email sent. **A1:** Email not found -> completes silently, no Redis/email calls. **A2:** Inactive user (`isActive=false`/`null`) -> completes silently, no Redis/email calls. **E1:** Redis throws exception during `storeOtp` -> email is NOT sent (ordering check).
  6. `public void verifyOtp(VerifyOtpRequest request)`
     - **Purpose:** Validates OTP against Redis hash with brute-force attempt limit.
     - **Params & Return:** `(VerifyOtpRequest request)` -> `void`
     - **Exceptions:** `BusinessRuleException("OTP_MAX_ATTEMPTS_EXCEEDED" | "OTP_EXPIRED_OR_INVALID" | "INVALID_OTP")`
     - **Branching:** `isMaxAttemptsReached`; `getOtpHash` empty; `!TokenHashUtil.matches`.
     - **Business Rules:** Normalizes email, trims OTP; rejects once max attempts reached (even if OTP matches); increments attempts on mismatch.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Security brute-force & OTP verification logic.
     - **Scenarios:** **N1:** Valid OTP within attempt limit -> succeeds, does not increment attempts. **A1:** Max attempts already reached -> throws `OTP_MAX_ATTEMPTS_EXCEEDED` without checking OTP. **A2:** OTP missing/expired in Redis -> throws `OTP_EXPIRED_OR_INVALID`. **A3:** Wrong OTP -> increments attempts and throws `INVALID_OTP` with remaining/count message. **B1:** Attempt 4 fails -> allowed next try; attempt 5 fails / max reached -> blocked. **E1:** OTP has leading/trailing spaces -> trimmed before matching.
  7. `public void resetPassword(ResetPasswordRequest request)` (`@Transactional`)
     - **Purpose:** Verifies OTP, updates password hash, deletes OTP, and revokes all user refresh sessions.
     - **Params & Return:** `(ResetPasswordRequest request)` -> `void`
     - **Exceptions:** `BusinessRuleException("OTP_MAX_ATTEMPTS_EXCEEDED" | "OTP_EXPIRED_OR_INVALID" | "INVALID_OTP" | "ACCOUNT_INACTIVE")`, `ResourceNotFoundException`
     - **Branching:** `isMaxAttemptsReached`; `getOtpHash` empty; `!matches`; user not found; `!isActive`.
     - **Business Rules:** Same OTP brute-force checks; requires active user; BCrypt encodes and flushes immediately; deletes OTP and revokes all sessions across devices.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Multi-step security state transition & session revocation.
     - **Scenarios:** **N1:** Valid OTP + active user -> password encoded, `saveAndFlush`, `deleteOtp`, `revokeAllUserSessions` called. **A1:** Max attempts exceeded -> `OTP_MAX_ATTEMPTS_EXCEEDED`. **A2:** OTP expired/missing -> `OTP_EXPIRED_OR_INVALID`. **A3:** Wrong OTP -> increments attempts, throws `INVALID_OTP`. **A4:** User deleted after OTP issued -> `ResourceNotFoundException`. **A5:** User inactive -> `ACCOUNT_INACTIVE` (password not updated, OTP not deleted). **E1:** Partial failure if `deleteOtp` or `revokeAllUserSessions` fails after `saveAndFlush` (transaction rolls back DB change, Redis state check).

---

### 2.4 `BillService` / `BillServiceImpl`
- **Dependencies:** `BillRepository`, `ServiceSessionRepository`, `OrderRepository`, `OrderItemRepository`, `PromotionRepository`, `UserRepository`, `RestaurantSettingService`, `StompEventPublisher`
- **Public Methods (7):**
  1. `public BillPreviewResponse getBillPreview(Long sessionId)` (`@Transactional(readOnly = true)`)
     - **Purpose:** Computes itemized bill preview, tax breakdown, and eligible active promotions for an ACTIVE session.
     - **Params & Return:** `(Long sessionId)` -> `BillPreviewResponse`
     - **Exceptions:** `ResourceNotFoundException`, `BusinessRuleException("SESSION_NOT_ACTIVE" | "SESSION_HAS_UNFINISHED_ITEMS")`
     - **Branching:** Session not found; `status != ACTIVE`; any item `PENDING`/`COOKING`/`READY`; `COMPLETED` filter; `effectiveQty <= 0`; `!menuPriceIncludesVat`; `maxUses != null && usedCount >= maxUses`.
     - **Business Rules:** All non-cancelled items must be `COMPLETED`; `effectiveQty = quantity - returnedQuantity` (items <= 0 excluded); when `!menuPriceIncludesVat`, taxes are grouped by `taxRate`, sorted ascending, rounded `HALF_UP` to 2 decimals; promotions exceeding `maxUses` are excluded.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Financial tax grouping, rounding, returned-qty math, promotion filtering.
     - **Scenarios:**
       - **N1:** ACTIVE session, all COMPLETED items, mixed tax rates (8%, 10%), `menuPriceIncludesVat=false`, valid promotions -> accurate subtotal, sorted `taxBreakdowns`, `totalTax`, `amountBeforeDiscount`, promos.
       - **N2:** `menuPriceIncludesVat=true` -> `taxBreakdowns` empty, `totalTax=0`, `amountBeforeDiscount == subtotal`.
       - **A1:** Session not found -> `ResourceNotFoundException`.
       - **A2:** Session `CLOSED` -> `SESSION_NOT_ACTIVE`.
       - **A3:** Session has `PENDING`, `COOKING`, or `READY` item -> `SESSION_HAS_UNFINISHED_ITEMS`.
       - **B1:** Promotion with `usedCount == maxUses` (excluded) vs `usedCount == maxUses - 1` (included).
       - **B2:** Item with `returnedQuantity == quantity` (`effectiveQty=0`) -> excluded; `returnedQuantity = quantity - 1` -> billed for 1.
       - **E1:** All items `CANCELLED` or fully returned -> `subtotal = 0`, `totalTax = 0` (unlike `checkout`, preview does not throw `EMPTY_BILL`).
       - **E2:** Rounding precision (`HALF_UP` scale 2) on fractional subtotal * taxRate (e.g., `33333 * 8 / 100 = 2666.64`).
       - **E3 (NEED CONFIRMATION):** `returnedQuantity > quantity` (bad data) -> `effectiveQty <= 0` safely returns null.
  2. `public BillResponse checkout(Long sessionId, CheckoutBillRequest request)` (`@Transactional`)
     - **Purpose:** Atomically creates Bill, BillItems, Payments, applies promotion, closes ServiceSession, completes Orders, and emits STOMP events.
     - **Params & Return:** `(Long sessionId, CheckoutBillRequest request)` -> `BillResponse`
     - **Exceptions:** `UnauthorizedException`, `ResourceNotFoundException`, `BusinessRuleException("SESSION_NOT_ACTIVE" | "BILL_ALREADY_EXISTS" | "SESSION_HAS_UNFINISHED_ITEMS" | "EMPTY_BILL" | "INVALID_PROMOTION_CODE" | "PROMOTION_INACTIVE" | "PROMOTION_NOT_STARTED" | "PROMOTION_EXPIRED" | "PROMOTION_MAX_USES_REACHED" | "PAYMENT_REQUIRED" | "PAYMENT_AMOUNT_MISMATCH")`
     - **Branching:** Auth check; user lookup; session pessimistic lock; ACTIVE check; duplicate bill check; unfinished items; empty effective items; VAT inclusive flag; promotion code present; promo active/startDate/endDate/`maxUses` pessimistic lock; `PERCENT` (capped) vs `FIXED_AMOUNT` (min); payments null/empty; `totalPaid.compareTo(totalAmount) != 0`; order status `CANCELLED`/`COMPLETED` check.
     - **Business Rules:** Acquires pessimistic lock on `ServiceSession` (and `Promotion` if `maxUses != null`); promo code trimmed & uppercased; `PERCENT` discount rounded `HALF_UP(2)` and capped at `amountBeforeDiscount`; `FIXED_AMOUNT` capped via `.min(amountBeforeDiscount)`; exact payment sum required (`compareTo == 0`); generates `BILL-yyyyMMdd-XXXX`; closes session and marks active orders `COMPLETED`; publishes 3 STOMP events after commit.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Core financial state machine, promo validation/locking, rounding, payment reconciliation.
     - **Scenarios:**
       - **N1:** Valid checkout without promo, single CASH payment matching `totalAmount` -> Bill created (`BILL-yyyyMMdd-0001`), session `CLOSED`, open orders `COMPLETED`, 3 STOMP events published.
       - **N2:** Checkout with `PERCENT` promo (trimmed lowercase code) & split payments (CASH + CARD) -> normalized uppercase, discount `HALF_UP`, `totalAmount = amountBeforeDiscount - discount`.
       - **N3:** Checkout with `FIXED_AMOUNT` promo exceeding `amountBeforeDiscount` -> discount capped to `amountBeforeDiscount`, `totalAmount = 0`.
       - **A1:** Unauthenticated user -> `UnauthorizedException`.
       - **A2:** Session not found / not `ACTIVE` / bill already exists -> respective exceptions.
       - **A3:** Unfinished items -> `SESSION_HAS_UNFINISHED_ITEMS`; all cancelled/returned -> `EMPTY_BILL`.
       - **A4:** Invalid/inactive/not-started/expired/maxed-out promotion -> respective `BusinessRuleException`s.
       - **A5:** `payments` null/empty -> `PAYMENT_REQUIRED`; sum `!= totalAmount` -> `PAYMENT_AMOUNT_MISMATCH`.
       - **B1:** `today.equals(startDate)` and `today.equals(endDate)` -> valid (inclusive); 1 day before `startDate` -> `PROMOTION_NOT_STARTED`; 1 day after `endDate` -> `PROMOTION_EXPIRED`.
       - **B2:** `usedCount == maxUses - 1` (succeeds) vs `usedCount == maxUses` after lock (throws `PROMOTION_MAX_USES_REACHED`).
       - **B3:** `PERCENT` > 100% -> capped at `amountBeforeDiscount`.
       - **E1:** `billRepository.findMaxSequenceForDate` returns `0` vs `9999` -> formats `%04d` (`0001` vs `10000`).
       - **E2:** Orders include one `CANCELLED` and one `COOKING` -> `CANCELLED` preserved, `COOKING` set to `COMPLETED`.
       - **E3 (NEED CONFIRMATION):** `billCode` sequence generation (`findMaxSequenceForDate + 1`) lacks global date-sequence lock -> two different tables checking out concurrently could collide on `billCode` unique constraint.
  3. `public BillResponse getBillById(Long id)` — `NOT_PRIORITY` (simple `findByIdWithDetails` + map).
  4. `public BillResponse getBillBySessionId(Long sessionId)` — `NOT_PRIORITY` (simple `findByServiceSessionId` + map).
  5. `public Page<BillResponse> getBills(Pageable pageable)` — `NOT_PRIORITY` (delegating overload).
  6. `public Page<BillResponse> getBills(String search, Pageable pageable)` — `NOT_PRIORITY` (delegating overload).
  7. `public Page<BillResponse> getBills(String search, LocalDate fromDate, LocalDate toDate, Pageable pageable)` (`@Transactional(readOnly = true)`)
     - **Purpose:** Searches/lists bills filtered by search text and inclusive date range.
     - **Params & Return:** `(String search, LocalDate fromDate, LocalDate toDate, Pageable pageable)` -> `Page<BillResponse>`
     - **Exceptions:** `ValidationException("INVALID_DATE_RANGE")`
     - **Branching:** `fromDate != null && toDate != null && fromDate.isAfter(toDate)`; `search` blank normalization; `fromDate`/`toDate` null defaults (`1970-01-01` .. `2999-12-31`); `normalizedSearch != null` query branch.
     - **Business Rules:** `toDate` converted to exclusive upper bound `toDate.plusDays(1).atStartOfDay()`.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Date range validation & exclusive end-of-day boundary logic.
     - **Scenarios:** **N1:** Valid `search` + `fromDate` + `toDate` -> calls `findAllFiltered` with `fromDate.atStartOfDay()` and `toDate.plusDays(1).atStartOfDay()`. **N2:** Null `search`/`fromDate`/`toDate` -> calls `findAllWithDateRange` with `1970-01-01T00:00` and `2999-12-31T00:00`. **A1:** `fromDate > toDate` -> `ValidationException(INVALID_DATE_RANGE)`. **B1:** `fromDate.equals(toDate)` -> valid single-day window `[D 00:00, D+1 00:00)`. **E1:** Whitespace-only `search` -> normalized to `null`, routes to `findAllWithDateRange`.
- **Private Helper (1, `NOT_PRIORITY`):** `mapToBillResponse(Bill)` — null-safe DTO mapper.

---

### 2.5 `CatalogAccess` (Helper class, no interface)
- **Dependencies:** `SecurityUtils` (static)
- **Package-Private Method (1):**
  1. `static void requireOwner()`
     - **Purpose:** Enforces `OWNER` role for catalog mutations.
     - **Params & Return:** `()` -> `void`
     - **Exceptions:** `UnauthorizedException`, `ForbiddenException`
     - **Branching:** `orElseThrow`; `role != UserRole.OWNER`.
     - **Business Rules:** Only `OWNER` may mutate categories, menu items, images, or bulk menu Excel.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Central authorization gate used across catalog services.
     - **Scenarios:** **N1:** `OWNER` -> passes. **A1:** Unauthenticated (`Optional.empty()`) -> `UnauthorizedException`. **A2:** Non-owner (`SERVICE_STAFF`, `KITCHEN_STAFF`, `INVENTORY_STAFF`, `TABLE_ACCOUNT`) -> `ForbiddenException`.

---

### 2.6 `CatalogDeletionService` / `CatalogDeletionServiceImpl`
- **Dependencies:** `CategoryRepository`, `MenuItemRepository`, `OrderItemRepository`, `RecipeItemRepository`, `MenuItemImageRepository`, `MenuItemImageService`, `MenuContextInvalidator`
- **Public Methods (2):**
  1. `public void deleteCategory(Long id)` (`@Transactional`)
     - **Purpose:** Soft-deletes an unused category under lock and re-packs `displayOrder` 1..N.
     - **Params & Return:** `(Long id)` -> `void`
     - **Exceptions:** `UnauthorizedException`, `ForbiddenException`, `ValidationException`, `ResourceNotFoundException`, `BusinessRuleException("CATEGORY_IN_USE")`
     - **Branching:** Owner check; `id == null || <= 0`; category found; `existsByCategoryIdAndIsDeletedFalse`; loop re-packing `displayOrder` if changed.
     - **Business Rules:** Locks all active categories in display order; rejects if any non-deleted menu item belongs to it; sets `isDeleted=true, isActive=false`; compacts remaining `displayOrder` sequentially starting at 1; invalidates menu context cache after commit.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Ordering lock, in-use invariant, displayOrder compaction algorithm.
     - **Scenarios:** **N1:** Delete middle category (order 2 of 3) with no menu items -> soft-deleted, order 3 shifted to 2, order 1 untouched, `invalidator.afterCommit()` called. **A1:** Non-owner -> `ForbiddenException`. **A2:** `id` null/0/-1 -> `ValidationException`. **A3:** ID not found -> `ResourceNotFoundException`. **A4:** Category still has non-deleted menu items -> `BusinessRuleException(CATEGORY_IN_USE)`. **B1:** Delete only category (1 of 1) -> saves only soft-deleted category. **E1:** Remaining categories already have gaps in `displayOrder` -> compacted to 1..N.
  2. `public void deleteMenuItem(Long id)` (`@Transactional`)
     - **Purpose:** Deletes a menu item (hard delete if unused, soft delete if referenced by order items) after cleaning up images and recipes.
     - **Params & Return:** `(Long id)` -> `void`
     - **Exceptions:** `UnauthorizedException`, `ForbiddenException`, `ValidationException`, `ResourceNotFoundException`
     - **Branching:** Owner check; `id` check; item lock; image cleanup loop; `orderItems.existsByMenuItemId`; try `menus.delete` + catch `DataIntegrityViolationException` fallback to soft delete.
     - **Business Rules:** Always deletes Cloudinary images and recipe items first; if referenced by `OrderItem` (or DB FK fails on flush), soft-deletes (`isDeleted=true, status=DISCONTINUED`); invalidates cache after commit.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Hard-vs-soft delete decision, FK race fallback, resource cleanup order.
     - **Scenarios:** **N1:** Unused menu item with 2 images -> deletes 2 images, deletes recipes + flushes, hard-deletes menu item, calls `invalidator.afterCommit()`. **N2:** Menu item with `orderItems.existsByMenuItemId == true` -> deletes images & recipes, soft-deletes (`isDeleted=true, DISCONTINUED`), invalidates cache. **A1:** Non-owner / invalid ID / missing ID -> respective exceptions. **E1 (Race condition):** `existsByMenuItemId == false`, but `menus.flush()` throws `DataIntegrityViolationException` -> falls back to soft delete (`isDeleted=true, DISCONTINUED`) and invalidates cache. **E2 (NEED CONFIRMATION):** Note `menuItemInUse()` helper exists in class but is dead/unused because code soft-deletes instead of throwing `MENU_ITEM_IN_USE`; confirm soft-delete is the intended policy (also note images & recipes are permanently deleted even when item is soft-deleted for order history!).
- **Private Helpers (3, `NOT_PRIORITY`):** `requireId`, `categoryInUse`, `menuItemInUse` (unused).

---

### 2.7 `CategoryService` / `CategoryServiceImpl`
- **Dependencies:** `CategoryRepository`, `CategoryMapper`, `MenuContextInvalidator`
- **Public Methods (4):**
  1. `public CategoryResponse createCategory(CategoryWriteRequest request)` (`@Transactional`)
     - **Purpose:** Creates a new category (owner only) and invalidates menu context cache after commit.
     - **Params & Return:** `(CategoryWriteRequest request)` -> `CategoryResponse`
     - **Exceptions:** `UnauthorizedException`, `ForbiddenException`
     - **Branching:** None beyond `CatalogAccess.requireOwner()`.
     - **Business Rules:** Owner-only; invalidates Redis menu context after commit.
     - **Classification:** `NOT_PRIORITY` — Pure delegation after `CatalogAccess.requireOwner()`.
  2. `public CategoryResponse updateCategory(Long id, CategoryWriteRequest request)` (`@Transactional`)
     - **Purpose:** Updates an existing non-deleted category (owner only) and invalidates menu context cache.
     - **Params & Return:** `(Long id, CategoryWriteRequest request)` -> `CategoryResponse`
     - **Exceptions:** `UnauthorizedException`, `ForbiddenException`, `ValidationException`, `ResourceNotFoundException`
     - **Branching:** Owner check; `id == null || id <= 0`; `findByIdAndIsDeletedFalse` empty.
     - **Business Rules:** Owner-only; positive ID required; invalidates cache after commit.
     - **Classification:** `UNIT_TEST_CANDIDATE` — ID validation, not-found handling, cache invalidation.
     - **Scenarios:** **N1:** Owner updates existing category -> mapped, saved, `invalidator.afterCommit()` called. **A1:** Non-owner -> `ForbiddenException`. **A2:** `id` null/0/-5 -> `ValidationException`. **A3:** Not found / soft-deleted -> `ResourceNotFoundException`.
  3. `public PageResponse<CategoryResponse> getCategories(Pageable pageable)`
     - **Purpose:** Lists categories with role-based visibility and validated pagination/sorting.
     - **Params & Return:** `(Pageable pageable)` -> `PageResponse<CategoryResponse>`
     - **Exceptions:** `UnauthorizedException`, `ValidationException`
     - **Branching:** `role == TABLE_ACCOUNT` vs other roles; sort field whitelist; `sort.isUnsorted()`; `sort.getOrderFor("id") == null`; `Math.min(pageSize, 100)`.
     - **Business Rules:** `TABLE_ACCOUNT` sees only `isActive=true`; allowed sort fields `{id, name, description, displayOrder, isActive}`; default sort `displayOrder, id`; page size capped at `100`.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Role-based filtering & pageable normalization/security whitelist.
     - **Scenarios:** **N1:** `OWNER`/`SERVICE_STAFF` with unsorted pageable -> calls `findAllByIsDeletedFalse` sorted by `displayOrder, id`. **N2:** `TABLE_ACCOUNT` -> calls `findByIsActiveTrueAndIsDeletedFalse`. **A1:** Unauthenticated -> `UnauthorizedException`. **A2:** Unsupported sort field (e.g., `"secret"`) -> `ValidationException`. **B1:** `pageSize = 150` -> clamped to `100`; `pageSize = 100` -> `100`. **E1:** Sort by `"name"` without `"id"` -> appends `"id"` tiebreaker; sort already includes `"id"` -> does not duplicate.
  4. `public CategoryResponse getCategory(Long id)`
     - **Purpose:** Fetches single category with role-based active visibility.
     - **Params & Return:** `(Long id)` -> `CategoryResponse`
     - **Exceptions:** `UnauthorizedException`, `ValidationException`, `ResourceNotFoundException`
     - **Branching:** Role check; `id <= 0`; `role != TABLE_ACCOUNT || isActive == true`.
     - **Business Rules:** `TABLE_ACCOUNT` receives 404 for inactive categories; others see inactive non-deleted categories.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Role-based visibility & validation.
     - **Scenarios:** **N1:** `OWNER` views inactive category -> returns response. **N2:** `TABLE_ACCOUNT` views active category -> returns response. **A1:** `TABLE_ACCOUNT` requests inactive category -> `ResourceNotFoundException`. **A2:** `id <= 0` or `null` -> `ValidationException`. **A3:** Deleted/missing ID -> `ResourceNotFoundException`.
- **Private Helpers (2, `NOT_PRIORITY`):** `currentRole`, `normalizePageable`.

---

### 2.8 `DashboardService` / `DashboardServiceImpl`
- **Dependencies:** `OrderItemRepository`, `OrderRepository`, `ExpenseRepository`, `PurchaseRepository`, `ServiceSessionRepository`, `IngredientRepository`
- **Public Methods (4):**
  1. `public DashboardOverviewResponse getOverview(LocalDate startDate, LocalDate endDate)` (`@Transactional(readOnly = true)`)
     - **Purpose:** Aggregates revenue, expenses, purchases, net profit, order counts, active sessions, and low-stock count.
     - **Params & Return:** `(LocalDate startDate, LocalDate endDate)` -> `DashboardOverviewResponse`
     - **Exceptions:** `BusinessRuleException` (`startDate > endDate`)
     - **Branching:** `resolveDateRange` null defaults (`end=now`, `start=end-30d`) & `start > end`; null-coalescing `totalRevenue`/`totalExpenses`/`totalPurchases` to `BigDecimal.ZERO`.
     - **Business Rules:** `netProfit = totalRevenue - totalExpenses - totalPurchases`; `endDateTime = end.atTime(LocalTime.MAX)`.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Date range defaults, null-to-zero aggregation, net profit math.
     - **Scenarios:** **N1:** Explicit range with non-null totals -> exact `netProfit` & counts. **N2:** Null `startDate` & `endDate` -> defaults to `[today - 30 days, today]`. **A1:** `startDate.isAfter(endDate)` -> `BusinessRuleException`. **B1:** `startDate.equals(endDate)` -> single-day `[00:00:00, 23:59:59.999999999]`. **E1:** Repos return `null` sums -> treated as `BigDecimal.ZERO`, `netProfit = 0`.
  2. `public List<BestSellingDishResponse> getBestSellingDishes(LocalDate startDate, LocalDate endDate, int limit)` (`@Transactional(readOnly = true)`)
     - **Purpose:** Returns top-selling dishes within date range.
     - **Params & Return:** `(LocalDate startDate, LocalDate endDate, int limit)` -> `List<BestSellingDishResponse>`
     - **Exceptions:** `BusinessRuleException` (`startDate > endDate`)
     - **Branching:** `resolveDateRange`; `limit <= 0 || limit > 100` -> `5`; loop over `Object[]` handling null/Number/`BigDecimal`/String conversion.
     - **Business Rules:** Limit outside `[1, 100]` silently falls back to `5`.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Limit boundary normalization & heterogeneous `Object[]` row mapping.
     - **Scenarios:** **N1:** `limit=10`, valid rows -> returns mapped list with `PageRequest.of(0, 10)`. **A1:** `startDate > endDate` -> `BusinessRuleException`. **B1:** `limit=0` or `101` -> defaults to `5`; `limit=1` and `limit=100` -> kept as `1` / `100`. **E1:** `row[2]` null, `row[3]` is `Double`/`String`/`null` -> safely converted or defaulted to `0L` / `BigDecimal.ZERO`. **E2 (NEED CONFIRMATION):** Confirm whether `limit <= 0 || > 100` should silently default to `5` vs throw validation error.
  3. `public List<DailyRevenueExpenseResponse> getDailyTrends(LocalDate startDate, LocalDate endDate)` (`@Transactional(readOnly = true)`)
     - **Purpose:** Produces continuous day-by-day revenue, expenses, purchases, and net profit series.
     - **Params & Return:** `(LocalDate startDate, LocalDate endDate)` -> `List<DailyRevenueExpenseResponse>`
     - **Exceptions:** `BusinessRuleException`
     - **Branching:** `resolveDateRange`; `toDateMap` (`LocalDate` / `java.sql.Date` / `String` parsing); `while (!current.isAfter(range.endDate()))`.
     - **Business Rules:** Gaps with no DB rows are gap-filled with `BigDecimal.ZERO`; `netProfit = rev - exp - pur` per day.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Time-series gap-filling, multi-type SQL date parsing, daily profit calculation.
     - **Scenarios:** **N1:** 3-day range where day 2 has no transactions -> returns 3 entries with day 2 all zeros. **A1:** `startDate > endDate` -> `BusinessRuleException`. **B1:** `startDate.equals(endDate)` -> returns 1 entry. **E1:** `row[0]` as `java.sql.Date`, `LocalDate`, or ISO `String`, and `row[1]` as `Double` vs `BigDecimal` -> all mapped properly. **E2:** Rows with null `row[0]` or `row[1]` -> skipped safely.
  4. `public byte[] exportDailyReportExcel(LocalDate startDate, LocalDate endDate)` — `NOT_PRIORITY` (2-line delegation to `getDailyTrends` + static `FinancialReportExcelUtil`).
- **Private Helpers (2, `NOT_PRIORITY`):** `toDateMap`, `resolveDateRange` (covered via public methods).

---

### 2.9 `EmailService` / `EmailServiceImpl`
- **Dependencies:** `@Autowired(required = false) JavaMailSender mailSender`, `@Value("${spring.mail.username:}") String fromEmail`
- **Public Method (1):**
  1. `public void sendOtpEmail(String toEmail, String otp)`
     - **Purpose:** Sends password reset OTP email via SMTP when configured, or logs to console as safe fallback.
     - **Params & Return:** `(String toEmail, String otp)` -> `void`
     - **Exceptions:** Catches all `Exception` from `mailSender.send` and logs without rethrowing.
     - **Branching:** `mailSender != null && StringUtils.hasText(fromEmail)`; try/catch `mailSender.send`.
     - **Business Rules:** Non-blocking/non-crashing in dev/test when SMTP is unconfigured or fails.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Optional dependency fallback & exception-swallowing contract.
     - **Scenarios:** **N1:** Non-null `mailSender` & non-blank `fromEmail` -> sends `SimpleMailMessage` with `toEmail` and OTP in body. **A1:** `mailSender.send` throws `MailSendException` -> caught, logged, does not propagate. **E1:** `mailSender == null` -> logs only, no NPE. **E2:** `fromEmail` is `""` or `"   "` -> skips `mailSender.send`.

---

### 2.10 `ExpenseService` / `ExpenseServiceImpl`
- **Dependencies:** `ExpenseRepository`, `UserRepository`, `ExpenseMapper`
- **Public Methods (5):**
  1. `public ExpenseResponse createExpense(CreateExpenseRequest request)` — `NOT_PRIORITY` (standard auth user lookup + mapper + save).
  2. `public ExpenseResponse updateExpense(Long id, UpdateExpenseRequest request)` (`@Transactional`)
     - **Purpose:** Updates an active (non-cancelled) expense.
     - **Params & Return:** `(Long id, UpdateExpenseRequest request)` -> `ExpenseResponse`
     - **Exceptions:** `ResourceNotFoundException`, `BusinessRuleException`
     - **Branching:** `findById` empty; `expense.getCancelledAt() != null`.
     - **Business Rules:** Cancelled expenses are immutable.
     - **Classification:** `UNIT_TEST_CANDIDATE` — State guard against modifying cancelled expenses.
     - **Scenarios:** **N1:** Active expense (`cancelledAt == null`) -> updated and saved. **A1:** Not found -> `ResourceNotFoundException`. **A2:** Already cancelled (`cancelledAt != null`) -> `BusinessRuleException`.
  3. `public ExpenseResponse cancelExpense(Long id, CancelExpenseRequest request)` (`@Transactional`)
     - **Purpose:** Soft-cancels an active expense recording timestamp, actor, and reason.
     - **Params & Return:** `(Long id, CancelExpenseRequest request)` -> `ExpenseResponse`
     - **Exceptions:** `ResourceNotFoundException`, `BusinessRuleException`, `ForbiddenException`
     - **Branching:** `findById` empty; `cancelledAt != null`; `SecurityUtils.getCurrentUserId()` empty; user not found.
     - **Business Rules:** Cannot cancel twice; records `cancelledAt`, `cancelledBy`, `cancelReason`.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Idempotency/state guard + actor audit stamping.
     - **Scenarios:** **N1:** Active expense + authenticated user -> sets `cancelledAt`, `cancelledBy`, `cancelReason`, saves. **A1:** Not found -> `ResourceNotFoundException`. **A2:** Already cancelled -> `BusinessRuleException`. **A3:** Missing auth user ID -> `ForbiddenException`; missing user in DB -> `ResourceNotFoundException`.
  4. `public ExpenseResponse getExpenseById(Long id)` — `NOT_PRIORITY` (simple `findById` + map).
  5. `public PageResponse<ExpenseResponse> getExpenses(LocalDate startDate, LocalDate endDate, String status, Pageable pageable)` (`@Transactional(readOnly = true)`)
     - **Purpose:** Queries paginated expenses filtered by date range and status.
     - **Params & Return:** `(LocalDate startDate, LocalDate endDate, String status, Pageable pageable)` -> `PageResponse<ExpenseResponse>`
     - **Exceptions:** `BusinessRuleException`
     - **Branching:** `startDate != null && endDate != null && startDate.isAfter(endDate)`; `status` non-blank -> normalize uppercase -> validate in `{ALL, ACTIVE, CANCELLED}`.
     - **Business Rules:** `status` is case-insensitive & trimmed; only `ALL`, `ACTIVE`, `CANCELLED` (or null/blank) allowed.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Date validation + status enum-string normalization/validation.
     - **Scenarios:** **N1:** Valid dates + `" active "` -> passes `"ACTIVE"` to `findFiltered`. **N2:** Null/blank status + null dates -> passes `null`. **A1:** `startDate > endDate` -> `BusinessRuleException`. **A2:** Invalid status `"DELETED"` -> `BusinessRuleException`. **B1:** `startDate.equals(endDate)` -> valid.


---

# ROMS Service Layer Audit Report (A–M) — Part 2 of 2

## 3. Detailed Breakdown: Classes I through M

### 3.1 `IngredientExcelService` / `IngredientExcelServiceImpl`
- **Dependencies:** `IngredientRepository`
- **Public Methods (3):**
  1. `public byte[] generateTemplate()` — `NOT_PRIORITY` (static Apache POI `.xlsx` template with 2 hardcoded example rows).
  2. `public byte[] exportIngredients()` (`@Transactional(readOnly = true)`)
     - **Purpose:** Exports all ingredients and stock levels to `.xlsx`.
     - **Params & Return:** `()` -> `byte[]`
     - **Exceptions:** `BusinessRuleException("EXCEL_EXPORT_ERROR")`
     - **Branching:** `for (Ingredient ing : ingredients)`; null checks on `currentStock` & `minimumStock` (`-> 0.0`).
     - **Business Rules:** Exports all ingredients (including inactive); defaults null stocks to `0.0`.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Null-safe numeric export and workbook verification.
     - **Scenarios:** **N1:** 2 ingredients with stocks -> parseable `.xlsx` with header + 2 rows. **B1:** Empty ingredient table -> `.xlsx` with header row only. **E1:** Null `currentStock` or `minimumStock` -> exports `0.0` without NPE.
  3. `public ExcelImportResultResponse importIngredients(MultipartFile file)` (`@Transactional`)
     - **Purpose:** Parses `.xlsx`/`.xls` and upserts ingredients by case-insensitive name, accumulating per-row errors.
     - **Params & Return:** `(MultipartFile file)` -> `ExcelImportResultResponse`
     - **Exceptions:** `BusinessRuleException("INVALID_FILE" | "INVALID_FILE_FORMAT" | "EMPTY_SHEET" | "EXCEL_PARSE_ERROR")`
     - **Branching:** `file == null || isEmpty()`; extension check `.xlsx`/`.xls`; `sheet == null`; loop rows `1..lastRowNum`; `isRowEmpty`; blank name/unit; `currentStock == null` (`-> 0`) vs `< 0`; `minimumStock == null` (`-> 0`) vs `< 0`; `findByNameIgnoreCase` present (update & reactivate) vs absent (insert); per-row `try/catch`; outer `try/catch`.
     - **Business Rules:** Option A upsert: matching name (case-insensitive) updates unit, currentStock, minimumStock, and sets `isActive=true`; invalid rows are recorded in `errors` while valid rows in the same file still persist; negative stock rejected per row; empty stock defaults to `0`.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Complex Excel parsing, partial-row error tolerance, upsert semantics.
     - **Scenarios:**
       - **N1:** Valid `.xlsx` with 1 new ingredient + 1 existing ingredient (different case) -> `insertedCount=1`, `updatedCount=1`, `errorCount=0`, existing reactivated (`isActive=true`).
       - **A1:** Null/empty file -> `INVALID_FILE`; `.csv`/`.txt` filename -> `INVALID_FILE_FORMAT`; corrupt/non-Excel bytes -> `EXCEL_PARSE_ERROR`.
       - **A2:** Row with blank name or blank unit or negative stock/minStock -> row skipped, message added to `errors`, valid rows still saved.
       - **B1:** Stock = `0` (valid) vs `-0.001` (rejected); blank stock cell -> defaults to `0`.
       - **E1:** Trailing blank rows in sheet -> skipped without incrementing `totalRows`.
       - **E2:** Numeric/string/formula cells for stock and string-formatted numeric unit -> parsed cleanly; non-numeric string in stock cell -> treated as `null` -> defaults to `0` (**NEED CONFIRMATION:** silently defaults malformed stock string like `"abc"` to `0` instead of reporting row error!).
       - **E3 (NEED CONFIRMATION):** Duplicate ingredient name appearing *twice inside the same Excel file* -> first inserts (if not flushed/queried in DB yet, second `findByNameIgnoreCase` may not see uncommitted entity if JPA flush mode isn't triggered, risking duplicate insert or constraint violation).
- **Private Helpers (5, `NOT_PRIORITY`):** `autoFitColumns`, `createHeaderStyle`, `isRowEmpty`, `getCellStringValue`, `getCellBigDecimalValue`.

---

### 3.2 `IngredientService` / `IngredientServiceImpl`
- **Dependencies:** `IngredientRepository`, `RecipeItemRepository`, `IngredientMapper`
- **Public Methods (7):**
  1. `public Page<IngredientResponse> getIngredients(Boolean isActive, Pageable pageable)` — `NOT_PRIORITY` (simple conditional query + mapper).
  2. `public IngredientResponse getIngredientById(Long id)` — `NOT_PRIORITY` (simple `findById` + mapper).
  3. `public IngredientResponse createIngredient(CreateIngredientRequest request)` (`@Transactional`)
     - **Purpose:** Creates an ingredient after verifying case-insensitive name uniqueness.
     - **Params & Return:** `(CreateIngredientRequest request)` -> `IngredientResponse`
     - **Exceptions:** `BusinessRuleException("DUPLICATE_INGREDIENT_NAME")`
     - **Branching:** `existsByNameIgnoreCase(trimmedName)`.
     - **Business Rules:** Case-insensitive name uniqueness; checks trimmed name.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Duplicate check (also check mapper trimming behavior).
     - **Scenarios:** **N1:** Unique name -> saved & mapped. **A1:** Existing name (different case/whitespace) -> `DUPLICATE_INGREDIENT_NAME`.
  4. `public List<IngredientResponse> importIngredients(List<CreateIngredientRequest> requests)` (`@Transactional`)
     - **Purpose:** Batch-imports ingredients after validating no in-batch duplicates, valid `minimumStock` precision/range, and no DB collisions (including inactive).
     - **Params & Return:** `(List<CreateIngredientRequest> requests)` -> `List<IngredientResponse>`
     - **Exceptions:** `BusinessRuleException("DUPLICATE_INGREDIENT_NAME" | "INVALID_MINIMUM_STOCK")`
     - **Branching:** Loop requests -> in-batch `Set` duplicate check -> `minimumStock != null` range `[0, 999999999.999]` & `scale <= 3` -> `findExistingNamesIgnoreCase` non-empty check.
     - **Business Rules:** Atomic batch rejection (any duplicate or invalid stock fails entire import); scale > 3 (after `stripTrailingZeros`) rejected.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Batch duplicate detection, BigDecimal scale/range validation, DB collision check.
     - **Scenarios:**
       - **N1:** 2 distinct valid ingredients -> `saveAllAndFlush` called, returns 2 responses.
       - **A1:** Two items in `requests` share same name (different case/spaces) -> `DUPLICATE_INGREDIENT_NAME` before DB call.
       - **A2:** `minimumStock` negative (`-0.001`), `> 999999999.999`, or 4 decimal places (`1.2345`) -> `INVALID_MINIMUM_STOCK`.
       - **A3:** Name already exists in DB (even inactive) -> `DUPLICATE_INGREDIENT_NAME`.
       - **B1:** `minimumStock = 0`, `999999999.999`, `1.2300` (trailing zeros -> `stripTrailingZeros().scale() == 2 <= 3` -> valid), `null` (valid).
       - **E1 (NEED CONFIRMATION):** Empty `requests` list -> `findExistingNamesIgnoreCase(emptySet)` may throw SQL syntax error depending on JPA/DB `IN ()` handling!
  5. `public IngredientResponse updateIngredient(Long id, UpdateIngredientRequest request)` (`@Transactional`)
     - **Purpose:** Updates ingredient name, unit, and minimumStock.
     - **Params & Return:** `(Long id, UpdateIngredientRequest request)` -> `IngredientResponse`
     - **Exceptions:** `ResourceNotFoundException`, `BusinessRuleException("DUPLICATE_INGREDIENT_NAME")`
     - **Branching:** `findById` empty; `existsByNameIgnoreCaseAndIdNot`.
     - **Business Rules:** Trims name and unit; allows keeping own name; rejects colliding with another ID.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Uniqueness excluding self + trimming.
     - **Scenarios:** **N1:** Valid update (same name or new unique name) -> trims name & unit, saves. **A1:** Missing ID -> `ResourceNotFoundException`. **A2:** Collides with another ingredient -> `DUPLICATE_INGREDIENT_NAME`.
  6. `public IngredientResponse deactivateIngredient(Long id)` (`@Transactional`)
     - **Purpose:** Deactivates ingredient if not used in recipes of active/paused menu items.
     - **Params & Return:** `(Long id)` -> `IngredientResponse`
     - **Exceptions:** `ResourceNotFoundException`, `BusinessRuleException("INGREDIENT_IN_USE")`
     - **Branching:** `findById` empty; `!Boolean.TRUE.equals(isActive)` (idempotent); `existsByIngredientIdAndMenuItemStatusNot(id, DISCONTINUED)`.
     - **Business Rules:** Idempotent if already inactive; blocked if referenced by any non-`DISCONTINUED` menu item recipe (`AVAILABLE` or `TEMPORARILY_UNAVAILABLE`).
     - **Classification:** `UNIT_TEST_CANDIDATE` — Idempotency & recipe dependency rule.
     - **Scenarios:** **N1:** Active ingredient unused or only in `DISCONTINUED` menu items -> `isActive=false`, saved. **N2:** Already inactive (`false` or `null`) -> returns immediately without recipe check or save. **A1:** Missing ID -> `ResourceNotFoundException`. **A2:** Used in `AVAILABLE` or `TEMPORARILY_UNAVAILABLE` menu item -> `INGREDIENT_IN_USE`.
  7. `public IngredientResponse activateIngredient(Long id)` (`@Transactional`)
     - **Purpose:** Activates an inactive ingredient idempotently.
     - **Params & Return:** `(Long id)` -> `IngredientResponse`
     - **Exceptions:** `ResourceNotFoundException`
     - **Branching:** `findById` empty; `Boolean.TRUE.equals(isActive)`.
     - **Business Rules:** Idempotent if already active.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Idempotent state transition.
     - **Scenarios:** **N1:** Inactive (`false`/`null`) -> sets `true`, saves. **N2:** Already active -> returns without saving. **A1:** Missing ID -> `ResourceNotFoundException`.

---

### 3.3 `InventoryCheckService` / `InventoryCheckServiceImpl`
- **Dependencies:** `InventoryCheckRepository`, `InventoryCheckItemRepository`, `IngredientRepository`, `UserRepository`, `StockMovementService`, `InventoryCheckMapper`, `MenuAvailabilityService`
- **Public Methods (3):**
  1. `public Page<InventoryCheckResponse> getInventoryChecks(Pageable pageable)` — `NOT_PRIORITY` (simple paginated lookup + item fetch).
  2. `public InventoryCheckResponse getInventoryCheckById(Long id)` — `NOT_PRIORITY` (simple `findById` + item fetch).
  3. `public InventoryCheckResponse createInventoryCheck(CreateInventoryCheckRequest request, Long userId)` (`@Transactional`)
     - **Purpose:** Records physical stock audit, adjusts mismatched ingredient stocks under deadlock-safe locking, logs stock movements, and auto-pauses menu items when stock decreased.
     - **Params & Return:** `(CreateInventoryCheckRequest request, Long userId)` -> `InventoryCheckResponse`
     - **Exceptions:** `ResourceNotFoundException` (user or ingredient not found)
     - **Branching:** `userId != null`; `request.getCheckedAt() != null`; `request.getItems() != null`; loop items -> `currentStock != null` -> `difference != 0` -> `difference < 0` -> `reason` non-blank -> `!reducedIngredientIds.isEmpty()`.
     - **Business Rules:** Sorts items by `ingredientId` ASC before pessimistic locking to avoid deadlocks; `difference = actualQuantity - systemQuantity`; only records adjustment & movement when `difference != 0`; triggers `autoPauseMenuItemsWithInsufficientStock` only for ingredients with `difference < 0`; supports `userId == null` ("Hệ thống").
     - **Classification:** `UNIT_TEST_CANDIDATE` — Deadlock-safe lock ordering, discrepancy math, conditional stock adjustment, auto-pause trigger.
     - **Scenarios:**
       - **N1:** 2 items (1 shortage `difference < 0`, 1 surplus `difference > 0`) with `userId` -> sorted by `ingredientId` ASC, locks acquired in order, both updated + movements recorded, `autoPauseMenuItemsWithInsufficientStock` called ONLY with shortage ingredient ID.
       - **N2:** Item with `actualQuantity == systemQuantity` (`difference == 0`) -> check item saved, `ingredientRepository.save` & `recordInventoryAdjustment` & `autoPause` NOT called.
       - **A1:** Invalid `userId` -> `ResourceNotFoundException`.
       - **A2:** Missing `ingredientId` -> `ResourceNotFoundException` (rolls back transaction).
       - **B1:** `actualQuantity == 0` when `systemQuantity > 0` -> `difference = -systemQuantity`, triggers auto-pause.
       - **E1:** `userId == null`, `checkedAt == null`, `ingredient.currentStock == null` (defaults to `ZERO`), `reason == "  "` -> defaults to `"Hệ thống"` note & `LocalDateTime.now()`.
       - **E2:** `request.getItems()` is `null` or empty -> creates check header with 0 items, no auto-pause call.
       - **E3 (NEED CONFIRMATION):** Duplicate `ingredientId` in `request.getItems()` -> not rejected; second iteration reads same entity in persistence context.

---

### 3.4 `KitchenService` / `KitchenServiceImpl`
- **Dependencies:** `OrderRepository`, `OrderItemRepository`, `OrderEventPublisher`, `PrinterService` *(unused)*, `EntityManager`
- **Public Methods (6):**
  1. `public List<KitchenOrderResponse> getKitchenOrders(OrderStatus status)` (`@Transactional(readOnly = true)`)
     - **Purpose:** Lists kitchen orders in FIFO order excluding `CANCELLED` items.
     - **Params & Return:** `(OrderStatus status)` -> `List<KitchenOrderResponse>`
     - **Exceptions:** `ForbiddenException`
     - **Branching:** Auth check; role check (`KITCHEN_STAFF`, `OWNER`, `SERVICE_STAFF`); filters out `CANCELLED` items in mapping.
     - **Business Rules:** Only `KITCHEN_STAFF`, `OWNER`, `SERVICE_STAFF` can view; `CANCELLED` order items are omitted from response.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Role guard & `CANCELLED` item filtering.
     - **Scenarios:** **N1:** `KITCHEN_STAFF` / `OWNER` / `SERVICE_STAFF` -> returns FIFO list with `CANCELLED` items stripped. **A1:** Unauthenticated or `TABLE_ACCOUNT`/`INVENTORY_STAFF` -> `ForbiddenException`. **E1:** `status == null` -> passes null to `findKitchenOrdersFifo`; `serviceSession`/`table` null in order -> null-safe `sessionId`/`tableId`/`tableCode`.
  2. `public KitchenOrderResponse getKitchenOrderById(Long id)` — `NOT_PRIORITY` (simple `findById` + `mapToKitchenOrderResponse`).
  3. `public KitchenOrderResponse acceptOrder(Long id)` (`@Transactional`)
     - **Purpose:** Transitions a `PENDING` order to `COOKING` under lock and publishes STOMP event.
     - **Params & Return:** `(Long id)` -> `KitchenOrderResponse`
     - **Exceptions:** `ForbiddenException`, `ResourceNotFoundException`, `BusinessRuleException("INVALID_ORDER_STATUS")`
     - **Branching:** Auth check; role check (`KITCHEN_STAFF`, `OWNER`); order not found; `status != PENDING`.
     - **Business Rules:** Only `KITCHEN_STAFF` or `OWNER`; only `PENDING` orders can be accepted; does NOT deduct stock.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Role guard, pessimistic lock, state machine transition.
     - **Scenarios:** **N1:** `KITCHEN_STAFF` accepts `PENDING` order -> status `COOKING`, publishes `OrderStatusChanged(PENDING -> COOKING)`. **A1:** `SERVICE_STAFF` or unauth -> `ForbiddenException`. **A2:** Not found -> `ResourceNotFoundException`. **A3:** Order already `COOKING`/`COMPLETED`/`CANCELLED` -> `INVALID_ORDER_STATUS`.
  4. `public KitchenOrderResponse cookAll(Long id)` (`@Transactional`)
     - **Purpose:** Batch transitions `PENDING` order & all `PENDING` items to `COOKING`.
     - **Params & Return:** `(Long id)` -> `KitchenOrderResponse`
     - **Exceptions:** `ForbiddenException`, `ResourceNotFoundException`
     - **Branching:** Auth & role check; order lock; `order.status == PENDING`; loop items `item.status == PENDING`; `if (orderStatusChanged)`.
     - **Business Rules:** Advances parent order from `PENDING` -> `COOKING` if needed; advances every `PENDING` item -> `COOKING` and emits per-item + order STOMP events.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Batch state transition + selective event emission.
     - **Scenarios:** **N1:** `PENDING` order with 2 `PENDING` + 1 `COOKING` items -> order & 2 items become `COOKING`, emits 2 item events + 1 order event. **N2:** Order already `COOKING` with 1 `PENDING` item -> transitions item only, does NOT re-emit order status event. **A1:** Unauthorized role -> `ForbiddenException`; missing order -> `ResourceNotFoundException`. **E1 (NEED CONFIRMATION):** Order in `CANCELLED` or `COMPLETED` state with no `PENDING` items -> completes silently instead of throwing `INVALID_ORDER_STATUS`.
  5. `public KitchenOrderResponse readyAll(Long id)` (`@Transactional`)
     - **Purpose:** Batch transitions all `COOKING` items of an order to `READY` and notifies waitstaff.
     - **Params & Return:** `(Long id)` -> `KitchenOrderResponse`
     - **Exceptions:** `ForbiddenException`, `ResourceNotFoundException`
     - **Branching:** Auth & role check; order lock; loop items `item.status == COOKING`.
     - **Business Rules:** Only `COOKING` items move to `READY`; emits both `publishOrderItemStatusChanged` and `publishDishReady` per item.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Batch transition & dual STOMP notification.
     - **Scenarios:** **N1:** Order with 2 `COOKING`, 1 `PENDING`, 1 `READY` items -> only the 2 `COOKING` items become `READY` with both events fired. **A1:** Non-kitchen/non-owner role -> `ForbiddenException`; missing order -> `ResourceNotFoundException`. **E1:** No `COOKING` items -> no saves/events, returns mapped order.
  6. `public OrderItemResponse updateOrderItemStatus(Long orderId, Long itemId, UpdateOrderItemStatusRequest request)` (`@Transactional`)
     - **Purpose:** Advances a single order item through `PENDING -> COOKING -> READY -> COMPLETED`, cascades parent order `COOKING` / `COMPLETED`, and emits STOMP alerts.
     - **Params & Return:** `(Long orderId, Long itemId, UpdateOrderItemStatusRequest request)` -> `OrderItemResponse`
     - **Exceptions:** `ForbiddenException`, `ResourceNotFoundException`, `BusinessRuleException("INVALID_ORDER_ITEM_TRANSITION")`
     - **Branching:** Auth & role check; lock order -> lock item; `!item.getOrder().getId().equals(orderId)`; `validateItemTransition` (`PENDING->COOKING`, `COOKING->READY`, `READY->COMPLETED` + role permissions); `targetStatus == READY`; `targetStatus == COOKING && parent == PENDING`; non-cancelled items all `COMPLETED` & `parent != COMPLETED`.
     - **Business Rules:** Deadlock-safe locking (Order then Item); `PENDING->COOKING` & `COOKING->READY` require `KITCHEN_STAFF`/`OWNER`; `READY->COMPLETED` requires `SERVICE_STAFF`/`OWNER`; parent order becomes `COOKING` on first `COOKING` item and `COMPLETED` when all non-cancelled items are `COMPLETED` (non-empty).
     - **Classification:** `UNIT_TEST_CANDIDATE` — Complex state machine, RBAC per transition, parent cascade logic.
     - **Scenarios:**
       - **N1:** `KITCHEN_STAFF`: `PENDING -> COOKING` on `PENDING` order -> item `COOKING`, parent `COOKING`, emits item + order events.
       - **N2:** `KITCHEN_STAFF`: `COOKING -> READY` -> emits item event + `publishDishReady`.
       - **N3:** `SERVICE_STAFF`: `READY -> COMPLETED` when sibling item is `CANCELLED` (all non-cancelled now `COMPLETED`) -> parent becomes `COMPLETED`.
       - **A1:** `SERVICE_STAFF` attempts `PENDING -> COOKING` or `KITCHEN_STAFF` attempts `READY -> COMPLETED` -> `ForbiddenException`.
       - **A2:** Skipping step (`PENDING -> READY`), backward transition, or modifying `CANCELLED`/`COMPLETED` item -> `INVALID_ORDER_ITEM_TRANSITION`.
       - **A3:** `itemId` belongs to a different `orderId` -> `ResourceNotFoundException`.
       - **E1:** Other non-cancelled item still `READY` when one becomes `COMPLETED` -> parent stays `COOKING`.
       - **E2:** Parent already `COMPLETED` -> does not re-save or re-publish `COMPLETED`.
- **Private Helpers (4, `NOT_PRIORITY`):** `refreshEntity`, `validateItemTransition`, `mapToKitchenOrderResponse`, `mapToOrderItemResponse`.

---

### 3.5 `MenuAvailabilityService` / `MenuAvailabilityServiceImpl`
- **Dependencies:** `MenuItemRepository`, `RecipeItemRepository`, `MenuContextCacheService`, `StompEventPublisher`
- **Public Methods (3):**
  1. `public MenuItemStatusResponse updateMenuStatus(Long id, UpdateMenuStatusRequest request)` (`@Transactional`)
     - **Purpose:** Updates menu item availability status with role rules, BOM/stock validation on `AVAILABLE`, cache invalidation, and STOMP broadcast.
     - **Params & Return:** `(Long id, UpdateMenuStatusRequest request)` -> `MenuItemStatusResponse`
     - **Exceptions:** `ForbiddenException`, `ResourceNotFoundException`, `BusinessRuleException("NO_RECIPE" | "INSUFFICIENT_STOCK")`
     - **Branching:** Role present & in `{OWNER, KITCHEN_STAFF}`; `DISCONTINUED && !OWNER`; item lock; `KITCHEN_STAFF && current == DISCONTINUED`; `target == AVAILABLE` -> `recipes.isEmpty()` -> loop checking active ingredient & `stock >= quantityRequired`; `TransactionSynchronizationManager.isSynchronizationActive()`.
     - **Business Rules:** `KITCHEN_STAFF` cannot set `DISCONTINUED` or re-enable a `DISCONTINUED` item; setting `AVAILABLE` requires non-empty BOM and sufficient active stock for >= 1 serving; invalidates Redis cache after commit (or immediately if no TX sync) and publishes `MENU_STATUS_CHANGED` after commit.
     - **Classification:** `UNIT_TEST_CANDIDATE` — RBAC + BOM/stock gate + TX synchronization cache invalidation.
     - **Scenarios:**
       - **N1:** `OWNER` sets `AVAILABLE` with valid BOM & sufficient stock -> saved, cache invalidated, STOMP emitted.
       - **N2:** `KITCHEN_STAFF` toggles `AVAILABLE <-> TEMPORARILY_UNAVAILABLE` -> succeeds.
       - **A1:** Unauth / `SERVICE_STAFF` -> `ForbiddenException`.
       - **A2:** `KITCHEN_STAFF` sets `DISCONTINUED` or modifies an already `DISCONTINUED` item -> `ForbiddenException`.
       - **A3:** Missing menu item -> `ResourceNotFoundException`.
       - **A4:** Setting `AVAILABLE` with empty BOM -> `NO_RECIPE`; inactive ingredient or `stock < quantityRequired` -> `INSUFFICIENT_STOCK`.
       - **B1:** `stock == quantityRequired` (succeeds) vs `stock == quantityRequired - 0.001` (`INSUFFICIENT_STOCK`).
       - **E1:** `ingredient == null` or `ingredient.currentStock == null` -> `INSUFFICIENT_STOCK` (`stock = ZERO`).
       - **E2:** `TransactionSynchronizationManager.isSynchronizationActive()` false (unit test without Spring TX) -> calls `invalidateMenuContext()` directly.
  2. `public MenuItemSellabilityResponse checkSellability(Long id, Integer quantity)` (`@Transactional(readOnly = true)`)
     - **Purpose:** Evaluates live sellability and max producible portions for a requested quantity against PostgreSQL stock.
     - **Params & Return:** `(Long id, Integer quantity)` -> `MenuItemSellabilityResponse`
     - **Exceptions:** `ResourceNotFoundException`
     - **Branching:** `quantity == null || < 1` -> `1`; item lookup; `recipes.isEmpty()`; loop recipes checking active & `stock < totalRequired` & `qtyRequired > 0`; `minMaxPossible == MAX_VALUE`; `status != AVAILABLE`; `insufficientList.isEmpty()`.
     - **Business Rules:** Always normalizes `quantity < 1` to `1`; empty BOM is NOT sellable (`maxPossibleQuantity=0`); `maxPossibleQuantity = min(floor(stock / qtyRequired))` (0 if any ingredient inactive); non-`AVAILABLE` status forces `sellable=false` while still reporting computed `maxPossibleQuantity` & `insufficientIngredients`.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Live BOM/stock calculation & integer floor division logic.
     - **Scenarios:**
       - **N1:** `AVAILABLE` item with 2 active stocked ingredients (`10/2=5`, `9/3=3`) for `quantity=2` -> `sellable=true`, `maxPossibleQuantity=3`, `insufficientIngredients=[]`.
       - **N2:** `AVAILABLE` item sufficient for 1 (`maxPossibleQuantity=1`) but `quantity=3` -> `sellable=false`, `insufficientIngredients` lists shortage, `maxPossibleQuantity=1`.
       - **N3:** `TEMPORARILY_UNAVAILABLE` item with sufficient stock -> `sellable=false`, `reason="Menu item is currently TEMPORARILY_UNAVAILABLE"`, `maxPossibleQuantity=3`.
       - **A1:** Missing item -> `ResourceNotFoundException`.
       - **B1:** `quantity=null` or `0` or `-5` -> normalized to `requestedQuantity=1`.
       - **B2:** Exact stock (`stock == totalRequired`) vs 1 unit short.
       - **E1:** No BOM (`recipes.isEmpty()`) -> `sellable=false, maxPossibleQuantity=0`.
       - **E2:** Inactive ingredient (`isActive=false`) even with high stock -> `sellable=false, maxPossibleQuantity=0`, added to `insufficientIngredients`.
       - **E3:** `ingredient.currentStock == null` or negative stock -> clamped to `0` (`possibleForThis < 0 -> 0`).
       - **E4 (NEED CONFIRMATION):** Recipe has `quantityRequired <= 0` -> skipped in `minMaxPossible` -> if only recipe has `qtyRequired=0`, `maxPossibleQuantity` becomes `0` even if `sellable=true`!
  3. `public void autoPauseMenuItemsWithInsufficientStock(Collection<Long> ingredientIds)` (`@Transactional`)
     - **Purpose:** Automatically pauses `AVAILABLE` menu items to `TEMPORARILY_UNAVAILABLE` when affected ingredients fall below 1-serving stock.
     - **Params & Return:** `(Collection<Long> ingredientIds)` -> `void`
     - **Exceptions:** None explicitly thrown.
     - **Branching:** `ingredientIds == null || isEmpty()`; `affectedMenuIds.isEmpty()`; loop checking `!sellable || maxPossible <= 0`; `item != null && AVAILABLE`; `if (anyUpdated)` cache invalidation & STOMP `MENU_AUTO_PAUSED`.
     - **Business Rules:** Only touches `AVAILABLE` items; invalidates cache & emits STOMP only if >= 1 item actually changed.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Cascading stock-out state transition & event gating.
     - **Scenarios:** **N1:** 2 `AVAILABLE` menu items affected; 1 insufficient, 1 still sufficient -> only insufficient item set to `TEMPORARILY_UNAVAILABLE`, cache invalidated, STOMP published. **N2:** All affected items still have sufficient stock -> `anyUpdated=false`, no cache invalidation or STOMP. **E1:** `ingredientIds` null or empty -> immediate return. **E2:** `affectedMenuIds` empty -> immediate return.

---

### 3.6 `MenuContextCacheService` / `MenuContextCacheServiceImpl`
- **Dependencies:** `StringRedisTemplate`, `cacheKey`, `defaultTtlSeconds`
- **Public Methods (6):**
  1. `public void saveMenuContext(String menuContextJson)` — `NOT_PRIORITY` (1-line delegation to 2-arg overload).
  2. `public void saveMenuContext(String menuContextJson, Duration ttl)` — `UNIT_TEST_CANDIDATE`
     - **Purpose:** Writes JSON to Redis with TTL, tolerating null input and Redis outages.
     - **Branching:** `menuContextJson == null`; `try/catch` around `opsForValue().set`.
     - **Scenarios:** **N1:** Valid JSON + TTL -> writes key. **A1:** Redis throws `RedisConnectionFailureException` -> logs warning, does not throw. **E1:** `menuContextJson == null` -> skips Redis write.
  3. `public Optional<String> getMenuContext()` — `UNIT_TEST_CANDIDATE`
     - **Purpose:** Reads cached JSON; returns `Optional.empty()` on miss or Redis outage.
     - **Branching:** `cached != null`; `try/catch` around `opsForValue().get`.
     - **Scenarios:** **N1:** Cache hit -> `Optional.of(json)`. **N2:** Cache miss (`null`) -> `Optional.empty()`. **A1:** Redis throws exception -> `Optional.empty()` (graceful DB fallback).
  4. `public void invalidateMenuContext()` — `UNIT_TEST_CANDIDATE`
     - **Purpose:** Deletes Redis key, swallowing Redis exceptions.
     - **Scenarios:** **N1:** Deletes key. **A1:** Redis throws exception -> logs warning, does not fail caller.
  5. `public boolean hasMenuContext()` — `UNIT_TEST_CANDIDATE`
     - **Purpose:** Checks key existence, returning `false` on Redis `null`/exception.
     - **Scenarios:** **N1:** `hasKey` true -> `true`; false/`null` -> `false`. **A1:** Redis throws -> `false`.
  6. `public long getDefaultTtlSeconds()` — `NOT_PRIORITY` (simple getter).

---

### 3.7 `MenuContextInvalidator` (`@Component`, no interface)
- **Dependencies:** `MenuContextCacheService`
- **Public Method (1):**
  1. `public void afterCommit()`
     - **Purpose:** Registers an `afterCommit` TX synchronization to asynchronously invalidate the Redis menu context cache.
     - **Params & Return:** `()` -> `void`
     - **Exceptions:** `IllegalStateException` if no active transaction synchronization.
     - **Branching:** `!TransactionSynchronizationManager.isSynchronizationActive()`.
     - **Business Rules:** Must run inside active Spring transaction; executes `cache::invalidateMenuContext` async via `CompletableFuture.runAsync` only after commit.
     - **Classification:** `INTEGRATION_TEST_CANDIDATE` — Relies on Spring `TransactionSynchronizationManager` commit/rollback lifecycle (unit test can verify `IllegalStateException` when inactive, while integration test verifies commit vs rollback behavior).

---

### 3.8 `MenuContextService` / `MenuContextServiceImpl`
- **Dependencies:** `MenuContextCacheService`, `MenuItemRepository`, `RecipeItemRepository`, `ObjectMapper`
- **Inner class:** `MenuItemContextDto`
- **Public Methods (3):**
  1. `public String getOrBuildContext()` (`@Transactional(readOnly = true)`)
     - **Purpose:** Returns cached menu context JSON if non-blank, otherwise rebuilds from PostgreSQL.
     - **Params & Return:** `()` -> `String`
     - **Exceptions:** Propagates `RuntimeException` if `rebuildContext` serialization fails.
     - **Branching:** `cached.isPresent() && !cached.get().trim().isEmpty()`.
     - **Business Rules:** Blank cached string is treated as cache miss and triggers rebuild.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Cache-aside read + blank-cache fallback.
     - **Scenarios:** **N1:** Cache hit with valid JSON -> returns cached without DB calls. **N2:** Cache miss (`Optional.empty()`) -> calls `rebuildContext()`. **E1:** Cache returns `""` or `"   "` -> treated as miss, triggers rebuild.
  2. `public void invalidateContext()` — `NOT_PRIORITY` (1-line delegation to `menuContextCacheService.invalidateMenuContext()`).
  3. `public String rebuildContext()` (`@Transactional(readOnly = true)`)
     - **Purpose:** Queries non-`DISCONTINUED` menu items & recipes from DB, infers missing ingredients, serializes to JSON, and caches in Redis.
     - **Params & Return:** `()` -> `String`
     - **Exceptions:** `RuntimeException` on JSON serialization failure.
     - **Branching:** `menuItems.isEmpty()`; recipe ingredient null checks; `ingredients.isEmpty()` -> `inferIngredientsFromNameAndDesc`; `category != null` (`-> "Khác"`); `try/catch` `objectMapper.writeValueAsString`.
     - **Business Rules:** Excludes `DISCONTINUED` items; does NOT cache stock/sellability; batch-loads recipes to avoid N+1; falls back to name/description ingredient inference when BOM is absent; caches `"[]"` when empty.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Context assembly, N+1 batch grouping, inference fallback, JSON serialization error handling.
     - **Scenarios:** **N1:** Items with recipes & categories -> serializes JSON array, calls `saveMenuContext`, returns JSON. **A1:** `objectMapper.writeValueAsString` throws -> throws `RuntimeException`, does NOT call `saveMenuContext`. **B1:** `menuItems` empty -> saves `"[]"` and returns `"[]"`. **E1:** Item has no `RecipeItem`s & null category -> uses `inferIngredientsFromNameAndDesc` & category `"Khác"`.
- **Private Helper (1, `NOT_PRIORITY`):** `inferIngredientsFromNameAndDesc(String, String)`.

---

### 3.9 `MenuExcelService` / `MenuExcelServiceImpl`
- **Dependencies:** `CategoryRepository`, `MenuItemRepository`, `MenuContextInvalidator`
- **Inner records:** `CategoryRow`, `ItemRow`
- **Public Methods (4):**
  1. `public MenuExcelPreview preview()` — `NOT_PRIORITY` (static sample preview after `CatalogAccess.requireOwner()`).
  2. `public byte[] template()` — `NOT_PRIORITY` (builds `.xlsx` from `preview()`).
  3. `public MenuExcelImportResponse importMenu(MultipartFile file)` — `NOT_PRIORITY` (1-line overload delegating to `importMenu(file, null)`).
  4. `public MenuExcelImportResponse importMenu(MultipartFile file, String confirmationToken)` (`@Transactional`)
     - **Purpose:** Strict two-sheet bulk menu importer (Categories + MenuItems) with full pre-write validation, cross-category conflict check, and SHA-256 duplicate confirmation gate.
     - **Params & Return:** `(MultipartFile file, String confirmationToken)` -> `MenuExcelImportResponse`
     - **Exceptions:** `UnauthorizedException`, `ForbiddenException`, `ValidationException`, `BusinessRuleException("EXCEL_DUPLICATES_CONFIRMATION_REQUIRED")`
     - **Branching:** Owner check; file null/empty/>5MB/`.xlsx`; `XSSFWorkbook` check; exact 2 sheets (`Danh mục`, `Món ăn`); header & extra-column & `MAX_ROWS=5000` validation; blank rows; formula rejection; serial positivity & uniqueness; duplicate category within file; DB category lookup (0 vs 1 vs >1 matches); `nextOrder > Integer.MAX_VALUE`; item category resolution; cross-category same-name conflict; `CATALOG` vs `FILE` duplicate classification; `rejectErrors`; SHA-256 `confirmationToken` match; conditional `categories.saveAll`, `items.saveAll`, `invalidator.afterCommit()`.
     - **Business Rules:** Validate ALL rows before ANY DB write; requires owner; formulas disallowed; prices `>= 0`, `<= 9999999999.99`, scale `<= 2`; rejects item names appearing in >1 category (DB or file); duplicates within same category require SHA-256 `confirmationToken` bound to file bytes + duplicate list + counts, and duplicates are skipped on confirmed import; invalidates cache only if new categories or items were saved.
     - **Classification:** `UNIT_TEST_CANDIDATE` — High-complexity parser, multi-layer validation, duplicate confirmation token workflow.
     - **Scenarios:**
       - **N1:** Valid `.xlsx` with 1 new category, 1 existing category, 2 new items -> saves 1 category & 2 items, `invalidator.afterCommit()` called, returns counts `(1, 1, 2, 0)`.
       - **N2:** Duplicate items (in DB or repeated in file) + matching `confirmationToken` -> skips duplicates, imports remaining unique items.
       - **A1:** Non-owner -> `ForbiddenException`.
       - **A2:** Null/empty/`>5MB`/`.xls` or `.csv`/password-protected/wrong sheet names/extra columns/formula cell/missing header/empty data -> `ValidationException` with structured `MenuExcelImportError` list.
       - **A3:** Duplicate category name in sheet, duplicate/non-positive/decimal STT, price `<0` or 3 decimals (`10.123`) or `> 9999999999.99`, missing category, or item name mapped to 2 different categories -> `ValidationException` (no DB writes).
       - **A4:** Duplicates detected with `confirmationToken == null` or mismatched token (tampered file or token) -> `BusinessRuleException("EXCEL_DUPLICATES_CONFIRMATION_REQUIRED")` containing `expectedToken`.
       - **B1:** File size exact `5 * 1024 * 1024` (valid) vs `5 * 1024 * 1024 + 1` (rejected); price `0` & `9999999999.99` (valid); `sheet.getLastRowNum() == 5000` (valid) vs `5001` (rejected).
       - **E1:** Unicode NFC vs NFD and extra internal whitespace in names (`key()` normalization) -> properly matched as equal.
       - **E2:** DB already has >1 active category with same name -> error reported (`Database có nhiều danh mục cùng tên`).
       - **E3:** All items in file are duplicates & confirmed -> `newCategories=0, newItems=0` -> `invalidator.afterCommit()` is NOT called.
- **Private Static Helpers (10, `NOT_PRIORITY`):** `confirmationToken`, `key`, `collect`, `rejectErrors`, `validateSheet`, `blank`, `text`, `decimal`, `validateSerial`, `fail`.

---

### 3.10 `MenuItemExcelService` / `MenuItemExcelServiceImpl`
- **Dependencies:** `MenuItemRepository`, `CategoryRepository`, `TaxCategoryService`
- **Public Methods (3):**
  1. `public byte[] generateTemplate()` — `NOT_PRIORITY` (static template + optional hidden `Categories_Ref` dropdown sheet).
  2. `public byte[] exportMenuItems()` (`@Transactional(readOnly = true)`)
     - **Purpose:** Exports all menu items with category, price, VAT rate, Vietnamese status, featured, and direct-sale flags to `.xlsx`.
     - **Params & Return:** `()` -> `byte[]`
     - **Exceptions:** `BusinessRuleException("EXCEL_EXPORT_ERROR")`
     - **Branching:** Null checks on `category`, `price`, `taxCategory`/`rate` (defaults `8.00`), `description`, `status` (defaults `Ngừng kinh doanh`), `isFeatured`, `isDirectSale`.
     - **Business Rules:** Formats booleans as `"CÓ"`/`"KHÔNG"` and enums in Vietnamese.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Null-safe formatting & enum/boolean mapping verification.
     - **Scenarios:** **N1:** Exports items across all 3 statuses with/without featured & directSale -> verified cell strings/numbers. **E1:** Item with null `category`, `price`, `taxCategory`, `description`, `status` -> defaults `""`, `0.0`, `8.00`, `""`, `"Ngừng kinh doanh"`.
  3. `public ExcelImportResultResponse importMenuItems(MultipartFile file)` (`@Transactional`)
     - **Purpose:** Parses `.xlsx`/`.xls` and upserts menu items by name, resolving existing categories and auto-creating tax rates.
     - **Params & Return:** `(MultipartFile file)` -> `ExcelImportResultResponse`
     - **Exceptions:** `BusinessRuleException("INVALID_FILE" | "INVALID_FILE_FORMAT" | "EMPTY_SHEET" | "EXCEL_PARSE_ERROR")`
     - **Branching:** File empty/extension checks; `sheet == null`; loop rows `1..lastRowNum`; `isRowEmpty`; blank name/category; price `null || < 0`; VAT `null` (`-> 8.00`) vs `< 0`; status parsing (Vietnamese/English/blank->`DISCONTINUED`/invalid); boolean flags (`CÓ`/`TRUE`/`YES`/`1`); category missing in DB; `findByNameAndIsDeletedFalse` update vs insert; per-row `try/catch`.
     - **Business Rules:** Categories must already exist (never auto-created); `TaxCategory` is auto-created via `taxCategoryService.findOrCreateByRate` with `vatRate` rounded `HALF_UP(2)`; matching item name updates existing item; invalid rows recorded in `errors` without aborting valid rows.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Multi-field parsing, Vietnamese/English status mapping, VAT rounding, upsert & partial-error handling.
     - **Scenarios:**
       - **N1:** Valid `.xlsx` with 1 new item (blank VAT -> `8.00`, blank status -> `DISCONTINUED`) + 1 existing item (`"Đang kinh doanh"`, `"CÓ"`, `"TRUE"`) -> `insertedCount=1`, `updatedCount=1`, `errorCount=0`.
       - **A1:** Empty/null file -> `INVALID_FILE`; unsupported extension -> `INVALID_FILE_FORMAT`; corrupt file -> `EXCEL_PARSE_ERROR`.
       - **A2:** Row with blank name, blank category, negative price, negative VAT, invalid status string, or non-existent category -> error added to `errors`, row skipped.
       - **B1:** `price = 0` (valid) vs `-0.01` (invalid); `vatRate = 0` (valid) vs `-0.01` (invalid); `vatRate = 8.125` -> rounded `8.13` (`HALF_UP`).
       - **E1 (NEED CONFIRMATION):** Unlike `MenuExcelServiceImpl` and `MenuItemServiceImpl`, this method does NOT call `CatalogAccess.requireOwner()` and does NOT call `MenuContextInvalidator` after commit — verify if intentional (security/cache-staleness risk!).
       - **E2 (NEED CONFIRMATION):** Non-numeric string in `price` cell returns `null` -> reported invalid, whereas non-numeric string in `vatRate` cell returns `null` -> silently defaults to `8.00`!
- **Private Helpers (8, `NOT_PRIORITY`):** `autoFitColumns`, `addStatusDropdownValidation`, `toVietnameseStatus`, `parseMenuItemStatus`, `createHeaderStyle`, `isRowEmpty`, `getCellStringValue`, `getCellBigDecimalValue`.

---

### 3.11 `MenuItemImageService` / `MenuItemImageServiceImpl`
- **Dependencies:** `MenuItemRepository`, `MenuItemImageRepository`, `CloudinaryClientAdapter`, `MenuItemImageMapper`, `MenuContextInvalidator`
- **Public Methods (2):**
  1. `public MenuItemImageResponse uploadImage(Long menuItemId, MultipartFile file, int displayOrder)` (`@Transactional`)
     - **Purpose:** Validates image magic bytes & content type, reserves DB ID under item lock, uploads to Cloudinary with rollback cleanup, updates URL, and invalidates cache.
     - **Params & Return:** `(Long menuItemId, MultipartFile file, int displayOrder)` -> `MenuItemImageResponse`
     - **Exceptions:** `UnauthorizedException`, `ForbiddenException`, `ValidationException`, `ResourceNotFoundException`, `IllegalStateException`
     - **Branching:** Owner check; `validateFile` (null/empty/`>5MB`, magic bytes for JPEG/PNG/WebP matching `Content-Type`, `IOException`); `lockMenu` (`id <= 0`, not found); `!isSynchronizationActive()`; `afterCompletion` (`status != STATUS_COMMITTED` cleanup with catch).
     - **Business Rules:** Requires `OWNER`; max 5 MB; strict magic-byte + MIME match (`image/jpeg`, `image/png`, `image/webp`); deterministic Cloudinary publicId `roms/menu-items/{menuId}/images/{imageId}`; registers `afterCompletion` rollback compensation to delete orphan Cloudinary asset if TX rolls back; invalidates menu cache after commit.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Strict magic-byte validation, Cloudinary upload/compensation flow, state guards *(plus Spring TX integration test recommended for actual rollback cleanup)*.
     - **Scenarios:**
       - **N1:** `OWNER` uploads valid PNG (`image/png` + PNG header) with active TX sync -> saves placeholder, uploads to `roms/menu-items/{id}/images/{imgId}`, updates URL, calls `invalidator.afterCommit()`.
       - **N2:** Valid JPEG (`FF D8 FF` + `image/jpeg`) and WebP (`RIFF....WEBP` + `image/webp`) -> accepted.
       - **A1:** Non-owner -> `ForbiddenException`.
       - **A2:** Null/empty/`>5MB`/spoofed MIME (PNG bytes with `image/jpeg`)/non-image bytes -> `ValidationException` (no DB or Cloudinary calls).
       - **A3:** `menuItemId <= 0` -> `ValidationException`; item not found -> `ResourceNotFoundException`.
       - **A4:** No active TX synchronization -> `IllegalStateException`.
       - **B1:** File size exact `5 * 1024 * 1024` (valid) vs `5 * 1024 * 1024 + 1` (rejected); byte lengths `< 3`, `< 8`, `< 12` for JPG/PNG/WebP.
       - **E1:** `client.upload` throws runtime exception -> DB TX rolls back and `afterCompletion(STATUS_ROLLED_BACK)` invokes `client.delete(publicId)` (catching any delete exception safely).
  2. `public void deleteImage(Long menuItemId, Long imageId)` (`@Transactional`)
     - **Purpose:** Deletes a menu item image from Cloudinary and PostgreSQL under menu lock, then invalidates cache.
     - **Params & Return:** `(Long menuItemId, Long imageId)` -> `void`
     - **Exceptions:** `UnauthorizedException`, `ForbiddenException`, `ValidationException`, `ResourceNotFoundException`
     - **Branching:** Owner check; `lockMenu` (`menuItemId <= 0`, missing); `imageId == null || imageId <= 0`; `findByIdAndMenuItemId` empty.
     - **Business Rules:** Owner-only; image must belong to `menuItemId`; deletes Cloudinary asset before DB row; invalidates cache after commit.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Ownership/scope validation & external-first deletion.
     - **Scenarios:** **N1:** Owner deletes existing image -> `client.delete(publicId)`, `images.delete`, `images.flush`, `invalidator.afterCommit()`. **A1:** Non-owner -> `ForbiddenException`; `menuItemId <= 0` or `imageId <= 0` -> `ValidationException`; missing menu item or image belonging to different menu item -> `ResourceNotFoundException`. **E1:** `client.delete` throws -> DB row is NOT deleted (atomic failure).
- **Private Helpers (3, `NOT_PRIORITY`):** `lockMenu`, `publicId`, `validateFile`.

---

### 3.12 `MenuItemService` / `MenuItemServiceImpl`
- **Dependencies:** `MenuItemRepository`, `CategoryRepository`, `MenuItemMapper`, `MenuContextInvalidator`, `MenuItemImageRepository`, `MenuItemImageMapper`, `CategoryMapper`, `MenuAvailabilityService`, `TaxCategoryRepository`, `RecipeItemRepository`
- **Public Methods (5):**
  1. `public PageResponse<MenuItemReadResponse> getMenuItems(Long categoryId, MenuItemStatus status, int quantity, Pageable pageable)` — `NOT_PRIORITY` (1-line overload delegating with `forOrder=false`).
  2. `public PageResponse<MenuItemReadResponse> getMenuItems(Long categoryId, MenuItemStatus status, int quantity, boolean forOrder, Pageable pageable)` (`@Transactional(readOnly = true)`)
     - **Purpose:** Queries paginated catalog menu items with role/order visibility rules, batch image lookup, and live sellability calculation.
     - **Params & Return:** `(Long categoryId, MenuItemStatus status, int quantity, boolean forOrder, Pageable pageable)` -> `PageResponse<MenuItemReadResponse>`
     - **Exceptions:** `UnauthorizedException`, `ValidationException`, `ForbiddenException`
     - **Branching:** Auth check; `quantity < 1`; `categoryId != null && <= 0`; `forOrder` vs `visibleStatuses(role)` (`OWNER`/`INVENTORY_STAFF` see all 3; `KITCHEN_STAFF`/`SERVICE_STAFF`/`TABLE_ACCOUNT` see `AVAILABLE` + `TEMPORARILY_UNAVAILABLE`); `status != null && !statuses.contains(status)`; `requireBom`; `page.isEmpty()`; sort field whitelist (`id, name, price, status, isFeatured`), default sort `id`, page size cap `100`.
     - **Business Rules:** `forOrder=true` restricts to `{AVAILABLE, TEMPORARILY_UNAVAILABLE}`, active category, and `requireBom=true`; `TABLE_ACCOUNT` & `SERVICE_STAFF` always require BOM; `TABLE_ACCOUNT` always filters active categories; images batch-loaded to prevent N+1; each item includes live `availability.checkSellability(id, quantity)`.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Complex RBAC/order visibility matrix, pageable sanitization, batch image mapping.
     - **Scenarios:**
       - **N1:** `OWNER` with `forOrder=false`, `status=null` -> queries all 3 statuses, `activeCategoryOnly=false`, `requireBom=false`, maps grouped images + sellability.
       - **N2:** `SERVICE_STAFF` or `forOrder=true` -> `statuses={AVAILABLE, TEMPORARILY_UNAVAILABLE}`, `requireBom=true`.
       - **N3:** `TABLE_ACCOUNT` -> `activeCategoryOnly=true`, `requireBom=true`.
       - **A1:** Unauthenticated -> `UnauthorizedException`; `quantity < 1` or `categoryId <= 0` -> `ValidationException`.
       - **A2:** `KITCHEN_STAFF` / `SERVICE_STAFF` / `TABLE_ACCOUNT` (or `forOrder=true`) explicitly requests `status=DISCONTINUED` -> `ForbiddenException`.
       - **A3:** Unsupported sort field (e.g., `"createdAt"`) -> `ValidationException`.
       - **B1:** `quantity=1` (valid) vs `quantity=0` (`ValidationException`); `pageSize=101` clamped to `100`.
       - **E1:** `page.isEmpty()` -> skips `images.findCatalogImages` query and returns empty `PageResponse`.
  3. `public MenuItemReadResponse getMenuItem(Long id, int quantity)` (`@Transactional(readOnly = true)`)
     - **Purpose:** Fetches single menu item enforcing role visibility, active category (`TABLE_ACCOUNT`), and BOM requirement (`TABLE_ACCOUNT`/`SERVICE_STAFF`).
     - **Params & Return:** `(Long id, int quantity)` -> `MenuItemReadResponse`
     - **Exceptions:** `UnauthorizedException`, `ValidationException`, `ResourceNotFoundException`
     - **Branching:** Auth check; `quantity < 1`; `id == null || <= 0`; filters on `visibleStatuses`, `TABLE_ACCOUNT` active category, `TABLE_ACCOUNT`/`SERVICE_STAFF` BOM existence.
     - **Business Rules:** Hides `DISCONTINUED`, inactive-category (`TABLE_ACCOUNT`), and BOM-less (`TABLE_ACCOUNT`/`SERVICE_STAFF`) items as `ResourceNotFoundException`.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Role visibility & BOM filter chain.
     - **Scenarios:** **N1:** `OWNER` views `DISCONTINUED` item without BOM -> returned with images & sellability. **N2:** `TABLE_ACCOUNT` views `AVAILABLE` item in active category with BOM -> returned. **A1:** `TABLE_ACCOUNT` views item in inactive category, or `SERVICE_STAFF` views item without BOM, or `KITCHEN_STAFF` views `DISCONTINUED` item -> `ResourceNotFoundException`. **A2:** `id <= 0` or `quantity < 1` -> `ValidationException`.
  4. `public MenuItemResponse createMenuItem(MenuItemWriteRequest request)` (`@Transactional`)
     - **Purpose:** Creates a new menu item (initially `DISCONTINUED`), assigns category & tax category (defaulting to 8%), saves, and invalidates cache.
     - **Params & Return:** `(MenuItemWriteRequest request)` -> `MenuItemResponse`
     - **Exceptions:** `UnauthorizedException`, `ForbiddenException`, `ResourceNotFoundException`
     - **Branching:** Owner check; category lookup; `taxCategories != null`; `request.getTaxCategoryId() != null` vs `item.getTaxCategory() == null` (fallback to 8.00 rate).
     - **Business Rules:** New items always start `DISCONTINUED`; if `taxCategoryId` omitted, defaults to tax rate `8.00` if present in DB; invalidates Redis cache after commit.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Default status, tax category fallback, cache invalidation.
     - **Scenarios:** **N1:** `OWNER` creates with explicit `taxCategoryId` -> status `DISCONTINUED`, assigned category & tax, `invalidator.afterCommit()` called. **N2:** `taxCategoryId == null` -> falls back to `taxCategories.findByRate(8.00)`. **A1:** Non-owner -> `ForbiddenException`; missing category or `taxCategoryId` -> `ResourceNotFoundException`. **E1:** `taxCategoryId == null` and no `8.00` rate in DB -> saved with `taxCategory=null`.
  5. `public MenuItemResponse updateMenuItem(Long id, MenuItemWriteRequest request)` (`@Transactional`)
     - **Purpose:** Updates an existing menu item under pessimistic lock, preserving existing tax category if omitted, and invalidates cache.
     - **Params & Return:** `(Long id, MenuItemWriteRequest request)` -> `MenuItemResponse`
     - **Exceptions:** `UnauthorizedException`, `ForbiddenException`, `ValidationException`, `ResourceNotFoundException`
     - **Branching:** Owner check; `id == null || <= 0`; `findByIdForUpdate` empty; `write()` tax/category branches.
     - **Business Rules:** Locks item for update; preserves existing `taxCategory` if `request.getTaxCategoryId() == null`, or defaults to `8.00` if item had none; invalidates cache after commit.
     - **Classification:** `UNIT_TEST_CANDIDATE` — Pessimistic lock, ID validation, tax preservation vs fallback.
     - **Scenarios:** **N1:** Updates item with `taxCategoryId == null` when item already has tax -> preserves existing tax without querying `8.00`. **N2:** Updates item with new `taxCategoryId` -> switches tax category. **A1:** Non-owner -> `ForbiddenException`; `id <= 0` -> `ValidationException`; missing item/category/tax -> `ResourceNotFoundException`.
- **Private Helpers (6, `NOT_PRIORITY`):** `readResponse`, `currentRole`, `visibleStatuses`, `requireQuantity`, `normalizePageable`, `write`.

---

## 4. Summary of `NEED CONFIRMATION` Items Found in Code

1. **`AiAssistantServiceImpl` (`recommendFromMenuItems` L210–212):** If all available dishes contain the diner's allergen, `if (nonAllergicItems.isEmpty()) nonAllergicItems = availableItems;` falls back to recommending allergenic dishes. Confirm if this safety fallback should instead return an empty list + allergy apology.
2. **`AiAssistantServiceImpl` vs `MenuAvailabilityServiceImpl`:** `AiAssistantServiceImpl.checkLiveSellability` treats a menu item with empty `recipeItems` as sellable (`true`), whereas `MenuAvailabilityServiceImpl.checkSellability` marks it NOT sellable (`false`, `"Chưa thiết lập định lượng nguyên liệu (BOM)"`).
3. **`AiAssistantServiceImpl.normalize` (L663–664):** Replaces `\bbơ\b` before `"bơ tỏi"`, making `"butter_toi"` unreachable in `matchesIngredient`.
4. **`AreaServiceImpl.updateAreaStatus`:** Does not reject `request.getIsActive() == null` explicitly (relies on DTO `@NotNull`).
5. **`AuthServiceImpl.refresh`:** Accepts `String deviceId` parameter but never validates or logs it against `session.getDeviceId()`.
6. **`BillServiceImpl.checkout`:** `billCode` sequence (`findMaxSequenceForDate + 1`) is not locked globally for the date, only per `ServiceSession` — concurrent checkouts across different tables on the same day could collide. Also verify `returnedQuantity > quantity` handling and VAT-inclusive (`totalTax = 0`) reporting expectations.
7. **`CatalogDeletionServiceImpl`:** Contains unused private method `menuItemInUse()`, and `deleteMenuItem` permanently deletes Cloudinary images + recipes even when soft-deleting an item referenced by historical `OrderItem`s.
8. **`DashboardServiceImpl.getBestSellingDishes`:** Silently resets `limit <= 0 || limit > 100` to `5` instead of throwing a validation error.
9. **`IngredientExcelServiceImpl.importIngredients` & `MenuItemExcelServiceImpl.importMenuItems`:**
   - Malformed non-numeric stock/VAT strings silently become `null` -> default to `0` / `8.00` instead of reporting a row error.
   - Duplicate names *within the same Excel file* are not explicitly checked before DB lookup.
   - **`MenuItemExcelServiceImpl.importMenuItems`** lacks `CatalogAccess.requireOwner()` and `MenuContextInvalidator` (unlike `MenuExcelServiceImpl` and `MenuItemServiceImpl`).
10. **`IngredientServiceImpl.importIngredients`:** Does not guard against empty `requests` list before `findExistingNamesIgnoreCase(names)`.
11. **`InventoryCheckServiceImpl.createInventoryCheck`:** Does not reject duplicate `ingredientId`s in `request.getItems()`.
12. **`KitchenServiceImpl.cookAll`:** Does not reject `CANCELLED` or `COMPLETED` orders if they have no `PENDING` items (no-ops silently). Also holds unused `PrinterService` dependency.
13. **`MenuAvailabilityServiceImpl.checkSellability`:** If a recipe has `quantityRequired <= 0` and no other recipes exist, `maxPossibleQuantity` evaluates to `0` even if `sellable == true`.

---

### 5. Service Layer (O–Z) — 27 Files (13 Interfaces, 14 Concrete Classes), 108 Concrete Methods

# Codebase Audit & Unit Test Analysis: `com.roms.service` (O–Z)

## 1. Inventory & Exact Counts

- **Total Java files scanned**: **27** (14 in `com.roms.service`, 13 in `com.roms.service.impl`)
- **Service Interfaces**: **13** (**77** declared methods)
- **Standalone Service Components in `com.roms.service`**: **1** (`SessionCodeGenerator`, **1** public method)
- **Service Implementation Classes in `com.roms.service.impl`**: **13**
  - Public `@Override` methods: **77**
  - Private helper methods: **26**
  - Nested static class methods (`PrinterServiceImpl`): **4**
  - Total concrete methods (Impl + `SessionCodeGenerator`): **108** (78 public + 26 private + 4 nested)

### Summary Table by Class / Interface

| # | Interface / Class | Interface Methods | Impl Public | Impl Private | Nested Methods | Total Concrete |
|---|---|---:|---:|---:|---:|---:|
| 1 | `OrderService` / `OrderServiceImpl` | 9 | 9 | 6 | 0 | 15 |
| 2 | `OtpRedisService` / `OtpRedisServiceImpl` | 9 | 9 | 3 | 0 | 12 |
| 3 | `PrinterService` / `PrinterServiceImpl` | 4 | 4 | 10 | 4 | 18 |
| 4 | `PromotionService` / `PromotionServiceImpl` | 7 | 7 | 4 | 0 | 11 |
| 5 | `PurchaseService` / `PurchaseServiceImpl` | 4 | 4 | 0 | 0 | 4 |
| 6 | `RecipeItemService` / `RecipeItemServiceImpl` | 5 | 5 | 0 | 0 | 5 |
| 7 | `RefreshTokenService` / `RefreshTokenServiceImpl` | 6 | 6 | 0 | 0 | 6 |
| 8 | `RestaurantSettingService` / `RestaurantSettingServiceImpl` | 3 | 3 | 1 | 0 | 4 |
| 9 | `ServiceSessionService` / `ServiceSessionServiceImpl` | 7 | 7 | 0 | 0 | 7 |
| 10 | `SessionCodeGenerator` (concrete `@Component`) | — | 1 | 0 | 0 | 1 |
| 11 | `StockMovementService` / `StockMovementServiceImpl` | 4 | 4 | 0 | 0 | 4 |
| 12 | `TableService` / `TableServiceImpl` | 6 | 6 | 0 | 0 | 6 |
| 13 | `TaxCategoryService` / `TaxCategoryServiceImpl` | 4 | 4 | 1 | 0 | 5 |
| 14 | `UserService` / `UserServiceImpl` | 9 | 9 | 1 | 0 | 10 |
| **Total** | **13 interfaces, 14 concrete classes** | **77** | **78** | **26** | **4** | **108** |

### Classification Summary (108 concrete methods)
- **`UNIT_TEST_CANDIDATE`**: **55**
- **`INTEGRATION_TEST_CANDIDATE`**: **17**
- **`NOT_PRIORITY`**: **36** (trivial getters, simple pass-throughs, private pure mappers covered via callers, AWT `Graphics2D` drawing helpers)

---

## 2. Per-Class & Per-Method Detailed Breakdown

---

### 2.1 `OrderService` & `OrderServiceImpl`
- **Interface**: `OrderService` (9 methods)
- **Impl**: `OrderServiceImpl` (9 public + 6 private = 15 methods)
- **Injected/Field Dependencies**: `OrderRepository`, `OrderItemRepository`, `MenuItemRepository`, `RecipeItemRepository`, `IngredientRepository`, `StockMovementRepository`, `ServiceSessionRepository`, `BillRepository`, `UserRepository`, `RestaurantSettingService`, `OrderEventPublisher`, `MenuAvailabilityService`, `EntityManager` (`@PersistenceContext`), `SecurityUtils` (static).

#### Public Methods

1. **`createOrder(CreateOrderRequest request)` -> `OrderResponse`**
   - **Purpose**: Create a PENDING order for an ACTIVE session, lock & deduct ingredient stocks atomically, record `ORDER_CONSUMPTION` movements, auto-pause depleted menu items, and publish STOMP event.
   - **Dependencies**: `SecurityUtils`, `ServiceSessionRepository`, `MenuItemRepository`, `RecipeItemRepository`, `IngredientRepository`, `UserRepository`, `OrderRepository`, `OrderItemRepository`, `RestaurantSettingService`, `StockMovementRepository`, `MenuAvailabilityService`, `OrderEventPublisher`, `EntityManager`.
   - **Exceptions**: `ForbiddenException`, `ResourceNotFoundException`, `BusinessRuleException` (`SESSION_NOT_ACTIVE`, `EMPTY_ORDER_ITEMS`, `MENU_ITEM_UNAVAILABLE`, `NO_RECIPE`, `INSUFFICIENT_STOCK`).
   - **Branching**: Auth/role check (`TABLE_ACCOUNT`, `SERVICE_STAFF`, `OWNER`); session status check; `TABLE_ACCOUNT` table isolation check; empty items check; loop over items (status `AVAILABLE`, non-empty recipes, aggregate requirements); loop sorted ingredient IDs (`findByIdForUpdate` + `refreshEntity`); loop sufficiency check; if insufficient -> nested loops building `affectedMenuItems` & `insufficientIngredients`; loop saving items + recipes (null `taxCategory`/rate fallback to `8.00`, stock deduction, `StockMovement` save).
   - **Business Rules**:
     - Only `TABLE_ACCOUNT`, `SERVICE_STAFF`, `OWNER` may create orders; `TABLE_ACCOUNT` restricted to its own `tableId`.
     - Session must be `ACTIVE`; items must be non-empty; every menu item must exist (`isDeleted=false`), be `AVAILABLE`, and have >=1 `RecipeItem` (BOM).
     - Ingredients locked in ascending ID order to avoid deadlocks; entire order rejected if any ingredient is insufficient.
     - Snapshots `unitPrice`, `taxRate` (default `8.00` if null — **NEED CONFIRMATION**), and `isVatInclusive` on `OrderItem`.
     - Triggers `menuAvailabilityService.autoPauseMenuItemsWithInsufficientStock` and `orderEventPublisher.publishOrderCreated`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`** — Rich multi-step orchestration, BOM aggregation across lines, deadlock-safe lock ordering, stock validation/deduction, and tax snapshot logic can be thoroughly unit-tested with mocks.
   - **Test Scenarios**:
     - **N1**: `SERVICE_STAFF` or `OWNER` creates order with multiple items sharing ingredients -> aggregates requirements, deducts stock, saves negative `ORDER_CONSUMPTION` movements, snapshots `isVatInclusive=true` and `taxRate`, calls `autoPause` & `publishOrderCreated`.
     - **N2**: `TABLE_ACCOUNT` creates order for its own `tableId` -> succeeds.
     - **N3**: `MenuItem.taxCategory` is null -> falls back to `8.00` (**NEED CONFIRMATION**).
     - **A1**: Unauthenticated (`SecurityUtils` empty) or disallowed role (`KITCHEN_STAFF`, `INVENTORY_STAFF`) -> `ForbiddenException`.
     - **A2**: `TABLE_ACCOUNT` with `userTableId == null`, `session.getTable() == null`, or mismatched `tableId` -> `ForbiddenException`.
     - **A3**: Session not found -> `ResourceNotFoundException`; session `CLOSED` -> `BusinessRuleException(SESSION_NOT_ACTIVE)`.
     - **A4**: `request.getItems()` is null or empty -> `BusinessRuleException(EMPTY_ORDER_ITEMS)`.
     - **A5**: MenuItem missing/deleted -> `ResourceNotFoundException`; status != `AVAILABLE` -> `BusinessRuleException(MENU_ITEM_UNAVAILABLE)`.
     - **A6**: MenuItem has empty recipe -> `BusinessRuleException(NO_RECIPE)`.
     - **A7**: Locked ingredient missing -> `ResourceNotFoundException`; creator user missing -> `ResourceNotFoundException`.
     - **A8**: Insufficient stock for 1 of N ingredients (including shared ingredient across 2 lines where each alone fits but combined exceeds stock) -> `BusinessRuleException(INSUFFICIENT_STOCK)` with `affectedMenuItems` & `insufficientIngredients`, zero saves.
     - **B1**: Exact stock boundary (`currentStock.compareTo(required) == 0`) -> succeeds with `newBalance = 0`.
     - **B2**: Stock shortfall by minimal fraction (`currentStock = 0.999`, `required = 1.000`) -> rejected.
     - **E1**: Duplicate `menuItemId` lines in same request (e.g., different notes) -> `menuItemMap` reuses lookup, requirements summed correctly, both `OrderItem`s persisted (**NEED CONFIRMATION** if duplicate `menuItemId` lines are allowed).
     - **E2**: Ingredient IDs provided out of order via items -> `findByIdForUpdate` invoked strictly in ascending `ingId` order.
     - **E3**: `EntityManager` is null or `refresh()` throws -> gracefully ignored, order creation completes.

2. **`getOrderById(Long id)` -> `OrderResponse`**
   - **Purpose**: Fetch order and its items by ID with `TABLE_ACCOUNT` table isolation.
   - **Dependencies**: `OrderRepository`, `OrderItemRepository`, `SecurityUtils`.
   - **Exceptions**: `ResourceNotFoundException`, `ForbiddenException`.
   - **Branching**: `currentUser != null && role == TABLE_ACCOUNT` -> compare `currentUser.tableId` vs `order.serviceSession.table.id`.
   - **Business Rules**: `TABLE_ACCOUNT` can only view orders belonging to its assigned table.
   - **Classification**: **`UNIT_TEST_CANDIDATE`** — Contains role-based table isolation and null-safe table checks.
   - **Test Scenarios**:
     - **N1**: Staff/Owner fetches order -> returns mapped `OrderResponse` with `totalAmount` excluding `CANCELLED` items.
     - **N2**: `TABLE_ACCOUNT` matching session table fetches order -> succeeds.
     - **A1**: Order not found -> `ResourceNotFoundException`.
     - **A2**: `TABLE_ACCOUNT` with mismatched `tableId` or `session.getTable() == null` -> `ForbiddenException`.
     - **E1**: `SecurityUtils.getCurrentUserPrincipal()` is empty (system/internal call) -> succeeds without throwing.

3. **`getOrders(Long sessionId, OrderStatus status)` -> `List<OrderResponse>`**
   - **Purpose**: Retrieve filtered orders; for `TABLE_ACCOUNT` without `sessionId`, resolves its active session automatically.
   - **Dependencies**: `SecurityUtils`, `ServiceSessionRepository`, `OrderRepository`, `OrderItemRepository`.
   - **Exceptions**: `ResourceNotFoundException`, `ForbiddenException`.
   - **Branching**: If `TABLE_ACCOUNT`: branch on `sessionId != null` (validate table ownership) vs `sessionId == null` (check `tableId == null` -> empty, `activeSession.isEmpty()` -> empty); else use `sessionId`; stream orders to fetch items.
   - **Business Rules**: `TABLE_ACCOUNT` cannot query another table's session; returns empty list if tablet has no `tableId` or no `ACTIVE` session.
   - **Classification**: **`UNIT_TEST_CANDIDATE`** — Multiple conditional branches for `TABLE_ACCOUNT` session resolution.
   - **Test Scenarios**:
     - **N1**: Non-tablet user queries with `sessionId` and/or `status` (including nulls) -> delegates to `findOrdersFiltered`.
     - **N2**: `TABLE_ACCOUNT` with `sessionId == null` and active session -> fetches orders for active session.
     - **N3**: `TABLE_ACCOUNT` with `sessionId` matching its table -> fetches orders for that session.
     - **A1**: `TABLE_ACCOUNT` passes `sessionId` not found -> `ResourceNotFoundException`.
     - **A2**: `TABLE_ACCOUNT` passes `sessionId` of another table (or `session.table == null`) -> `ForbiddenException`.
     - **E1**: `TABLE_ACCOUNT` with `sessionId == null` and (`tableId == null` or no `ACTIVE` session) -> returns `[]` without querying `orderRepository`.

4. **`getOrdersPaged(OrderStatus status, String session, LocalDate fromDate, LocalDate toDate, Pageable pageable)` -> `PageResponse<OrderResponse>`**
   - **Purpose**: Paginated order search with status, session string pattern, and date range filters.
   - **Dependencies**: `OrderRepository`, `OrderItemRepository`.
   - **Exceptions**: `ValidationException` (`INVALID_DATE_RANGE`).
   - **Branching**: `fromDate.isAfter(toDate)` check; `status != null`; `session` blank check; `fromDate != null`; `toDate != null`.
   - **Business Rules**: Defaults open bounds to `1970-01-01T00:00` and `2999-12-31T00:00`; `toDate` is inclusive (`toDate.plusDays(1).atStartOfDay()`); `session` trimmed & lowercased into `%...%`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`** — Date range validation, exclusive upper bound conversion, and pattern normalization logic.
   - **Test Scenarios**:
     - **N1**: All filters provided -> passes `List.of(status)`, `hasSession=true`, `%pattern%`, `fromDate.atStartOfDay()`, `toDate.plusDays(1).atStartOfDay()`.
     - **N2**: All filters null/blank -> passes all `OrderStatus.values()`, `hasSession=false`, `""`, `1970-01-01T00:00`, `2999-12-31T00:00`.
     - **A1**: `fromDate > toDate` -> `ValidationException(INVALID_DATE_RANGE)`.
     - **B1**: `fromDate == toDate` -> valid; `toDateTime` is `fromDate.plusDays(1).atStartOfDay()`.
     - **E1**: `session` is `"   "` (whitespace only) -> `hasSession=false`, `sessionPattern=""`; `session` is `" S-2026 "` -> `"%s-2026%"`.

5. **`cancelOrder(Long id, CancelOrderRequest request)` -> `OrderResponse`**
   - **Purpose**: Cancel a `PENDING` order, cancel all `PENDING` items, restore ingredient stocks via compensating movements, and publish status event.
   - **Dependencies**: `OrderRepository`, `OrderItemRepository`, `UserRepository`, `StockMovementRepository`, `IngredientRepository`, `OrderEventPublisher`, `SecurityUtils`, `EntityManager`.
   - **Exceptions**: `ResourceNotFoundException`, `ForbiddenException`, `BusinessRuleException` (`INVALID_ORDER_STATUS`).
   - **Branching**: Auth & role check; `TABLE_ACCOUNT` table check; `order.getStatus() != PENDING`; `request != null`; loop items (`item.getStatus() == PENDING` -> `cancelAndRestoreItem`).
   - **Business Rules**:
     - Only `TABLE_ACCOUNT` (same table), `SERVICE_STAFF`, `OWNER` allowed.
     - Only `PENDING` orders can be cancelled; skips items already `CANCELLED` (or non-`PENDING`). **NEED CONFIRMATION**: Can a `PENDING` order contain `COOKING`/`READY` items, and should those block order cancellation?
   - **Classification**: **`UNIT_TEST_CANDIDATE`** — State machine, role/table isolation, and stock restoration flow.
   - **Test Scenarios**:
     - **N1**: Staff cancels `PENDING` order with `PENDING` items -> order & items marked `CANCELLED`, stock restored, positive `ORDER_CONSUMPTION` compensating movements created, STOMP published.
     - **N2**: `TABLE_ACCOUNT` cancels its own table's `PENDING` order.
     - **A1**: Order not found -> `ResourceNotFoundException`.
     - **A2**: Unauthenticated or disallowed role -> `ForbiddenException`; `TABLE_ACCOUNT` wrong table -> `ForbiddenException`.
     - **A3**: Order status is `COOKING` / `COMPLETED` / `CANCELLED` -> `BusinessRuleException(INVALID_ORDER_STATUS)`.
     - **E1**: Order has mix of `PENDING` and already-`CANCELLED` items -> only `PENDING` items are restored/cancelled (no double restoration).
     - **E2**: `request == null` or `userRepository.findById` returns empty -> `reason = null`, `canceller = null`, movement note uses `"Hệ thống"`.

6. **`cancelOrderItem(Long orderId, Long itemId, CancelOrderItemRequest request)` -> `OrderItemResponse`**
   - **Purpose**: Fully or partially cancel a `PENDING` `OrderItem`, restore proportional/full stock, split cancelled portion if partial, and auto-cancel parent `Order` if all items become `CANCELLED`.
   - **Dependencies**: `OrderItemRepository`, `OrderRepository`, `UserRepository`, `StockMovementRepository`, `IngredientRepository`, `OrderEventPublisher`, `SecurityUtils`, `EntityManager`.
   - **Exceptions**: `ResourceNotFoundException`, `ForbiddenException`, `BusinessRuleException` (`INVALID_ORDER_ITEM_STATUS`, `INVALID_CANCEL_QUANTITY`).
   - **Branching**: `item.order.id != orderId`; auth/role check; `TABLE_ACCOUNT` table check; `item.status != PENDING`; `cancelQty` default vs request; `cancelQty < 1 || cancelQty > currentQty`; `cancelQty < currentQty` (partial split) vs full cancel -> check `allCancelled && parentOrder.status == PENDING`.
   - **Business Rules**:
     - Partial cancel reduces existing item quantity, creates a new `CANCELLED` split `OrderItem`, restores `netConsumed * cancelQty / currentQty` rounded `HALF_UP` to 3 decimals.
     - Full cancel marks item `CANCELLED`, restores full remaining net consumption, and auto-cancels parent `PENDING` order if all items are `CANCELLED`.
     - **NEED CONFIRMATION**: Should `cancelOrderItem` also verify `session.status == ACTIVE` or `order.status == PENDING`?
   - **Classification**: **`UNIT_TEST_CANDIDATE`** — Complex partial/full split logic, proportional rounding, and parent auto-cancellation.
   - **Test Scenarios**:
     - **N1**: Full cancel (`request == null` or `quantity == currentQty`) with other active items remaining -> item `CANCELLED`, full stock restored, parent order unchanged.
     - **N2**: Full cancel of last active item on `PENDING` order -> parent order auto-cancelled (`"All items cancelled"`), both item and order STOMP events published.
     - **N3**: Partial cancel (`cancelQty = 1` of `currentQty = 3`) -> original item qty reduced to `2`, new split `CANCELLED` item saved with `qty = 1`, proportional stock (`1/3` `HALF_UP` scale 3) restored.
     - **A1**: Item missing or `item.order.id != orderId` -> `ResourceNotFoundException`.
     - **A2**: Disallowed role or wrong-table `TABLE_ACCOUNT` -> `ForbiddenException`.
     - **A3**: Item status != `PENDING` -> `BusinessRuleException(INVALID_ORDER_ITEM_STATUS)`.
     - **B1**: `cancelQty == 0` or `cancelQty == currentQty + 1` -> `BusinessRuleException(INVALID_CANCEL_QUANTITY)`.
     - **B2**: `cancelQty == 1` when `currentQty == 1` -> takes full-cancel branch (not split).
     - **E1**: Multiple sequential partial cancels (e.g., 1 of 3 then remaining 2 of 2) -> second cancel sees reduced net consumption and restores exact remainder.
     - **E2**: `item.quantity` is null or `<= 0` -> defaults `currentQty = 1`.

7. **`completeOrderItem(Long orderId, Long itemId)` -> `OrderItemResponse`**
   - **Purpose**: Mark a `READY` item as `COMPLETED` (waitstaff delivery confirmation) and auto-complete parent order if all non-cancelled items are `COMPLETED`.
   - **Dependencies**: `SecurityUtils`, `OrderRepository`, `OrderItemRepository`, `OrderEventPublisher`, `EntityManager`.
   - **Exceptions**: `ForbiddenException`, `ResourceNotFoundException`, `BusinessRuleException` (`INVALID_ITEM_STATUS`).
   - **Branching**: Auth & role (`SERVICE_STAFF`, `OWNER`); `item.order.id != orderId`; `item.status != READY`; check `allFinished && activeCount > 0 && order.status != COMPLETED`.
   - **Business Rules**: Only `SERVICE_STAFF`/`OWNER`; locks `Order` then `OrderItem`; auto-completes parent order when all non-cancelled items are `COMPLETED`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`** — Role check, status validation, and parent auto-completion logic.
   - **Test Scenarios**:
     - **N1**: `SERVICE_STAFF` completes `READY` item while another item is `COOKING` -> item `COMPLETED`, parent order unchanged.
     - **N2**: Last non-cancelled item becomes `COMPLETED` (others `COMPLETED` or `CANCELLED`) -> parent order transitions to `COMPLETED`, publishes order + item events.
     - **A1**: `TABLE_ACCOUNT` / `KITCHEN_STAFF` / unauthenticated -> `ForbiddenException`.
     - **A2**: Order or item not found, or item belongs to different order -> `ResourceNotFoundException`.
     - **A3**: Item status is `PENDING`/`COOKING`/`COMPLETED`/`CANCELLED` -> `BusinessRuleException(INVALID_ITEM_STATUS)`.
     - **E1**: Parent order already `COMPLETED` -> does not re-publish order status change event.

8. **`getSessionDirectSaleItems(Long sessionId)` -> `List<DirectSaleItemDto>`**
   - **Purpose**: Return direct-sale items for a session with ordered/returned/used quantities and subtotal.
   - **Dependencies**: `ServiceSessionRepository`, `OrderItemRepository`.
   - **Exceptions**: `ResourceNotFoundException`.
   - **Branching**: `existsById(sessionId)` check; map items.
   - **Classification**: **`UNIT_TEST_CANDIDATE`** (lightweight, due to `used = max(0, ordered - returned)` and subtotal math in `mapToDirectSaleItemDto`).
   - **Test Scenarios**:
     - **N1**: Session exists -> returns mapped DTOs with `used = ordered - returned` and `subtotal = unitPrice * used`.
     - **A1**: Session not found -> `ResourceNotFoundException`.
     - **E1**: `returnedQuantity` null -> treated as 0; `returned > ordered` -> `used` clamped to 0; `unitPrice` null -> `subtotal = 0`.

9. **`returnSessionDirectSaleItems(Long sessionId, ReturnOrderItemsRequest request)` -> `List<DirectSaleItemDto>`**
   - **Purpose**: Set target returned quantities for direct-sale `COMPLETED` items in an `ACTIVE` session without an existing bill, adjust ingredient stock by delta, and record `ORDER_RETURN` movements.
   - **Dependencies**: `SecurityUtils`, `ServiceSessionRepository`, `BillRepository`, `OrderItemRepository`, `RecipeItemRepository`, `IngredientRepository`, `UserRepository`, `StockMovementRepository`, `OrderEventPublisher`, `EntityManager`.
   - **Exceptions**: `ForbiddenException`, `ResourceNotFoundException`, `BusinessRuleException` (`SESSION_NOT_ACTIVE`, `BILL_ALREADY_EXISTS`, `EMPTY_ITEMS`, `INVALID_ORDER_ITEM`, `ITEM_NOT_COMPLETED`, `NOT_DIRECT_SALE`, `INVALID_RETURN_QUANTITY`).
   - **Branching**: Auth & role (`SERVICE_STAFF`, `OWNER`); session lock & `ACTIVE` check; `billRepository.existsByServiceSessionId`; empty items check; batch lock `OrderItem`s; duplicate `orderItemId` merge; loop validating session ownership, `COMPLETED`, `isDirectSale`, `0 <= targetReturn <= quantity`, `delta != 0`; early return if `changedItemIds.isEmpty()`; batch load recipes; batch lock ingredients sorted ascending; loop adjusting stock (`delta > 0` vs `delta < 0` note) and saving.
   - **Business Rules**:
     - Only `SERVICE_STAFF` or `OWNER`; session must be `ACTIVE` and have no bill (**NEED CONFIRMATION**: what if bill was cancelled/voided?).
     - `returnQuantity` is the *new total returned quantity* (not incremental); negative `delta` reduces stock without checking `newBalance < 0` (**NEED CONFIRMATION**: should negative `delta` reject if `newBalance < 0`?).
   - **Classification**: **`UNIT_TEST_CANDIDATE`** — Rich validation, delta calculation (both positive return and negative undo-return), batch locking, and `ORDER_RETURN` movement recording.
   - **Test Scenarios**:
     - **N1**: Return `2` of `5` ordered items (previously `0` returned) -> `returnedQuantity = 2`, `delta = +2`, ingredient stock increased, positive `ORDER_RETURN` saved, STOMP event published.
     - **N2**: Reduce return from `3` to `1` -> `delta = -2`, ingredient stock decreased, negative `ORDER_RETURN` movement with `"Điều chỉnh giảm trả đồ"` note.
     - **A1**: Disallowed role (`TABLE_ACCOUNT`, `KITCHEN_STAFF`) -> `ForbiddenException`.
     - **A2**: Session not found -> `ResourceNotFoundException`; session `CLOSED` -> `BusinessRuleException(SESSION_NOT_ACTIVE)`; bill exists -> `BusinessRuleException(BILL_ALREADY_EXISTS)`.
     - **A3**: Empty/null items -> `BusinessRuleException(EMPTY_ITEMS)`; missing order item ID -> `ResourceNotFoundException`; missing locked ingredient -> `ResourceNotFoundException`.
     - **A4**: Item belongs to another session -> `INVALID_ORDER_ITEM`; item not `COMPLETED` -> `ITEM_NOT_COMPLETED`; `isDirectSale` false/null -> `NOT_DIRECT_SALE`.
     - **B1**: `targetReturn = -1` or `targetReturn = quantity + 1` -> `BusinessRuleException(INVALID_RETURN_QUANTITY)`.
     - **B2**: `targetReturn == 0` or `targetReturn == quantity` -> valid.
     - **E1**: `targetReturn == currentReturned` (`delta == 0`) for all items -> skips recipe/ingredient locks & saves, returns current list.
     - **E2**: Duplicate `orderItemId` in request -> last value wins via `(existing, replacement) -> replacement`.
     - **E3**: Negative `delta` causes `newBalance < 0` -> currently allowed (**NEED CONFIRMATION**).

#### Private Methods of `OrderServiceImpl`
10. `refreshEntity(Object entity)` -> `void` — **Classification**: `NOT_PRIORITY` (JPA `EntityManager.refresh` safety wrapper).
11. `cancelAndRestoreItem(OrderItem, String, User)` -> `void` — **Classification**: `NOT_PRIORITY` (private helper exercised via `cancelOrder` & `cancelOrderItem`).
12. `restoreStockForItem(OrderItem, int, int, String)` -> `void` — **Classification**: `NOT_PRIORITY` (private helper exercised via `cancelOrder` & `cancelOrderItem`; aggregates net `ORDER_CONSUMPTION` movements and restores proportional/full stock).
13. `mapToOrderResponse(Order, List<OrderItem>)` -> `OrderResponse` — **Classification**: `NOT_PRIORITY` (pure mapper exercised via public tests).
14. `mapToOrderItemResponse(OrderItem)` -> `OrderItemResponse` — **Classification**: `NOT_PRIORITY` (pure mapper).
15. `mapToDirectSaleItemDto(OrderItem)` -> `DirectSaleItemDto` — **Classification**: `NOT_PRIORITY` (pure mapper exercised via `getSessionDirectSaleItems`).

---

### 2.2 `OtpRedisService` & `OtpRedisServiceImpl`
- **Interface**: `OtpRedisService` (9 methods)
- **Impl**: `OtpRedisServiceImpl` (9 public + 3 private = 12 methods)
- **Dependencies**: `StringRedisTemplate`, `@Value` `defaultTtlSeconds` (default 300), `@Value` `maxAttempts` (default 5).

#### Public Methods

1. **`storeOtp(String email, String hashedOtp)` -> `void`**
   - **Purpose**: Delegates to `storeOtp(email, hashedOtp, Duration.ofSeconds(defaultTtlSeconds))`.
   - **Exceptions**: None explicitly thrown.
   - **Classification**: **`UNIT_TEST_CANDIDATE`** (trivial delegation, test alongside overload).
   - **Scenarios**: **N1**: Stores hash with `Duration.ofSeconds(defaultTtlSeconds)` and deletes attempts key.

2. **`storeOtp(String email, String hashedOtp, Duration ttl)` -> `void`**
   - **Purpose**: Normalize email, set `otp:{email}:hash` with TTL, delete `otp:{email}:attempts`.
   - **Dependencies**: `StringRedisTemplate` (`opsForValue().set`, `delete`).
   - **Exceptions**: Propagates Redis exceptions if any.
   - **Branching**: `normalizeEmail` (`email != null`).
   - **Business Rules**: Normalizes email (trim + lowercase ROOT) and resets attempt counter on new OTP. **NEED CONFIRMATION**: What should happen if `email` is null/blank (currently produces `otp::hash`)?
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Scenarios**:
     - **N1**: Valid email `" User@Example.COM "` -> writes key `"otp:user@example.com:hash"` with `ttl` and deletes `"otp:user@example.com:attempts"`.
     - **E1**: `email == null` -> normalizes to `""` (`"otp::hash"`) (**NEED CONFIRMATION**).

3. **`getOtpHash(String email)` -> `Optional<String>`**
   - **Purpose**: Fetch `otp:{normalizedEmail}:hash` from Redis.
   - **Classification**: **`NOT_PRIORITY`** (1-line Redis read wrapped in `Optional.ofNullable`).

4. **`incrementAttempts(String email)` -> `int`**
   - **Purpose**: Atomically increment `otp:{email}:attempts`; on first attempt (`attempts == 1`), set expiration matching remaining TTL of `hashKey` (if `> 0`) or `defaultTtlSeconds`.
   - **Dependencies**: `StringRedisTemplate` (`increment`, `getExpire`, `expire`).
   - **Exceptions**: None explicitly thrown.
   - **Branching**: `currentCount != null`; `attempts == 1`; `remainingTtl != null && remainingTtl > 0`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Scenarios**:
     - **N1**: First attempt (`increment` returns `1`) when `hashKey` has `remainingTtl = 180` -> sets `attemptsKey` expire to `180s`, returns `1`.
     - **N2**: Subsequent attempt (`increment` returns `2`) -> does NOT call `getExpire`/`expire`, returns `2`.
     - **B1**: `remainingTtl == 0` or `-1` or `-2` or `null` on first attempt -> falls back to `defaultTtlSeconds`.
     - **E1**: `stringRedisTemplate.opsForValue().increment(...)` returns `null` (e.g. pipeline/mock edge) -> defaults to `1` and sets expire.

5. **`getAttempts(String email)` -> `int`**
   - **Purpose**: Read attempts string from Redis and parse int, returning `0` if absent or non-numeric.
   - **Dependencies**: `StringRedisTemplate`.
   - **Exceptions**: Catches `NumberFormatException`.
   - **Branching**: `value == null`; `try/catch NumberFormatException`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Scenarios**:
     - **N1**: Redis returns `"3"` -> returns `3`.
     - **A1**: Redis contains corrupted non-numeric value `"abc"` -> logs warning, returns `0`.
     - **E1**: Redis returns `null` -> returns `0`.

6. **`isMaxAttemptsReached(String email)` -> `boolean`**
   - **Purpose**: Check `getAttempts(email) >= maxAttempts`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Scenarios**:
     - **N1**: Attempts `4` < `5` -> `false`.
     - **B1**: Attempts `5` == `maxAttempts` (`5`) -> `true`; attempts `6` > `5` -> `true`.

7. **`deleteOtp(String email)` -> `void`**
   - **Purpose**: Delete both hash and attempts keys from Redis.
   - **Classification**: **`NOT_PRIORITY`** (simple Redis batch delete, normalized email).

8. **`getDefaultTtlSeconds()` -> `long`** — **Classification**: **`NOT_PRIORITY`** (simple field getter).
9. **`getMaxAttempts()` -> `int`** — **Classification**: **`NOT_PRIORITY`** (simple field getter).

#### Private Methods of `OtpRedisServiceImpl`
10. `normalizeEmail(String)` -> `String` — **Classification**: `NOT_PRIORITY` (covered via public tests).
11. `buildHashKey(String)` -> `String` — **Classification**: `NOT_PRIORITY`.
12. `buildAttemptsKey(String)` -> `String` — **Classification**: `NOT_PRIORITY`.

---

### 2.3 `PrinterService` & `PrinterServiceImpl`
- **Interface**: `PrinterService` (4 methods)
- **Impl**: `PrinterServiceImpl` (4 public + 10 private + 4 nested methods = 18 methods)
- **Dependencies**: `RestaurantSettingService`, `BillService`, `OrderRepository`, `OrderItemRepository`, `Executors.newSingleThreadExecutor()`, `javax.print.*`, `java.awt.print.*`.

#### Public Methods
1. **`getInstalledPrinters()` -> `List<String>`**
   - **Purpose**: Enumerate OS print service names via `PrintServiceLookup.lookupPrintServices(null, null)`.
   - **Exceptions**: Catches `Exception`, logs, returns empty list.
   - **Branching**: `printServices == null || length == 0`; loop; `try/catch`.
   - **Classification**: **`INTEGRATION_TEST_CANDIDATE`** (depends directly on static OS `javax.print.PrintServiceLookup` and host drivers).

2. **`printBill(Long billId)` -> `void`**
   - **Purpose**: Submits async task to fetch settings & bill, validate printer name, and execute `BillReceiptPrintable`.
   - **Dependencies**: `ExecutorService`, `RestaurantSettingService`, `BillService`, `PrintServiceLookup`, `PrinterJob`.
   - **Exceptions**: Caught inside Runnable (`Exception` logged).
   - **Branching**: `paperSize` null fallback `"K80"`; `printerName == null || isBlank()`.
   - **Classification**: **`INTEGRATION_TEST_CANDIDATE`** (async executor + `java.awt.print.PrinterJob` + OS spooler).

3. **`printProforma(Long sessionId)` -> `void`**
   - **Purpose**: Submits async task to fetch settings & bill preview, validate printer name, and execute `ProformaReceiptPrintable`.
   - **Dependencies**: `ExecutorService`, `RestaurantSettingService`, `BillService`, `PrintServiceLookup`, `PrinterJob`.
   - **Classification**: **`INTEGRATION_TEST_CANDIDATE`** (async executor + `PrinterJob` + OS spooler).

4. **`printKitchenReadyTicket(Long orderId, List<Long> readyOrderItemIds)` -> `void`**
   - **Purpose**: Submits async task; checks `printReadyTicket` flag & printer name, loads order & items (`readyOrderItemIds` or all order items), and executes `KitchenReadyTicketPrintable`.
   - **Dependencies**: `ExecutorService`, `RestaurantSettingService`, `OrderRepository`, `OrderItemRepository`, `PrintServiceLookup`, `PrinterJob`.
   - **Branching**: `isEnabled != null && !isEnabled`; `printerName` blank; `order == null`; `readyOrderItemIds` empty vs non-empty; `items.isEmpty()`; `tableCode` null fallback `"N/A"`.
   - **Classification**: **`INTEGRATION_TEST_CANDIDATE`** (async executor + DB + `PrinterJob`).

#### Private & Nested Methods of `PrinterServiceImpl`
5. `executePrintJob(String, String, String, Printable)` -> `void` — **Classification**: **`INTEGRATION_TEST_CANDIDATE`** (checks `app.printer.simulate` system property and invokes `PrinterJob.getPrinterJob()`).
6. `findPrintService(String)` -> `PrintService` — **Classification**: **`NOT_PRIORITY`** (static `PrintServiceLookup` wrapper).
7. `createPageFormat(PrinterJob, String, PrintService)` -> `PageFormat` — **Classification**: **`NOT_PRIORITY`** (AWT `Paper` dimension setup; note **NEED CONFIRMATION** on thermal vs sheet fallback behavior).
8. `isSheetPrinter(PrintService, PrinterJob)` -> `boolean` — **Classification**: **`NOT_PRIORITY`** (printer driver capability heuristic).
9. `drawKitchenItem(...)` -> `int` — **Classification**: **`NOT_PRIORITY`** (`Graphics2D` AWT drawing).
10. `drawCenter(...)` -> `int` — **Classification**: **`NOT_PRIORITY`** (`Graphics2D` AWT drawing).
11. `drawRow(...)` -> `int` — **Classification**: **`NOT_PRIORITY`** (`Graphics2D` AWT drawing).
12. `drawDivider(...)` -> `int` — **Classification**: **`NOT_PRIORITY`** (`Graphics2D` AWT drawing).
13. `drawTableHeaders(...)` -> `int` — **Classification**: **`NOT_PRIORITY`** (`Graphics2D` AWT drawing).
14. `drawItemRow(...)` -> `int` — **Classification**: **`NOT_PRIORITY`** (`Graphics2D` AWT drawing; note divides `price.longValue() / 1000 + "k"`, **NEED CONFIRMATION** if truncation under 1,000đ is intentional).
15. **`TicketLayout.calculate(PageFormat pageFormat, String paperSize)` -> `TicketLayout`**
    - **Purpose**: Compute centered `startX` and clamped `width` from `pageFormat.getImageableWidth()` and `paperSize` (`K58`, `A5`, default `K80`).
    - **Branching**: `if ("K58")` / `else if ("A5")` / `else`.
    - **Classification**: **`UNIT_TEST_CANDIDATE`** (pure deterministic layout math with branching).
    - **Test Scenarios**:
      - **N1**: `K58` on `200pt` imageable width -> `width = 144`, `startX = 28`.
      - **N2**: `K80` (or null/unknown) on `400pt` imageable width -> `width = 206`, `startX = 97`.
      - **N3**: `A5` on `379.5pt` imageable width -> `width = 379`, `startX = 0`.
      - **B1**: `pageWidth < targetWidth` (e.g., `120pt` with `K58`) -> `width` clamped to `120`, `startX = 0` (never negative).
16. `BillReceiptPrintable.print(Graphics, PageFormat, int)` -> `int` — **Classification**: **`NOT_PRIORITY`** (AWT `Printable`; note null `amountBeforeDiscount`/`totalAmount` would cause `DecimalFormat` NPE).
17. `ProformaReceiptPrintable.print(Graphics, PageFormat, int)` -> `int` — **Classification**: **`NOT_PRIORITY`** (AWT `Printable`).
18. `KitchenReadyTicketPrintable.print(Graphics, PageFormat, int)` -> `int` — **Classification**: **`NOT_PRIORITY`** (AWT `Printable`).

---

### 2.4 `PromotionService` & `PromotionServiceImpl`
- **Interface**: `PromotionService` (7 methods)
- **Impl**: `PromotionServiceImpl` (7 public + 4 private = 11 methods)
- **Dependencies**: `PromotionRepository`, `UserRepository`, `SecurityUtils`.

#### Public Methods
1. **`getPromotions(String search, Boolean isActive, Pageable pageable)` -> `Page<PromotionResponse>`**
   - **Purpose**: Filtered paginated promotions with batch-fetched bill usage counts and computed `statusBadge`.
   - **Dependencies**: `PromotionRepository`.
   - **Branching**: `search` blank normalization; `promoPage.isEmpty()`; `fetchUsedCounts`; `computeStatusBadge`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Non-empty page -> batch-fetches usage counts once, maps each with `usedCount` (default `0L` if missing in count query) and `statusBadge`.
     - **E1**: Empty page -> returns `Page.empty(pageable)` without calling `countUsedBillsByPromotionIds`.
     - **E2**: `search = "   "` -> passes `null` to repository; `search = " SALE "` -> passes `"SALE"`.

2. **`getValidPromotions()` -> `List<PromotionDto>`**
   - **Purpose**: Return currently valid promotions for today whose `usedCount < maxUses` (or `maxUses == null`).
   - **Dependencies**: `PromotionRepository`.
   - **Branching**: `promos.isEmpty()`; filter `maxUses == null || used < maxUses`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Mix of unlimited (`maxUses == null`), under-limit (`used < maxUses`), and exhausted (`used >= maxUses`) -> excludes exhausted ones.
     - **E1**: `findValidPromotions(today)` returns empty -> returns `[]` without calling `countUsedBillsByPromotionIds`.
     - **B1**: `used == maxUses` -> excluded; `used == maxUses - 1` -> included.

3. **`getPromotionById(Long id)` -> `PromotionResponse`**
   - **Purpose**: Retrieve non-deleted promotion with usage count.
   - **Exceptions**: `ResourceNotFoundException`.
   - **Branching**: `!Boolean.TRUE.equals(p.getIsDeleted())`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Active non-deleted promotion -> returns response with `usedCount` and `statusBadge`.
     - **A1**: Not found or `isDeleted == true` -> `ResourceNotFoundException`.

4. **`createPromotion(PromotionWriteRequest request)` -> `PromotionResponse`**
   - **Purpose**: Validate promo code/dates/percentage, normalize code uppercase, set default `startDate = LocalDate.now()` and `isActive = true`, save with `createdBy`.
   - **Dependencies**: `PromotionRepository`, `UserRepository`, `SecurityUtils`.
   - **Exceptions**: `BusinessRuleException` (`INVALID_DISCOUNT_PERCENT`, `INVALID_DATE_RANGE`, `PROMOTION_CODE_ALREADY_EXISTS`), `UnauthorizedException`, `ResourceNotFoundException`.
   - **Branching**: `startDate` null fallback; `DiscountType.PERCENT` > 100; `endDate.isBefore(startDate)`; duplicate code check; `isActive` null fallback; `try/catch DataIntegrityViolationException` (`chk_promotions_period` vs duplicate code).
   - **Business Rules**:
     - Code trimmed & uppercased; `PERCENT` cannot exceed `100` (**NEED CONFIRMATION**: should `<= 0` for `PERCENT` or `FIXED` also be rejected in service?); `endDate >= startDate`.
     - Note: mutates `request.setStartDate(effectiveStartDate)`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Valid `PERCENT` (`15%`) and valid `FIXED` (`50000`) with explicit dates & `isActive=false` -> saved with uppercase trimmed code and `usedCount=0`.
     - **N2**: `startDate == null`, `isActive == null` -> defaults to `LocalDate.now()` and `true`.
     - **A1**: `PERCENT` with `100.01` -> `BusinessRuleException(INVALID_DISCOUNT_PERCENT)`.
     - **A2**: `endDate` before `startDate` -> `BusinessRuleException(INVALID_DATE_RANGE)`.
     - **A3**: Duplicate code -> `BusinessRuleException(PROMOTION_CODE_ALREADY_EXISTS)`.
     - **A4**: Unauthenticated or user missing in DB -> `UnauthorizedException` / `ResourceNotFoundException`.
     - **A5**: `saveAndFlush` throws `DataIntegrityViolationException` with `"chk_promotions_period"` -> `INVALID_DATE_RANGE`; other message -> `PROMOTION_CODE_ALREADY_EXISTS`.
     - **B1**: `PERCENT == 100`, `endDate == startDate`, `endDate == null` -> all valid.
     - **E1**: `FIXED` with value `> 100` (e.g. `50000`) -> allowed (not blocked by percent check).

5. **`updatePromotion(Long id, PromotionWriteRequest request)` -> `PromotionResponse`**
   - **Purpose**: Update existing non-deleted promotion with fallback `startDate` (`promo.startDate` -> `promo.createdAt.toLocalDate()` -> `now`), excluding self ID from code uniqueness check.
   - **Dependencies**: `PromotionRepository`.
   - **Exceptions**: `ResourceNotFoundException`, `BusinessRuleException`.
   - **Branching**: `isDeleted` filter; fallback `startDate` ternary chain; `request.getIsActive() != null`; `validatePromotionRequest(..., id)`; `DataIntegrityViolationException` handling.
   - **Business Rules**: **NEED CONFIRMATION**: Is editing discount value/dates/code unrestricted even if promotion already has used bills (`usedCount > 0`)?
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Valid update changing name, code, discount, dates, `isActive` -> returns updated response with `countUsedBills`.
     - **N2**: `request.startDate == null` falls back to `promo.startDate` (or `promo.createdAt.toLocalDate()` if null); `request.isActive == null` keeps existing `isActive`.
     - **A1**: Promotion not found or `isDeleted == true` -> `ResourceNotFoundException`.
     - **A2**: `PERCENT > 100`, `endDate < startDate`, duplicate code on another ID, or `DataIntegrityViolationException` -> corresponding `BusinessRuleException`.
     - **E1**: Keeping the same code (different case `"summer20"` vs `"SUMMER20"`) -> allowed via `IdNot` check.

6. **`deletePromotion(Long id)` -> `void`**
   - **Purpose**: Soft-delete non-deleted promotion (`isDeleted = true`).
   - **Exceptions**: `ResourceNotFoundException`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Existing non-deleted promotion -> sets `isDeleted = true` and saves.
     - **A1**: Not found or already `isDeleted == true` -> `ResourceNotFoundException`.

7. **`toggleActive(Long id)` -> `PromotionResponse`**
   - **Purpose**: Flip `isActive` boolean on non-deleted promotion and recompute `statusBadge`.
   - **Exceptions**: `ResourceNotFoundException`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: `isActive == true` -> becomes `false` (`statusBadge = "INACTIVE"`); `false` -> `true`.
     - **A1**: Not found or `isDeleted == true` -> `ResourceNotFoundException`.
     - **E1**: `isActive == null` -> `!Boolean.TRUE.equals(null)` flips to `true`.

#### Private Methods of `PromotionServiceImpl`
8. `validatePromotionRequest(PromotionWriteRequest, String, Long)` -> `void` — **Classification**: `NOT_PRIORITY` (covered by `createPromotion` & `updatePromotion`).
9. `fetchUsedCounts(Collection<Long>)` -> `Map<Long, Long>` — **Classification**: `NOT_PRIORITY` (covered by `getPromotions` & `getValidPromotions`).
10. `mapToResponse(Promotion, long)` -> `PromotionResponse` — **Classification**: `NOT_PRIORITY` (covered by callers).
11. `computeStatusBadge(Promotion, long)` -> `String` — **Classification**: **`UNIT_TEST_CANDIDATE`** (or tested directly through `getPromotionById`/`getPromotions`: precedence `INACTIVE` > `NOT_STARTED` > `EXPIRED` > `OUT_OF_USES` > `ACTIVE`; boundaries `today == startDate`, `today == endDate`, `usedCount == maxUses`).
    - **Scenarios (via `getPromotionById`)**:
      - **N1**: `isActive=true`, `startDate <= today <= endDate`, `used < maxUses` -> `"ACTIVE"`.
      - **B1**: `today == startDate` -> `"ACTIVE"`; `today == startDate.minusDays(1)` -> `"NOT_STARTED"`.
      - **B2**: `today == endDate` -> `"ACTIVE"`; `today == endDate.plusDays(1)` -> `"EXPIRED"`.
      - **B3**: `used == maxUses` -> `"OUT_OF_USES"`.
      - **E1**: Priority when multiple apply: `isActive=false` overrides `EXPIRED`/`OUT_OF_USES` (`"INACTIVE"`); `EXPIRED` overrides `OUT_OF_USES` (`"EXPIRED"`).

---

### 2.5 `PurchaseService` & `PurchaseServiceImpl`
- **Interface**: `PurchaseService` (4 methods)
- **Impl**: `PurchaseServiceImpl` (4 public = 4 methods)
- **Dependencies**: `PurchaseRepository`, `PurchaseItemRepository`, `IngredientRepository`, `UserRepository`, `StockMovementService`, `PurchaseMapper`, `SecurityUtils`.

#### Public Methods
1. **`getPurchases(LocalDate fromDate, LocalDate toDate, Pageable pageable)` -> `Page<PurchaseResponse>`**
   - **Purpose**: Query purchases by optional date range (`fromDate` and/or `toDate`, or all ordered desc).
   - **Branching**: 4-way `if/else if` on `fromDate` and `toDate` nullness.
   - **Business Rules**: Note: unlike `OrderServiceImpl`, does NOT reject `fromDate > toDate` (**NEED CONFIRMATION** if date-range validation is expected).
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Scenarios**:
     - **N1**: Both `fromDate` & `toDate` -> `findByPurchaseDateBetween`.
     - **N2**: Only `fromDate` -> `findByPurchaseDateGreaterThanEqual`.
     - **N3**: Only `toDate` -> `findByPurchaseDateLessThanEqual`.
     - **N4**: Both null -> `findAllByOrderByPurchaseDateDesc`.

2. **`getPurchaseById(Long id)` -> `PurchaseDetailResponse`**
   - **Purpose**: Fetch purchase header and ordered line items.
   - **Exceptions**: `ResourceNotFoundException`.
   - **Classification**: **`NOT_PRIORITY`** (simple 2-query lookup + mapper).

3. **`createPurchase(CreatePurchaseRequest request, Long userId)` -> `PurchaseDetailResponse`**
   - **Purpose**: Create purchase receipt, lock ingredients in ascending ID order, reject inactive ingredients, increase stock, save `PurchaseItem`s, record `PURCHASE` `StockMovement`s, and update `totalAmount`.
   - **Dependencies**: `UserRepository`, `PurchaseRepository`, `IngredientRepository`, `PurchaseItemRepository`, `StockMovementService`, `PurchaseMapper`.
   - **Exceptions**: `ResourceNotFoundException`, `BusinessRuleException` (`INGREDIENT_INACTIVE`).
   - **Branching**: `userId != null`; `request.getItems() != null`; loop sorted items; `ingredient.getIsActive()`; `ingredient.getCurrentStock() != null`.
   - **Business Rules**:
     - Locks ingredients sorted by `ingredientId` to prevent deadlocks.
     - Rejects inactive ingredients (`INGREDIENT_INACTIVE`).
     - Initializes null `currentStock` to `ZERO`.
     - **NEED CONFIRMATION**: What if `request.getItems()` contains duplicate `ingredientId` lines, or is empty?
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Scenarios**:
     - **N1**: Valid `userId` and 2 items -> locks in ascending `ingredientId` order, computes `subtotal = qty * unitPrice` & `totalAmount`, updates `currentStock`, records `PURCHASE` movements with user info.
     - **N2**: `userId == null` -> skips `userRepository`, sets `createdBy = null`, note uses `"Hệ thống"`.
     - **A1**: `userId` not found -> `ResourceNotFoundException`.
     - **A2**: Ingredient not found -> `ResourceNotFoundException`.
     - **A3**: Ingredient `isActive` is `false` or `null` -> `BusinessRuleException(INGREDIENT_INACTIVE)`.
     - **E1**: `ingredient.getCurrentStock()` is `null` -> treated as `BigDecimal.ZERO`.
     - **E2**: `request.getItems()` is `null` or empty -> creates purchase with `totalAmount = 0`, 0 movements.

4. **`correctPurchaseItem(Long purchaseId, Long itemId, UpdatePurchaseItemRequest request)` -> `PurchaseDetailResponse`**
   - **Purpose**: Correct quantity/unitPrice of an existing `PurchaseItem`, adjust ingredient stock by `deltaQuantity`, prevent negative stock, recalculate `subtotal` & `purchase.totalAmount`, and record compensating `PURCHASE` movement if `deltaQuantity != 0`.
   - **Dependencies**: `PurchaseRepository`, `PurchaseItemRepository`, `IngredientRepository`, `StockMovementService`, `PurchaseMapper`, `SecurityUtils`.
   - **Exceptions**: `ResourceNotFoundException`, `BusinessRuleException` (`INSUFFICIENT_STOCK`).
   - **Branching**: `currentStock != null`; `newStock.compareTo(ZERO) < 0`; `deltaQuantity.compareTo(ZERO) != 0`; `currentUser != null`; `reason` blank check.
   - **Business Rules**:
     - Cannot reduce quantity if resulting `currentStock + deltaQuantity < 0`.
     - Only records `StockMovement` when `deltaQuantity != 0` (price-only correction skips `StockMovement`).
     - **NEED CONFIRMATION**: Should correction check if ingredient became inactive or enforce a correction time window?
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Scenarios**:
     - **N1**: Increase quantity (`old=10, new=15`) & change price -> stock `+5`, `totalAmount` updated by `deltaSubtotal`, `StockMovement` recorded with `+5` and actor/reason note.
     - **N2**: Decrease quantity within available stock (`currentStock=10, delta=-4 -> newStock=6`) -> succeeds, `StockMovement` recorded with `-4`.
     - **N3**: Price-only change (`deltaQuantity == 0`) -> updates item & `totalAmount`, does NOT call `recordPurchase`.
     - **A1**: Purchase, purchaseItem (`findByIdAndPurchaseId`), or ingredient missing -> `ResourceNotFoundException`.
     - **A2**: Decreasing quantity causes `newStock < 0` -> `BusinessRuleException(INSUFFICIENT_STOCK)`, nothing saved.
     - **B1**: Exact deduction to zero (`currentStock=5, delta=-5 -> newStock=0`) -> allowed.
     - **E1**: `ingredient.getCurrentStock() == null` -> treated as `ZERO`.
     - **E2**: `SecurityUtils` empty & `reason` null/blank -> note uses `"Hệ thống"` without parenthesized reason.

---

### 2.6 `RecipeItemService` & `RecipeItemServiceImpl`
- **Interface**: `RecipeItemService` (5 methods)
- **Impl**: `RecipeItemServiceImpl` (5 public = 5 methods)
- **Dependencies**: `RecipeItemRepository`, `MenuItemRepository`, `IngredientRepository`, `MenuContextCacheService`, `RecipeItemMapper`.

#### Public Methods
1. **`getRecipe(Long menuItemId)` -> `RecipeResponse`**
   - **Purpose**: Fetch `MenuItem` and its `RecipeItem`s.
   - **Exceptions**: `ResourceNotFoundException`.
   - **Classification**: **`NOT_PRIORITY`** (simple read + mapper).

2. **`replaceRecipe(Long menuItemId, BatchUpsertRecipeRequest request)` -> `RecipeResponse`**
   - **Purpose**: Replace all BOM items for a `MenuItem`: reject duplicate ingredient IDs, verify all ingredients exist & are active, delete old items, save new items, and invalidate menu context Redis cache.
   - **Exceptions**: `ResourceNotFoundException`, `BusinessRuleException` (`DUPLICATE_RECIPE_ITEM`, `INACTIVE_INGREDIENT`).
   - **Branching**: Duplicate `Set<Long>` check loop; ingredient existence & active check loop.
   - **Business Rules**:
     - No duplicate ingredients; inactive ingredients forbidden; invalidates `MenuContextCacheService`.
     - **NEED CONFIRMATION**: Does `replaceRecipe` allow empty `request.getItems()` (wiping BOM, which breaks `createOrder`) or validate `quantityRequired > 0` in service?
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Scenarios**:
     - **N1**: Valid 2-item recipe -> deletes existing, saves 2 new `RecipeItem`s, calls `invalidateMenuContext()`, returns mapped response.
     - **A1**: `MenuItem` not found -> `ResourceNotFoundException`.
     - **A2**: Duplicate `ingredientId` in request -> `BusinessRuleException(DUPLICATE_RECIPE_ITEM)`, no deletes/saves/cache invalidation.
     - **A3**: Ingredient not found -> `ResourceNotFoundException`.
     - **A4**: Ingredient `isActive` false/null -> `BusinessRuleException(INACTIVE_INGREDIENT)`.
     - **E1**: Empty `request.getItems()` -> deletes existing recipe, saves empty list, invalidates cache (**NEED CONFIRMATION**).

3. **`addRecipeItem(Long menuItemId, UpsertRecipeItemRequest request)` -> `RecipeResponse`**
   - **Purpose**: Add single active ingredient to a menu item's recipe and invalidate cache.
   - **Exceptions**: `ResourceNotFoundException`, `BusinessRuleException` (`DUPLICATE_RECIPE_ITEM`, `INACTIVE_INGREDIENT`).
   - **Branching**: `existsByMenuItemIdAndIngredientId`; `ingredient.getIsActive()`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Scenarios**:
     - **N1**: Valid new active ingredient -> saves `RecipeItem`, invalidates cache, returns updated recipe.
     - **A1**: `MenuItem` or `Ingredient` not found -> `ResourceNotFoundException`.
     - **A2**: Ingredient already in recipe -> `BusinessRuleException(DUPLICATE_RECIPE_ITEM)`.
     - **A3**: Ingredient inactive -> `BusinessRuleException(INACTIVE_INGREDIENT)`.

4. **`updateRecipeItem(Long menuItemId, Long ingredientId, BigDecimal quantityRequired)` -> `RecipeResponse`**
   - **Purpose**: Update quantity of an existing recipe item (`> 0`) and invalidate cache.
   - **Exceptions**: `ResourceNotFoundException`, `BusinessRuleException` (`INVALID_QUANTITY`).
   - **Branching**: `quantityRequired == null || quantityRequired.compareTo(ZERO) <= 0`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Scenarios**:
     - **N1**: Positive `quantityRequired` (e.g. `0.250`) -> updates, invalidates cache.
     - **A1**: `MenuItem` or `RecipeItem` not found -> `ResourceNotFoundException`.
     - **B1**: `quantityRequired == null`, `0`, or `-0.001` -> `BusinessRuleException(INVALID_QUANTITY)`.
     - **B2**: Smallest positive `0.001` -> succeeds.

5. **`deleteRecipeItem(Long menuItemId, Long ingredientId)` -> `void`**
   - **Purpose**: Verify menu item & recipe item exist, delete recipe item, and invalidate cache.
   - **Exceptions**: `ResourceNotFoundException`.
   - **Branching**: `existsById(menuItemId)`; `existsByMenuItemIdAndIngredientId`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`** (small, validates 2-step existence + cache invalidation).
   - **Scenarios**:
     - **N1**: Both exist -> deletes and calls `invalidateMenuContext()`.
     - **A1**: `MenuItem` not found -> `ResourceNotFoundException`.
     - **A2**: `MenuItem` exists but `RecipeItem` missing -> `ResourceNotFoundException`.

---

### 2.7 `RefreshTokenService` & `RefreshTokenServiceImpl`
- **Interface**: `RefreshTokenService` (6 methods)
- **Impl**: `RefreshTokenServiceImpl` (6 public = 6 methods)
- **Dependencies**: `RefreshTokenRepository`, `TokenHashUtil` (static SHA-256).

#### Public Methods
1. **`createSession(User user, String rawToken, String deviceId, int expiryDays)` -> `RefreshToken`**
   - **Purpose**: Create session storing SHA-256 hash of `rawToken`; if `TABLE_ACCOUNT`, revoke all prior sessions for that user first.
   - **Exceptions**: None explicitly thrown.
   - **Branching**: `user.getRole() == UserRole.TABLE_ACCOUNT`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Scenarios**:
     - **N1**: Staff role (`OWNER`, `SERVICE_STAFF`, etc.) -> does NOT call `revokeAllByUserId`, hashes `rawToken` with SHA-256, sets `expiresAt = now + expiryDays`, saves.
     - **N2**: `TABLE_ACCOUNT` -> calls `revokeAllByUserId(user.id, now)` before saving new session.
     - **B1**: `expiryDays = 0` or negative -> creates `expiresAt <= now` (**NEED CONFIRMATION** if `expiryDays <= 0` should be rejected).

2. **`rotateSession(Long sessionId, String newRawToken, int expiryDays)` -> `RefreshToken`**
   - **Purpose**: Verify unrevoked session is not expired, update SHA-256 `tokenHash`, extend `expiresAt`. If expired, mark `revokedAt = now`, save, and throw `UnauthorizedException`.
   - **Exceptions**: `UnauthorizedException`.
   - **Branching**: `findByIdAndRevokedAtIsNull` missing; `session.getExpiresAt().isBefore(now)`.
   - **Business Rules**: Boundary: `expiresAt.isBefore(now)` (so `expiresAt == now` is NOT treated as expired here, unlike `findActiveSession` which uses `isAfter` — **NEED CONFIRMATION**).
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Scenarios**:
     - **N1**: Valid unrevoked unexpired session -> updates `tokenHash = sha256(newRawToken)` and extends `expiresAt`.
     - **A1**: Session not found or already revoked -> `UnauthorizedException`.
     - **A2**: Session expired (`expiresAt < now`) -> sets `revokedAt`, saves session, throws `UnauthorizedException("Session has expired")`.

3. **`revokeSession(Long sessionId)` -> `void`** — **Classification**: **`NOT_PRIORITY`** (1-line repository delegation).
4. **`revokeAllUserSessions(Long userId)` -> `void`** — **Classification**: **`NOT_PRIORITY`** (1-line repository delegation).

5. **`findActiveSession(Long sessionId)` -> `Optional<RefreshToken>`**
   - **Purpose**: Find unrevoked session whose `expiresAt.isAfter(LocalDateTime.now())`.
   - **Branching**: `Optional.filter` on `expiresAt.isAfter(now)`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Scenarios**:
     - **N1**: Unrevoked & `expiresAt > now` -> returns `Optional.of(session)`.
     - **B1**: `expiresAt <= now` -> returns `Optional.empty()`.
     - **E1**: Not found or revoked -> returns `Optional.empty()`.

6. **`findSessionByTokenHash(String tokenHash)` -> `Optional<RefreshToken>`** — **Classification**: **`NOT_PRIORITY`** (1-line pass-through).

---

### 2.8 `RestaurantSettingService` & `RestaurantSettingServiceImpl`
- **Interface**: `RestaurantSettingService` (3 methods)
- **Impl**: `RestaurantSettingServiceImpl` (3 public + 1 private = 4 methods)
- **Dependencies**: `RestaurantSettingRepository`, `RestaurantSettingMapper`.

#### Public & Private Methods
1. **`getSettings()` -> `RestaurantSettingResponse`**
   - **Purpose**: Fetch singleton setting or auto-create default row if none exists.
   - **Note**: Annotated `@Transactional(readOnly = true)` while `getOrCreateSingletonSetting()` calls `settingRepository.save(...)` on empty table (**NEED CONFIRMATION**: read-only TX risk in PostgreSQL).
   - **Classification**: **`UNIT_TEST_CANDIDATE`** (singleton auto-creation fallback).
   - **Scenarios**:
     - **N1**: Setting exists -> returns mapped response without calling `save`.
     - **E1**: No setting row exists -> saves default singleton (`menuPriceIncludesVat=true`, `"K80"`, etc.) and returns mapped response.

2. **`updateSettings(UpdateSettingRequest request)` -> `RestaurantSettingResponse`**
   - **Purpose**: Update singleton setting fields (partial non-null updates, blank printer names converted to `null`).
   - **Branching**: 10 `if (field != null)` checks; `billPrinterName` / `readyTicketPrinterName` `val.isEmpty() ? null : val`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Scenarios**:
     - **N1**: All fields provided -> trims strings, updates booleans & paper sizes, saves.
     - **N2**: Optional fields null -> preserves existing values on singleton.
     - **E1**: `billPrinterName = "   "` and `readyTicketPrinterName = ""` -> persisted as `null` (disables printer name).
     - **E2**: No singleton exists yet -> creates default first, applies updates, saves.

3. **`isMenuPriceIncludesVat()` -> `boolean`** — **Classification**: **`NOT_PRIORITY`** (1-line delegate to `getOrCreateSingletonSetting().getMenuPriceIncludesVat()`).
4. `getOrCreateSingletonSetting()` -> `RestaurantSetting` (private) — **Classification**: **`NOT_PRIORITY`** (covered by `getSettings` & `updateSettings`).

---

### 2.9 `ServiceSessionService` & `ServiceSessionServiceImpl`
- **Interface**: `ServiceSessionService` (7 methods)
- **Impl**: `ServiceSessionServiceImpl` (7 public = 7 methods)
- **Dependencies**: `ServiceSessionRepository`, `RestaurantTableRepository`, `TableTransferHistoryRepository`, `UserRepository`, `OrderRepository`, `StompEventPublisher`, `TableMapper`, `SessionCodeGenerator`, `SecurityUtils`.

#### Public Methods
1. **`openSession(Long tableId)` -> `ServiceSessionResponse`**
   - **Purpose**: Open an `ACTIVE` session on an active table (whose tablet account, if any, is also active), generate daily session code, save, and publish STOMP `SessionStatusChangedEvent` after commit.
   - **Exceptions**: `UnauthorizedException`, `ResourceNotFoundException`, `BusinessRuleException` (`TABLE_INACTIVE`, `TABLE_ACCOUNT_LOCKED`, `TABLE_NOT_ASSIGNED`, `SESSION_ALREADY_ACTIVE`).
   - **Branching**: Auth check; table existence; `table.isActive`; optional `userRepository.findByTableId` `isActive == false`; `TABLE_ACCOUNT` table assignment check; `existsByTableIdAndStatus(ACTIVE)`; user existence.
   - **Business Rules**:
     - **NEED CONFIRMATION**: Concurrent `openSession` relies on DB unique partial index (`DataIntegrityViolationException` is not caught/translated to `SESSION_ALREADY_ACTIVE`).
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Staff/Owner opens session on active free table -> generates code, saves `ACTIVE` session, publishes STOMP to `/topic/tables`.
     - **N2**: `TABLE_ACCOUNT` opens session on its assigned `tableId` -> succeeds.
     - **N3**: Table has no linked `TABLE_ACCOUNT` (`findByTableId` empty) -> succeeds.
     - **A1**: Unauthenticated -> `UnauthorizedException`.
     - **A2**: Table or principal user not found -> `ResourceNotFoundException`.
     - **A3**: Table `isActive` false/null -> `BusinessRuleException(TABLE_INACTIVE)`.
     - **A4**: Linked tablet user has `isActive == false` -> `BusinessRuleException(TABLE_ACCOUNT_LOCKED)`.
     - **A5**: `TABLE_ACCOUNT` with `tableId == null` or mismatched `tableId` -> `BusinessRuleException(TABLE_NOT_ASSIGNED)`.
     - **A6**: Table already has `ACTIVE` session -> `BusinessRuleException(SESSION_ALREADY_ACTIVE)`.

2. **`closeSession(Long sessionId)` -> `ServiceSessionResponse`**
   - **Purpose**: Close an `ACTIVE` session only if no non-`CANCELLED` orders exist, set `CLOSED` + `closedAt` + `closedBy`, and publish STOMP events to `/topic/tables` and `/topic/sessions/{id}/orders`.
   - **Exceptions**: `UnauthorizedException`, `ResourceNotFoundException`, `BusinessRuleException` (`SESSION_ALREADY_CLOSED`, `TABLE_NOT_ASSIGNED`, `SESSION_CANNOT_CLOSE_WITHOUT_BILL`).
   - **Branching**: Auth check; session exists; `status != ACTIVE`; `TABLE_ACCOUNT` table check; `existsByServiceSessionIdAndStatusNot(CANCELLED)`; user exists.
   - **Business Rules**:
     - **NEED CONFIRMATION**: Javadoc says `COMPLETED` or `CANCELLED` orders allow closing, whereas actual code uses `existsByServiceSessionIdAndStatusNot(sessionId, OrderStatus.CANCELLED)` (so `COMPLETED` orders also block manual `closeSession` and force billing).
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Staff closes `ACTIVE` session with 0 orders (or only `CANCELLED` orders) -> status `CLOSED`, `closedAt`/`closedBy` set, 2 STOMP events published.
     - **N2**: `TABLE_ACCOUNT` closes session on its assigned table -> succeeds.
     - **A1**: Unauthenticated -> `UnauthorizedException`; session or user not found -> `ResourceNotFoundException`.
     - **A2**: Session already `CLOSED` -> `BusinessRuleException(SESSION_ALREADY_CLOSED)`.
     - **A3**: `TABLE_ACCOUNT` wrong table or `principal.tableId == null` -> `BusinessRuleException(TABLE_NOT_ASSIGNED)`.
     - **A4**: Session has any `PENDING`/`COOKING`/`READY`/`COMPLETED` order -> `BusinessRuleException(SESSION_CANNOT_CLOSE_WITHOUT_BILL)`.

3. **`getSessionById(Long sessionId)` -> `ServiceSessionResponse`** — **Classification**: **`NOT_PRIORITY`** (simple `findByIdWithDetails` + mapper).

4. **`getSessions(Long tableId, ServiceSessionStatus status, String search, Pageable pageable)` -> `PageResponse<ServiceSessionResponse>`** — **Classification**: **`NOT_PRIORITY`** (delegates with `null, null`).

5. **`getSessions(Long tableId, ServiceSessionStatus status, String search, LocalDate fromDate, LocalDate toDate, Pageable pageable)` -> `PageResponse<ServiceSessionResponse>`**
   - **Purpose**: Filtered paginated sessions with date range validation and search trimming.
   - **Exceptions**: `ValidationException` (`INVALID_DATE_RANGE`).
   - **Branching**: `fromDate > toDate`; `search` blank trim; `fromDate`/`toDate` null defaults.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Valid date range and `"  S-2026  "` search -> trims search, passes `fromDate.atStartOfDay()` and `toDate.plusDays(1).atStartOfDay()`.
     - **N2**: Null dates and blank search `"   "` -> passes `null` search, `1970-01-01T00:00`, `2999-12-31T00:00`.
     - **A1**: `fromDate > toDate` -> `ValidationException(INVALID_DATE_RANGE)`.
     - **B1**: `fromDate == toDate` -> valid.

6. **`transferTable(Long sessionId, TransferTableRequest request)` -> `ServiceSessionResponse`**
   - **Purpose**: Move an `ACTIVE` session from `fromTable` to another active, unlocked-tablet, unoccupied `toTable`, record `TableTransferHistory`, and publish `TableTransferEvent`.
   - **Exceptions**: `UnauthorizedException`, `ResourceNotFoundException`, `BusinessRuleException` (`SESSION_NOT_ACTIVE`, `TRANSFER_SAME_TABLE`, `TARGET_TABLE_INACTIVE`, `TARGET_TABLE_ACCOUNT_LOCKED`, `TARGET_TABLE_OCCUPIED`).
   - **Branching**: Auth check; session exists; `ACTIVE` check; same-table check; target table exists; target `isActive`; optional target tablet `isActive == false`; target `existsByTableIdAndStatus(ACTIVE)`; actor user exists.
   - **Business Rules**:
     - **NEED CONFIRMATION**: Does `transferTable` need a role check against `TABLE_ACCOUNT` inside the service (like `openSession`/`closeSession`), or is controller `@PreAuthorize` solely relied upon?
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: `ACTIVE` session transferred to valid active empty target table (with active or absent tablet account) -> saves `TableTransferHistory`, updates `session.table`, publishes `TableTransferEvent` to `/topic/tables`.
     - **A1**: Unauthenticated -> `UnauthorizedException`.
     - **A2**: Session, target table, or user not found -> `ResourceNotFoundException`.
     - **A3**: Session `CLOSED` -> `BusinessRuleException(SESSION_NOT_ACTIVE)`.
     - **A4**: `toTableId.equals(fromTable.id)` -> `BusinessRuleException(TRANSFER_SAME_TABLE)`.
     - **A5**: Target table `isActive` false/null -> `BusinessRuleException(TARGET_TABLE_INACTIVE)`.
     - **A6**: Target table's `TABLE_ACCOUNT` has `isActive == false` -> `BusinessRuleException(TARGET_TABLE_ACCOUNT_LOCKED)`.
     - **A7**: Target table already has `ACTIVE` session -> `BusinessRuleException(TARGET_TABLE_OCCUPIED)`.

7. **`getTransferHistory(Long sessionId, Pageable pageable)` -> `PageResponse<TableTransferHistoryResponse>`**
   - **Purpose**: Fetch paged transfer history after verifying session exists.
   - **Exceptions**: `ResourceNotFoundException`.
   - **Classification**: **`NOT_PRIORITY`** (simple existence check + paged query + mapper).

---

### 2.10 `SessionCodeGenerator` (Standalone `@Component` in `com.roms.service`)
- **Dependencies**: `JdbcTemplate`.

1. **`nextSessionCode()` -> `String`**
   - **Purpose**: Generate atomic daily code `S-YYYYMMDD-XXXX` via PostgreSQL `INSERT ... ON CONFLICT DO UPDATE ... RETURNING last_value` on `daily_sequences`.
   - **Exceptions**: Propagates `DataAccessException` if DB fails.
   - **Branching**: `seq != null ? seq : 1L`.
   - **Classification**: **`INTEGRATION_TEST_CANDIDATE`** (relies on PostgreSQL-specific `ON CONFLICT ... RETURNING` SQL via `JdbcTemplate`; unit test with mocked `JdbcTemplate` only tests formatting `String.format("S-%s-%04d", ...)` and null fallback).

---

### 2.11 `StockMovementService` & `StockMovementServiceImpl`
- **Interface**: `StockMovementService` (4 methods)
- **Impl**: `StockMovementServiceImpl` (4 public = 4 methods)
- **Dependencies**: `StockMovementRepository`, `StockMovementMapper`.

#### Public Methods
1. **`recordInventoryAdjustment(Ingredient, BigDecimal, InventoryCheckItem, String)` -> `StockMovement`**
   - **Purpose**: Persist `INVENTORY_ADJUSTMENT` movement using `ingredient.getCurrentStock()` as `balanceAfter`.
   - **Classification**: **`NOT_PRIORITY`** (pure builder + `save`; no branching or validation).

2. **`recordPurchase(Ingredient, BigDecimal, PurchaseItem, String)` -> `StockMovement`**
   - **Purpose**: Persist `PURCHASE` movement using `ingredient.getCurrentStock()` as `balanceAfter`.
   - **Classification**: **`NOT_PRIORITY`** (pure builder + `save`; no branching or validation).

3. **`recordOrderConsumption(Ingredient, BigDecimal, OrderItem, String)` -> `StockMovement`**
   - **Purpose**: Persist `ORDER_CONSUMPTION` movement using `ingredient.getCurrentStock()` as `balanceAfter`.
   - **Classification**: **`NOT_PRIORITY`** (pure builder + `save`; no branching or validation).

4. **`getMovements(Long ingredientId, StockMovementType movementType, Pageable pageable)` -> `Page<StockMovementResponse>`**
   - **Purpose**: Paginated stock movements filtered by optional `ingredientId` and/or `movementType`.
   - **Branching**: 4-way `if/else if` on `ingredientId != null` and `movementType != null`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`** (4-branch query router).
   - **Test Scenarios**:
     - **N1**: Both provided -> `findByIngredientIdAndMovementType`.
     - **N2**: Only `ingredientId` -> `findByIngredientId`.
     - **N3**: Only `movementType` -> `findByMovementType`.
     - **N4**: Both null -> `findAll`.

---

### 2.12 `TableService` & `TableServiceImpl`
- **Interface**: `TableService` (6 methods)
- **Impl**: `TableServiceImpl` (6 public = 6 methods)
- **Dependencies**: `RestaurantTableRepository`, `AreaRepository`, `ServiceSessionRepository`, `TableMapper`.

#### Public Methods
1. **`getTables(Boolean isActive, Long areaId, String search, Pageable pageable)` -> `PageResponse<TableResponse>`**
   - **Purpose**: Paged tables with search trimming and per-table active session lookup for realtime status.
   - **Branching**: `search` blank trim; lambda fetching active session per table.
   - **Classification**: **`UNIT_TEST_CANDIDATE`** (search normalization + active session enrichment).
   - **Test Scenarios**:
     - **N1**: Returns page where occupied table receives `activeSession` and empty table receives `null`.
     - **E1**: `search = "   "` -> passes `null`; `search = " T01 "` -> passes `"T01"`.

2. **`getTableById(Long id)` -> `TableResponse`**
   - **Purpose**: Fetch table with area and optional active session.
   - **Exceptions**: `ResourceNotFoundException`.
   - **Classification**: **`NOT_PRIORITY`** (2-query lookup + mapper).

3. **`createTable(CreateTableRequest request)` -> `TableResponse`**
   - **Purpose**: Lock `Area`, verify `area.isActive`, check unique trimmed `tableCode`, create active `RestaurantTable`.
   - **Exceptions**: `ResourceNotFoundException`, `BusinessRuleException` (`AREA_INACTIVE`, `DUPLICATE_TABLE_CODE`).
   - **Branching**: Area exists; `area.isActive`; `existsByTableCode(tableCode)`.
   - **Business Rules**: **NEED CONFIRMATION**: `existsByTableCode` is case-sensitive (`"t01"` vs `"T01"`); confirm if intentional vs case-insensitive.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Active area and unique `tableCode` (`" T-01 "`) -> trims code, sets `isActive=true`, saves, maps with `null` active session.
     - **A1**: Area not found -> `ResourceNotFoundException`.
     - **A2**: Area `isActive` false/null -> `BusinessRuleException(AREA_INACTIVE)`.
     - **A3**: Duplicate `tableCode` -> `BusinessRuleException(DUPLICATE_TABLE_CODE)`.

4. **`updateTable(Long id, UpdateTableRequest request)` -> `TableResponse`**
   - **Purpose**: Lock target `Area`, load table, reject moving into an inactive area (while allowing edits within the same inactive area), check `tableCode` uniqueness if changed, update and return with realtime status.
   - **Exceptions**: `ResourceNotFoundException`, `BusinessRuleException` (`AREA_INACTIVE`, `DUPLICATE_TABLE_CODE`).
   - **Branching**: `isChangingArea` (`table.getArea() == null || !targetArea.id.equals(table.area.id)`); `isChangingArea && !isActive`; `!newTableCode.equals(table.tableCode) && existsByTableCode`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Change code, capacity, and move to another active area -> succeeds, queries active session for response.
     - **N2**: Keep same `tableCode` (with surrounding spaces) -> skips `existsByTableCode` check.
     - **N3**: Keep same inactive area (`isChangingArea == false`) -> allowed.
     - **A1**: Target area or table not found -> `ResourceNotFoundException`.
     - **A2**: Changing to inactive target area (or `table.getArea() == null` and target area inactive) -> `BusinessRuleException(AREA_INACTIVE)`.
     - **A3**: Changing to a `tableCode` already used by another table -> `BusinessRuleException(DUPLICATE_TABLE_CODE)`.

5. **`updateTableStatus(Long id, UpdateTableStatusRequest request)` -> `TableResponse`**
   - **Purpose**: Activate/deactivate table; prevent deactivating a table with an `ACTIVE` session.
   - **Exceptions**: `ResourceNotFoundException`, `BusinessRuleException` (`TABLE_HAS_ACTIVE_SESSION`).
   - **Branching**: `Boolean.FALSE.equals(request.getIsActive())` -> `hasActiveSession`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Deactivate table with no active session -> `isActive = false`, saved.
     - **N2**: Activate table (`isActive = true`) -> skips active-session check, sets `isActive = true`.
     - **A1**: Table not found -> `ResourceNotFoundException`.
     - **A2**: Deactivate table with `ACTIVE` session -> `BusinessRuleException(TABLE_HAS_ACTIVE_SESSION)`.
     - **E1**: `request.getIsActive() == null` -> does not throw `TABLE_HAS_ACTIVE_SESSION`, sets `isActive = null` (**NEED CONFIRMATION** if null should be rejected).

6. **`getDistinctAreas()` -> `List<String>`** — **Classification**: **`NOT_PRIORITY`** (1-line repository delegation).

---

### 2.13 `TaxCategoryService` & `TaxCategoryServiceImpl`
- **Interface**: `TaxCategoryService` (4 methods)
- **Impl**: `TaxCategoryServiceImpl` (4 public + 1 private = 5 methods)
- **Dependencies**: `TaxCategoryRepository`, `TaxCategoryMapper`.

#### Public & Private Methods
1. **`getAllTaxCategories()` -> `List<TaxCategoryResponse>`** — **Classification**: **`NOT_PRIORITY`** (simple query + stream map).
2. **`getTaxCategory(Long id)` -> `TaxCategoryResponse`** — **Classification**: **`NOT_PRIORITY`** (simple `findById` + `orElseThrow` + map).

3. **`createTaxCategory(TaxCategoryRequest request)` -> `TaxCategoryResponse`**
   - **Purpose**: Normalize rate to scale 2 (`HALF_UP`), check duplicate rate, save new `TaxCategory`.
   - **Exceptions**: `BusinessRuleException` (`INVALID_TAX_RATE`, `TAX_RATE_ALREADY_EXISTS`).
   - **Branching**: `normalizeRate` (null, `< 0`); `existsByRate`.
   - **Business Rules**: **NEED CONFIRMATION**: Is there an upper bound (e.g., `100%`) on tax rate?
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Rate `8` or `8.555` -> normalized to `8.00` / `8.56` (`HALF_UP`), saved.
     - **A1**: `rate == null` or `rate < 0` -> `BusinessRuleException(INVALID_TAX_RATE)`.
     - **A2**: Normalized rate already exists (e.g. `8` when `8.00` exists) -> `BusinessRuleException(TAX_RATE_ALREADY_EXISTS)`.
     - **B1**: `rate = 0` (`0.00`) -> allowed; `rate = 8.554` -> `8.55` vs `8.555` -> `8.56`.

4. **`findOrCreateByRate(BigDecimal rate)` -> `TaxCategory`**
   - **Purpose**: Normalize rate, return existing `TaxCategory` or auto-create via `saveAndFlush`; on concurrent `DataIntegrityViolationException`, re-fetch by rate.
   - **Exceptions**: `BusinessRuleException` (`INVALID_TAX_RATE`, `TAX_CATEGORY_CREATION_FAILED`).
   - **Branching**: `normalizeRate`; `findByRate` `orElseGet`; `try/catch DataIntegrityViolationException` -> `findByRate` `orElseThrow`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`** (unit tests for normalization & catch/re-fetch logic) + **`INTEGRATION_TEST_CANDIDATE`** (note: in real Hibernate TX without `REQUIRES_NEW`, `DataIntegrityViolationException` can mark the session rollback-only).
   - **Test Scenarios**:
     - **N1**: Rate exists (`10` -> `10.00`) -> returns existing without `saveAndFlush`.
     - **N2**: Rate absent -> `saveAndFlush` creates and returns `TaxCategory`.
     - **A1**: `rate == null` or `< 0` -> `BusinessRuleException(INVALID_TAX_RATE)`.
     - **E1**: Concurrent insert throws `DataIntegrityViolationException` and re-fetch succeeds -> returns concurrently created entity.
     - **E2**: Concurrent insert throws `DataIntegrityViolationException` and re-fetch returns empty -> `BusinessRuleException(TAX_CATEGORY_CREATION_FAILED)`.

5. `normalizeRate(BigDecimal rate)` -> `BigDecimal` (private) — **Classification**: **`NOT_PRIORITY`** (covered via `createTaxCategory` & `findOrCreateByRate`).

---

### 2.14 `UserService` & `UserServiceImpl`
- **Interface**: `UserService` (9 methods)
- **Impl**: `UserServiceImpl` (9 public + 1 private = 10 methods)
- **Dependencies**: `UserRepository`, `RestaurantTableRepository`, `ServiceSessionRepository`, `RefreshTokenService`, `PasswordEncoder`, `UserMapper`, `SecurityUtils`.

#### Public & Private Methods
1. **`getUsers(UserRole role, Boolean isActive, String search, Pageable pageable)` -> `PageResponse<UserResponse>`**
   - **Purpose**: Paginated filtered users with search trimming.
   - **Classification**: **`UNIT_TEST_CANDIDATE`** (trivial, only tests search trim `null` vs trimmed).
   - **Scenarios**: **N1**: `search="  john "` -> `"john"`; **E1**: `search="   "` -> `null`.

2. **`getUserById(Long id)` -> `UserResponse`** — **Classification**: **`NOT_PRIORITY`** (simple `findById` + `orElseThrow` + mapper).

3. **`createUser(CreateUserRequest request)` -> `UserResponse`**
   - **Purpose**: Create user with unique `username` & normalized `email`, enforce `TABLE_ACCOUNT` <-> active unassigned table binding (staff roles must have `tableId == null`), BCrypt encode password.
   - **Exceptions**: `BusinessRuleException` (`DUPLICATE_USERNAME`, `DUPLICATE_EMAIL`, `TABLE_ID_REQUIRED`, `TABLE_INACTIVE`, `TABLE_ALREADY_ASSIGNED`, `INVALID_TABLE_ASSIGNMENT`), `ResourceNotFoundException`.
   - **Branching**: `existsByUsername`; `email != null && existsByEmail`; `role == TABLE_ACCOUNT` (`tableId == null`, table exists, `table.isActive`, `findByTableId` present) vs staff (`tableId != null`).
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Create staff (`SERVICE_STAFF`/`OWNER`/`KITCHEN_STAFF`/`INVENTORY_STAFF`) with `tableId=null` and email `" Admin@Roms.VN "` -> normalizes email lowercase, encodes password, `isActive=true`.
     - **N2**: Create `TABLE_ACCOUNT` with active unassigned `tableId` and `email = "   "` -> `email=null`, links table.
     - **A1**: Duplicate username -> `DUPLICATE_USERNAME`; duplicate normalized email -> `DUPLICATE_EMAIL`.
     - **A2**: `TABLE_ACCOUNT` with `tableId == null` -> `TABLE_ID_REQUIRED`.
     - **A3**: `TABLE_ACCOUNT` with non-existent table -> `ResourceNotFoundException`.
     - **A4**: `TABLE_ACCOUNT` with inactive table -> `TABLE_INACTIVE`.
     - **A5**: `TABLE_ACCOUNT` with table already linked to another user -> `TABLE_ALREADY_ASSIGNED`.
     - **A6**: Staff role with non-null `tableId` -> `INVALID_TABLE_ASSIGNMENT`.

4. **`updateUser(Long id, UpdateUserRequest request)` -> `UserResponse`**
   - **Purpose**: Update user's `fullName`, `email` (checking uniqueness on change), `role`, `table` (checking not linked to *another* user), and optionally `password` (revoking all sessions if changed).
   - **Exceptions**: `ResourceNotFoundException`, `BusinessRuleException` (`DUPLICATE_EMAIL`, `TABLE_ID_REQUIRED`, `TABLE_ALREADY_ASSIGNED`, `INVALID_TABLE_ASSIGNMENT`).
   - **Branching**: User exists; email changed & `existsByEmail`; `role == TABLE_ACCOUNT` (`tableId == null`, table exists, `findByTableId` filtered by `!existing.id.equals(user.id)`) vs `tableId != null`; `password` non-blank.
   - **Business Rules**:
     - **NEED CONFIRMATION**: Unlike `createUser`, `updateUser` does NOT check `table.getIsActive()` when linking a `TABLE_ACCOUNT` to a table.
     - **NEED CONFIRMATION**: Should changing `role` or `table` also revoke active refresh token sessions (currently only password change revokes sessions)?
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Update `fullName`, change `email`, keep same role/table, blank/null password -> saves without revoking sessions.
     - **N2**: Update with new non-blank password `" newpass "` -> trims & encodes password, calls `revokeAllUserSessions(id)`.
     - **N3**: `TABLE_ACCOUNT` keeping its own currently assigned `tableId` -> `filter` excludes self, succeeds.
     - **A1**: User or table not found -> `ResourceNotFoundException`.
     - **A2**: New email belongs to another user -> `DUPLICATE_EMAIL`.
     - **A3**: `TABLE_ACCOUNT` with `tableId == null` -> `TABLE_ID_REQUIRED`; table linked to another user -> `TABLE_ALREADY_ASSIGNED`.
     - **A4**: Staff role with `tableId != null` -> `INVALID_TABLE_ASSIGNMENT`.
     - **E1**: Same email differing only in case (`"A@B.COM"` vs `"a@b.com"`) -> `equalsIgnoreCase` skips `existsByEmail`.
     - **E2**: `request.password` is `"   "` (whitespace only) -> treated as no password change.

5. **`updateUserStatus(Long id, UpdateUserStatusRequest request)` -> `UserResponse`**
   - **Purpose**: Activate/deactivate user (pessimistic lock); block self-deactivation and deactivation of `TABLE_ACCOUNT` with an `ACTIVE` session; revoke all sessions when deactivated.
   - **Exceptions**: `ResourceNotFoundException`, `BusinessRuleException` (`CANNOT_DEACTIVATE_SELF`, `TABLE_HAS_ACTIVE_SESSION`).
   - **Branching**: `id.equals(currentUserId) && FALSE.equals(isActive)`; `role == TABLE_ACCOUNT && FALSE.equals(isActive) && table != null` -> `existsByTableIdAndStatus(ACTIVE)`; `FALSE.equals(isActive)` -> `revokeAllUserSessions`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Deactivate another user (or `TABLE_ACCOUNT` without active session) -> `isActive=false`, `revokeAllUserSessions(id)` called.
     - **N2**: Activate user (`isActive=true`) -> skips self/session checks and does not revoke sessions.
     - **A1**: User not found -> `ResourceNotFoundException`.
     - **A2**: Self-deactivation (`id.equals(currentUserId)` and `isActive=false`) -> `BusinessRuleException(CANNOT_DEACTIVATE_SELF)`.
     - **A3**: Deactivate `TABLE_ACCOUNT` whose table has `ACTIVE` session -> `BusinessRuleException(TABLE_HAS_ACTIVE_SESSION)`.
     - **E1**: Self-activation (`id.equals(currentUserId)` and `isActive=true`) -> allowed.
     - **E2**: `TABLE_ACCOUNT` with `user.getTable() == null` when deactivating -> skips session check, succeeds.
     - **E3**: `SecurityUtils.getCurrentUserId()` empty (`currentUserId == null`) -> `id.equals(null)` is false, proceeds.

6. **`deleteUser(Long id)` -> `void`**
   - **Purpose**: Soft-delete user (`isDeleted=true`, `isActive=false`) after blocking self-deletion and `TABLE_ACCOUNT` with `ACTIVE` session, then revoke all sessions.
   - **Exceptions**: `ResourceNotFoundException`, `BusinessRuleException` (`CANNOT_DELETE_SELF`, `TABLE_HAS_ACTIVE_SESSION`).
   - **Branching**: `id.equals(currentUserId)`; `role == TABLE_ACCOUNT && table != null` -> `existsByTableIdAndStatus(ACTIVE)`.
   - **Business Rules**: **NEED CONFIRMATION**: Soft-deleting a `TABLE_ACCOUNT` does not clear `user.setTable(null)` — confirm whether DB unique constraint on `table_id` is partial (`WHERE is_deleted = false`) or if `table` should be unlinked on delete.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Delete other staff user (or `TABLE_ACCOUNT` with no active session) -> `isDeleted=true`, `isActive=false`, saved, `revokeAllUserSessions(id)`.
     - **A1**: User not found -> `ResourceNotFoundException`.
     - **A2**: Self-delete -> `BusinessRuleException(CANNOT_DELETE_SELF)`.
     - **A3**: Delete `TABLE_ACCOUNT` with `ACTIVE` session -> `BusinessRuleException(TABLE_HAS_ACTIVE_SESSION)`.
     - **E1**: `TABLE_ACCOUNT` with `table == null` -> skips session check, deletes.

7. **`getCurrentUserProfile()` -> `UserResponse`** — **Classification**: **`NOT_PRIORITY`** (auth ID lookup + `findById` + mapper).

8. **`updateCurrentUserProfile(UpdateProfileRequest request)` -> `UserResponse`**
   - **Purpose**: Update authenticated user's `fullName` and normalized `email` (checking uniqueness on change).
   - **Exceptions**: `UnauthorizedException`, `ResourceNotFoundException`, `BusinessRuleException` (`DUPLICATE_EMAIL`).
   - **Branching**: Auth check; user exists; `email != null && !email.equalsIgnoreCase(user.email) && existsByEmail`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Update name & new unique email -> trims name, lowercases email, saves.
     - **N2**: Clear email (`null` or `"  "`) -> sets `email=null` without checking `existsByEmail`.
     - **A1**: Unauthenticated -> `UnauthorizedException`; user missing -> `ResourceNotFoundException`.
     - **A2**: Email changed to an already-used email -> `BusinessRuleException(DUPLICATE_EMAIL)`.
     - **E1**: Email unchanged (case-insensitive) -> skips `existsByEmail`.

9. **`changePassword(ChangePasswordRequest request)` -> `void`**
   - **Purpose**: Verify current password, reject identical new password, encode & save new password, revoke all user sessions.
   - **Exceptions**: `UnauthorizedException`, `ResourceNotFoundException`, `BusinessRuleException` (`INVALID_CURRENT_PASSWORD`, `PASSWORD_UNCHANGED`).
   - **Branching**: Auth check; user exists; `!matches(currentPassword)`; `matches(newPassword)`.
   - **Classification**: **`UNIT_TEST_CANDIDATE`**
   - **Test Scenarios**:
     - **N1**: Correct `currentPassword`, distinct `newPassword` -> encodes `newPassword`, saves user, calls `revokeAllUserSessions(currentUserId)`.
     - **A1**: Unauthenticated -> `UnauthorizedException`; user missing -> `ResourceNotFoundException`.
     - **A2**: Wrong `currentPassword` -> `BusinessRuleException(INVALID_CURRENT_PASSWORD)`.
     - **A3**: `newPassword` matches existing `passwordHash` -> `BusinessRuleException(PASSWORD_UNCHANGED)`.

10. `normalizeEmail(String rawEmail)` -> `String` (private) — **Classification**: **`NOT_PRIORITY`** (covered via `createUser`, `updateUser`, `updateCurrentUserProfile`).

---

## 3. Consolidated `NEED CONFIRMATION` Items

1. **`OrderServiceImpl.createOrder`**: Default `taxRate` fallback `8.00` when `menuItem.taxCategory` is null, and whether duplicate `menuItemId` lines in one order are intentionally supported.
2. **`OrderServiceImpl.cancelOrder` / `cancelOrderItem`**: Can a `PENDING` order ever contain `COOKING`/`READY` items (if so, should `cancelOrder` block instead of skipping them)? Should `cancelOrderItem` verify parent order is `PENDING` and session is `ACTIVE`?
3. **`OrderServiceImpl.returnSessionDirectSaleItems`**: Decreasing `returnedQuantity` (`delta < 0`) deducts ingredient stock without checking `newBalance < 0` — confirm if insufficient-stock rejection is needed. Also confirm if `billRepository.existsByServiceSessionId` assumes bills are never soft-deleted/voided.
4. **`OtpRedisServiceImpl.storeOtp` & `RefreshTokenServiceImpl.createSession`**: Null/blank email in `OtpRedisServiceImpl` maps to `otp::hash`; `expiryDays <= 0` in `RefreshTokenServiceImpl` creates already-expired tokens.
5. **`PrinterServiceImpl.drawItemRow`**: Formats prices via `price.longValue() / 1000 + "k"`, truncating sub-1,000 VND amounts.
6. **`PromotionServiceImpl.createPromotion` / `updatePromotion`**: No `<= 0` check on `discountValue` in service; editing used/expired promotions is unrestricted.
7. **`PurchaseServiceImpl.getPurchases` & `correctPurchaseItem`**: `getPurchases` does not reject `fromDate > toDate`; `correctPurchaseItem` has no inactive-ingredient or time-window restriction; `createPurchase` allows empty items / duplicate `ingredientId` lines.
8. **`RecipeItemServiceImpl.replaceRecipe` & `addRecipeItem`**: `replaceRecipe` allows wiping all items (`[]`, making the dish unorderable); `replaceRecipe`/`addRecipeItem` do not enforce `quantityRequired > 0` in service (unlike `updateRecipeItem`).
9. **`RefreshTokenServiceImpl.rotateSession` vs `findActiveSession`**: Boundary `expiresAt == now` is valid in `rotateSession` (`isBefore`) but expired in `findActiveSession` (`isAfter`).
10. **`RestaurantSettingServiceImpl.getSettings` / `isMenuPriceIncludesVat`**: Marked `@Transactional(readOnly = true)` yet calls `settingRepository.save(...)` if table is empty.
11. **`ServiceSessionServiceImpl.closeSession` & `transferTable`**: `closeSession` Javadoc says `COMPLETED` orders allow closing, but code rejects any non-`CANCELLED` order (`SESSION_CANNOT_CLOSE_WITHOUT_BILL`); `transferTable` has no in-service `TABLE_ACCOUNT` role check.
12. **`TableServiceImpl.createTable` & `updateTableStatus`**: `existsByTableCode` is case-sensitive; `updateTableStatus` with `isActive == null` sets null without rejection.
13. **`TaxCategoryServiceImpl.createTaxCategory` / `findOrCreateByRate`**: No upper bound (e.g. `> 100%`) check on `rate`.
14. **`UserServiceImpl.updateUser` & `deleteUser`**: `updateUser` does not check `table.getIsActive()` when assigning a `TABLE_ACCOUNT`, nor revoke sessions on role/table changes; `deleteUser` does not clear `user.setTable(null)` on soft-delete.


---

Correction to the Classification Summary counts in the previous report so they reconcile 1:1 with the per-method classifications (total 108 concrete methods):

- **`UNIT_TEST_CANDIDATE`**: **53** (Order: 9, OtpRedis: 5, Printer: 1, Promotion: 8, Purchase: 3, RecipeItem: 4, RefreshToken: 3, RestaurantSetting: 2, ServiceSession: 4, StockMovement: 1, Table: 4, TaxCategory: 2, User: 7)
- **`INTEGRATION_TEST_CANDIDATE`**: **6** (Printer: 5 [`getInstalledPrinters`, `printBill`, `printProforma`, `printKitchenReadyTicket`, `executePrintJob`], SessionCodeGenerator: 1 [`nextSessionCode`]; note `TaxCategoryServiceImpl.findOrCreateByRate` is counted in `UNIT_TEST_CANDIDATE` above and also benefits from an integration test for `DataIntegrityViolationException` rollback behavior)
- **`NOT_PRIORITY`**: **49** (Order: 6, OtpRedis: 7, Printer: 12, Promotion: 3, Purchase: 1, RecipeItem: 1, RefreshToken: 3, RestaurantSetting: 2, ServiceSession: 3, StockMovement: 3, Table: 2, TaxCategory: 3, User: 3)
- **Total**: 53 + 6 + 49 = **108** concrete methods.
