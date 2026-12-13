# ROMS Backend — Unit Test Execution Report

> **Command Executed:** `.\mvnw.cmd test -Dtest="com.roms.unit.*UnitTest"` (in `roms-backend`)
> **Environment:** Java 21, Maven Surefire 3.5.6, JUnit 5 + Mockito + AssertJ (No real DB, no Redis, no Spring Context)
> **Execution Time:** `8.887 s` (31 test classes sum)
> **Constraints Respected:** Production code untouched (`src/main/java/**`); Expected Results untouched.

## 1. Overall Execution Summary

| Metric | Count |
|---|---:|
| **Total Executed Unit Tests** | **284** |
| **Passed** | **284** (100.00%) |
| **Failed** | **0** |
| **Error** | **0** |
| **Skipped** | **0** |
| **Untested (Integration / Concurrency in Excel)** | **3** (`TC-F017-06`, `TC-F025-05`, `TC-F036-06`) |

## 2. Results by Test Class (31 Classes)

| Test Class | Total | Passed | Failed | Error | Skipped | Time (s) |
|---|---:|---:|---:|---:|---:|---:|
| `AiAssistantServiceImplUnitTest` | 5 | 5 | 0 | 0 | 0 | 2.329 |
| `AreaServiceImplUnitTest` | 5 | 5 | 0 | 0 | 0 | 0.218 |
| `AuthServiceImplUnitTest` | 30 | 30 | 0 | 0 | 0 | 0.581 |
| `BillServiceImplUnitTest` | 10 | 10 | 0 | 0 | 0 | 0.542 |
| `CatalogDeletionServiceImplUnitTest` | 4 | 4 | 0 | 0 | 0 | 0.175 |
| `DashboardServiceImplUnitTest` | 5 | 5 | 0 | 0 | 0 | 0.197 |
| `ExpenseServiceImplUnitTest` | 3 | 3 | 0 | 0 | 0 | 0.029 |
| `GlobalExceptionHandlerUnitTest` | 4 | 4 | 0 | 0 | 0 | 0.188 |
| `IngredientExcelServiceImplUnitTest` | 5 | 5 | 0 | 0 | 0 | 1.134 |
| `IngredientServiceImplUnitTest` | 7 | 7 | 0 | 0 | 0 | 0.331 |
| `InventoryCheckServiceImplUnitTest` | 4 | 4 | 0 | 0 | 0 | 0.169 |
| `JwtAuthenticationFilterUnitTest` | 5 | 5 | 0 | 0 | 0 | 0.114 |
| `JwtTokenProviderUnitTest` | 4 | 4 | 0 | 0 | 0 | 0.366 |
| `KitchenServiceImplUnitTest` | 12 | 12 | 0 | 0 | 0 | 0.138 |
| `MapperStatusHelpersUnitTest` | 4 | 4 | 0 | 0 | 0 | 0.007 |
| `MenuAvailabilityServiceImplUnitTest` | 14 | 14 | 0 | 0 | 0 | 0.089 |
| `MenuExcelServiceImplUnitTest` | 6 | 6 | 0 | 0 | 0 | 0.319 |
| `MenuItemImageServiceImplUnitTest` | 4 | 4 | 0 | 0 | 0 | 0.052 |
| `MenuItemServiceImplUnitTest` | 17 | 17 | 0 | 0 | 0 | 0.244 |
| `OrderServiceImplUnitTest` | 30 | 30 | 0 | 0 | 0 | 0.340 |
| `OtpRedisServiceImplUnitTest` | 4 | 4 | 0 | 0 | 0 | 0.229 |
| `PromotionServiceImplUnitTest` | 12 | 12 | 0 | 0 | 0 | 0.200 |
| `PurchaseServiceImplUnitTest` | 12 | 12 | 0 | 0 | 0 | 0.151 |
| `RecipeItemServiceImplUnitTest` | 5 | 5 | 0 | 0 | 0 | 0.025 |
| `RefreshTokenServiceImplUnitTest` | 4 | 4 | 0 | 0 | 0 | 0.015 |
| `ServiceSessionServiceImplUnitTest` | 15 | 15 | 0 | 0 | 0 | 0.133 |
| `StompDestinationsUnitTest` | 4 | 4 | 0 | 0 | 0 | 0.004 |
| `TableServiceImplUnitTest` | 14 | 14 | 0 | 0 | 0 | 0.051 |
| `TaxCategoryServiceImplUnitTest` | 5 | 5 | 0 | 0 | 0 | 0.043 |
| `UserServiceImplUnitTest` | 26 | 26 | 0 | 0 | 0 | 0.174 |
| `WebSocketAuthChannelInterceptorUnitTest` | 5 | 5 | 0 | 0 | 0 | 0.300 |
| **TOTAL** | **284** | **284** | **0** | **0** | **0** | **8.887** |

## 3. Full Test Case Traceability (`UTCID` -> `TC-Fxxx-xx`)

| TC ID | Function Code | Type | Scenario | Status | Test Method | Time (s) |
|---|---|---|---|---|---|---:|
| `TC-F001-01` | `UT-F001` | N | Active staff user with valid password | **PASSED** | `AuthServiceImplUnitTest.login_ActiveStaff_ReturnsStaffTtlAndTokens` | 0.006 |
| `TC-F001-02` | `UT-F001` | N | Active TABLE_ACCOUNT user with valid password | **PASSED** | `AuthServiceImplUnitTest.login_ActiveTableAccount_UsesTabletTtl` | 0.347 |
| `TC-F001-03` | `UT-F001` | A | Username does not exist | **PASSED** | `AuthServiceImplUnitTest.login_UnknownUsername_ThrowsUnauthorized` | 0.006 |
| `TC-F001-04` | `UT-F001` | A | Password mismatch | **PASSED** | `AuthServiceImplUnitTest.login_WrongPassword_ThrowsUnauthorized` | 0.009 |
| `TC-F001-05` | `UT-F001` | A | Inactive user account | **PASSED** | `AuthServiceImplUnitTest.login_InactiveUser_ThrowsUnauthorized` | 0.004 |
| `TC-F001-06` | `UT-F001` | B | Null deviceId passed on login | **PASSED** | `AuthServiceImplUnitTest.login_NullDeviceId_Succeeds` | 0.007 |
| `TC-F002-01` | `UT-F002` | N | Valid active staff refresh token with whitespace | **PASSED** | `AuthServiceImplUnitTest.refresh_ValidStaffToken_RotatesAndReturnsTokens` | 0.004 |
| `TC-F002-02` | `UT-F002` | N | Valid TABLE_ACCOUNT refresh token | **PASSED** | `AuthServiceImplUnitTest.refresh_ValidTableToken_UsesTabletTtl` | 0.004 |
| `TC-F002-03` | `UT-F002` | A | Null or blank rawRefreshToken | **PASSED** | `AuthServiceImplUnitTest.refresh_BlankToken_ThrowsUnauthorized` | 0.002 |
| `TC-F002-04` | `UT-F002` | A | Token hash not found in DB | **PASSED** | `AuthServiceImplUnitTest.refresh_UnknownHash_ThrowsUnauthorized` | 0.008 |
| `TC-F002-05` | `UT-F002` | A | Session already revoked | **PASSED** | `AuthServiceImplUnitTest.refresh_RevokedSession_ThrowsUnauthorized` | 0.003 |
| `TC-F002-06` | `UT-F002` | B | Session expiresAt 1 second in the past | **PASSED** | `AuthServiceImplUnitTest.refresh_ExpiredSession_ThrowsUnauthorized` | 0.007 |
| `TC-F002-07` | `UT-F002` | A | Associated user is inactive | **PASSED** | `AuthServiceImplUnitTest.refresh_InactiveUser_ThrowsUnauthorized` | 0.004 |
| `TC-F002-08` | `UT-F002` | N | Mismatched deviceId on refresh | **PASSED** | `AuthServiceImplUnitTest.refresh_MismatchedDeviceId_CurrentlyIgnored` | 0.004 |
| `TC-F003-01` | `UT-F003` | N | Active user with mixed-case email | **PASSED** | `AuthServiceImplUnitTest.forgotPassword_ActiveUser_StoresAndEmailsOtp` | 0.007 |
| `TC-F003-02` | `UT-F003` | A | Email not registered (anti-enumeration) | **PASSED** | `AuthServiceImplUnitTest.forgotPassword_UnknownEmail_SilentNoOp` | 0.004 |
| `TC-F003-03` | `UT-F003` | A | Inactive user requests OTP | **PASSED** | `AuthServiceImplUnitTest.forgotPassword_InactiveUser_SilentNoOp` | 0.006 |
| `TC-F003-04` | `UT-F003` | A | Redis storeOtp fails before email send | **PASSED** | `AuthServiceImplUnitTest.forgotPassword_RedisFails_DoesNotSendEmail` | 0.006 |
| `TC-F004-01` | `UT-F004` | N | Valid OTP within attempt limit | **PASSED** | `AuthServiceImplUnitTest.verifyOtp_ValidOtp_Succeeds` | 0.005 |
| `TC-F004-02` | `UT-F004` | A | Max attempts already reached | **PASSED** | `AuthServiceImplUnitTest.verifyOtp_MaxAttemptsReached_Throws` | 0.008 |
| `TC-F004-03` | `UT-F004` | A | OTP missing or expired in Redis | **PASSED** | `AuthServiceImplUnitTest.verifyOtp_MissingOtp_Throws` | 0.004 |
| `TC-F004-04` | `UT-F004` | A | Wrong OTP increments attempt counter | **PASSED** | `AuthServiceImplUnitTest.verifyOtp_WrongOtp_IncrementsAndThrows` | 0.010 |
| `TC-F004-05` | `UT-F004` | N | OTP has leading/trailing spaces | **PASSED** | `AuthServiceImplUnitTest.verifyOtp_WhitespaceOtp_TrimsAndSucceeds` | 0.018 |
| `TC-F004-06` | `UT-F004` | B | Attempt 4 fails (allowed) vs Attempt 5 (blocked) | **PASSED** | `AuthServiceImplUnitTest.verifyOtp_AttemptBoundary_4vs5` | 0.016 |
| `TC-F005-01` | `UT-F005` | N | Valid OTP and active user | **PASSED** | `AuthServiceImplUnitTest.resetPassword_Valid_UpdatesAndRevokesAll` | 0.005 |
| `TC-F005-02` | `UT-F005` | A | Max OTP attempts exceeded | **PASSED** | `AuthServiceImplUnitTest.resetPassword_MaxAttempts_Throws` | 0.005 |
| `TC-F005-03` | `UT-F005` | A | Wrong OTP | **PASSED** | `AuthServiceImplUnitTest.resetPassword_WrongOtp_Throws` | 0.006 |
| `TC-F005-04` | `UT-F005` | A | User deleted after OTP issued | **PASSED** | `AuthServiceImplUnitTest.resetPassword_UserMissing_ThrowsNotFound` | 0.007 |
| `TC-F005-05` | `UT-F005` | A | User account is inactive | **PASSED** | `AuthServiceImplUnitTest.resetPassword_InactiveUser_Throws` | 0.010 |
| `TC-F005-06` | `UT-F005` | A | OTP missing or expired in Redis | **PASSED** | `AuthServiceImplUnitTest.resetPassword_ExpiredOtp_Throws` | 0.004 |
| `TC-F006-01` | `UT-F006` | N | Valid 32+ byte secret generates & validates token | **PASSED** | `JwtTokenProviderUnitTest.jwt_ValidSecret_GeneratesAndValidates` | 0.357 |
| `TC-F006-02` | `UT-F006` | B | Exact 32-byte vs 31-byte ASCII secret on init() | **PASSED** | `JwtTokenProviderUnitTest.jwt_SecretLengthBoundary_31vs32` | 0.002 |
| `TC-F006-03` | `UT-F006` | A | Expired, tampered, or malformed token | **PASSED** | `JwtTokenProviderUnitTest.jwt_TamperedOrMalformed_ReturnsFalseAndThrowsOnParse` | 0.003 |
| `TC-F006-04` | `UT-F006` | B | Null userId or null role on generateAccessToken | **PASSED** | `JwtTokenProviderUnitTest.jwt_NullUserIdAndRole_ProducesNullSubject` | 0.002 |
| `TC-F007-01` | `UT-F007` | N | Valid Bearer JWT, active user, active session | **PASSED** | `JwtAuthenticationFilterUnitTest.doFilter_ValidToken_SetsSecurityContext` | 0.004 |
| `TC-F007-02` | `UT-F007` | A | Missing Authorization header or non-Bearer prefix | **PASSED** | `JwtAuthenticationFilterUnitTest.doFilter_MissingHeader_LeavesContextEmpty` | 0.002 |
| `TC-F007-03` | `UT-F007` | A | Inactive user or revoked/expired session | **PASSED** | `JwtAuthenticationFilterUnitTest.doFilter_InactiveUser_LeavesContextEmpty` | 0.003 |
| `TC-F007-04` | `UT-F007` | B | Session expiresAt exactly equals now | **PASSED** | `JwtAuthenticationFilterUnitTest.doFilter_ExpiredSession_LeavesContextEmpty` | 0.003 |
| `TC-F007-05` | `UT-F007` | A | Repository throws RuntimeException during filter | **PASSED** | `JwtAuthenticationFilterUnitTest.doFilter_RepositoryThrows_ContinuesChain` | 0.099 |
| `TC-F008-01` | `UT-F008` | N | First failed attempt with remaining hash TTL | **PASSED** | `OtpRedisServiceImplUnitTest.incrementAttempts_FirstAttempt_SetsRemainingTtl` | 0.002 |
| `TC-F008-02` | `UT-F008` | N | Subsequent failed attempt | **PASSED** | `OtpRedisServiceImplUnitTest.incrementAttempts_SubsequentAttempt_DoesNotResetTtl` | 0.001 |
| `TC-F008-03` | `UT-F008` | B | Remaining hash TTL <= 0 or null on first attempt | **PASSED** | `OtpRedisServiceImplUnitTest.incrementAttempts_NonPositiveTtl_FallsBackToDefault` | 0.221 |
| `TC-F008-04` | `UT-F008` | B | Redis increment returns null | **PASSED** | `OtpRedisServiceImplUnitTest.incrementAttempts_NullIncrement_DefaultsTo1` | 0.001 |
| `TC-F009-01` | `UT-F009` | N | Valid unrevoked unexpired session | **PASSED** | `RefreshTokenServiceImplUnitTest.rotateSession_Valid_UpdatesHashAndExpiry` | 0.003 |
| `TC-F009-02` | `UT-F009` | A | Session not found or already revoked | **PASSED** | `RefreshTokenServiceImplUnitTest.rotateSession_NotFound_ThrowsUnauthorized` | 0.001 |
| `TC-F009-03` | `UT-F009` | A | Session expired (expiresAt < now) | **PASSED** | `RefreshTokenServiceImplUnitTest.rotateSession_Expired_RevokesAndThrows` | 0.002 |
| `TC-F009-04` | `UT-F009` | B | Session expiresAt == now boundary | **PASSED** | `RefreshTokenServiceImplUnitTest.rotateSession_BoundaryNotBeforeNow_Succeeds` | 0.005 |
| `TC-F010-01` | `UT-F010` | N | Create staff user with normalized email | **PASSED** | `UserServiceImplUnitTest.createUser_StaffWithEmail_NormalizesAndSaves` | 0.005 |
| `TC-F010-02` | `UT-F010` | N | Create TABLE_ACCOUNT with active unassigned table | **PASSED** | `UserServiceImplUnitTest.createUser_TableAccount_LinksTableAndNullsBlankEmail` | 0.005 |
| `TC-F010-03` | `UT-F010` | A | Duplicate username or duplicate email | **PASSED** | `UserServiceImplUnitTest.createUser_DuplicateUsername_Throws` | 0.003 |
| `TC-F010-04` | `UT-F010` | A | TABLE_ACCOUNT missing tableId, inactive table, or table already assigned | **PASSED** | `UserServiceImplUnitTest.createUser_TableAccountMissingTable_Throws` | 0.003 |
| `TC-F010-05` | `UT-F010` | A | Staff role assigned a non-null tableId | **PASSED** | `UserServiceImplUnitTest.createUser_StaffWithTableId_Throws` | 0.004 |
| `TC-F010-06` | `UT-F010` | A | CreateUserRequest missing required fields fail @NotBlank/@NotNull | **PASSED** | `UserServiceImplUnitTest.createUser_MissingRequiredDtoFields_Violations` | 0.011 |
| `TC-F010-07` | `UT-F010` | A | CreateUserRequest invalid email format fails @Email | **PASSED** | `UserServiceImplUnitTest.createUser_InvalidEmailFormat_Violation` | 0.026 |
| `TC-F010-08` | `UT-F010` | B | CreateUserRequest username min-1 (2) fails and min (3) passes | **PASSED** | `UserServiceImplUnitTest.createUser_UsernameMinBoundary` | 0.020 |
| `TC-F010-09` | `UT-F010` | B | CreateUserRequest username max (50) passes and max+1 (51) fails | **PASSED** | `UserServiceImplUnitTest.createUser_UsernameMaxBoundary` | 0.006 |
| `TC-F010-10` | `UT-F010` | B | CreateUserRequest password min-1 (5) fails and min (6) passes | **PASSED** | `UserServiceImplUnitTest.createUser_PasswordMinBoundary` | 0.025 |
| `TC-F010-11` | `UT-F010` | B | CreateUserRequest fullName and email max+1 (256 chars) fail @Size | **PASSED** | `UserServiceImplUnitTest.createUser_FullNameAndEmailMaxPlus1_Fail` | 0.008 |
| `TC-F011-01` | `UT-F011` | N | Update fullName and email without password change | **PASSED** | `UserServiceImplUnitTest.updateUser_NoPasswordChange_SkipsRevocation` | 0.002 |
| `TC-F011-02` | `UT-F011` | N | Update with new non-blank password | **PASSED** | `UserServiceImplUnitTest.updateUser_WithPassword_RevokesAllSessions` | 0.004 |
| `TC-F011-03` | `UT-F011` | N | TABLE_ACCOUNT keeps its own assigned tableId | **PASSED** | `UserServiceImplUnitTest.updateUser_SameTableId_Succeeds` | 0.003 |
| `TC-F011-04` | `UT-F011` | A | New email collides or table assigned to another user | **PASSED** | `UserServiceImplUnitTest.updateUser_DuplicateEmail_Throws` | 0.004 |
| `TC-F011-05` | `UT-F011` | N | TABLE_ACCOUNT linked to inactive table on update | **PASSED** | `UserServiceImplUnitTest.updateUser_InactiveTable_CurrentlyAllowed` | 0.004 |
| `TC-F012-01` | `UT-F012` | N | Deactivate another staff user | **PASSED** | `UserServiceImplUnitTest.updateUserStatus_DeactivateOther_RevokesSessions` | 0.002 |
| `TC-F012-02` | `UT-F012` | N | Activate user (including self) | **PASSED** | `UserServiceImplUnitTest.updateUserStatus_Activate_SkipsChecks` | 0.002 |
| `TC-F012-03` | `UT-F012` | A | Self-deactivation attempt | **PASSED** | `UserServiceImplUnitTest.updateUserStatus_SelfDeactivate_Throws` | 0.002 |
| `TC-F012-04` | `UT-F012` | A | Deactivate TABLE_ACCOUNT with ACTIVE session | **PASSED** | `UserServiceImplUnitTest.updateUserStatus_TableAccountActiveSession_Throws` | 0.002 |
| `TC-F012-05` | `UT-F012` | B | Deactivate TABLE_ACCOUNT with table == null | **PASSED** | `UserServiceImplUnitTest.updateUserStatus_TableAccountNullTable_Deactivates` | 0.006 |
| `TC-F013-01` | `UT-F013` | N | Valid current password and distinct new password | **PASSED** | `UserServiceImplUnitTest.changePassword_Valid_UpdatesAndRevokes` | 0.001 |
| `TC-F013-02` | `UT-F013` | A | Unauthenticated caller | **PASSED** | `UserServiceImplUnitTest.changePassword_Unauthenticated_Throws` | 0.001 |
| `TC-F013-03` | `UT-F013` | A | Wrong current password | **PASSED** | `UserServiceImplUnitTest.changePassword_WrongCurrent_Throws` | 0.002 |
| `TC-F013-04` | `UT-F013` | A | New password identical to current password | **PASSED** | `UserServiceImplUnitTest.changePassword_SamePassword_Throws` | 0.002 |
| `TC-F013-05` | `UT-F013` | A | Authenticated user missing in DB | **PASSED** | `UserServiceImplUnitTest.changePassword_UserMissing_ThrowsNotFound` | 0.003 |
| `TC-F014-01` | `UT-F014` | N | Deactivate area with 0 active tables | **PASSED** | `AreaServiceImplUnitTest.updateAreaStatus_DeactivateNoActiveTables_Succeeds` | 0.004 |
| `TC-F014-02` | `UT-F014` | N | Activate area regardless of active table count | **PASSED** | `AreaServiceImplUnitTest.updateAreaStatus_Activate_Succeeds` | 0.007 |
| `TC-F014-03` | `UT-F014` | A | Area not found | **PASSED** | `AreaServiceImplUnitTest.updateAreaStatus_NotFound_Throws` | 0.003 |
| `TC-F014-04` | `UT-F014` | B | Deactivate area with 1 active table | **PASSED** | `AreaServiceImplUnitTest.updateAreaStatus_DeactivateWith1ActiveTable_Throws` | 0.191 |
| `TC-F014-05` | `UT-F014` | B | request.getIsActive() is null | **PASSED** | `AreaServiceImplUnitTest.updateAreaStatus_NullIsActive_SetsNull` | 0.004 |
| `TC-F015-01` | `UT-F015` | N | Active area and unique trimmed tableCode | **PASSED** | `TableServiceImplUnitTest.createTable_Valid_TrimsAndSaves` | 0.006 |
| `TC-F015-02` | `UT-F015` | A | Area not found | **PASSED** | `TableServiceImplUnitTest.createTable_MissingArea_Throws` | 0.002 |
| `TC-F015-03` | `UT-F015` | A | Target area is inactive | **PASSED** | `TableServiceImplUnitTest.createTable_InactiveArea_Throws` | 0.001 |
| `TC-F015-04` | `UT-F015` | A | Duplicate tableCode | **PASSED** | `TableServiceImplUnitTest.createTable_DuplicateCode_Throws` | 0.002 |
| `TC-F015-05` | `UT-F015` | N | Case-differing tableCode ('t-01' vs 'T-01') | **PASSED** | `TableServiceImplUnitTest.createTable_LowerCaseCode_Allowed` | 0.002 |
| `TC-F015-06` | `UT-F015` | A | CreateTableRequest missing required fields fail @NotBlank/@NotNull | **PASSED** | `TableServiceImplUnitTest.createTable_MissingRequiredDtoFields_Violations` | 0.006 |
| `TC-F015-07` | `UT-F015` | B | CreateTableRequest tableCode max (20) passes and max+1 (21) fails | **PASSED** | `TableServiceImplUnitTest.createTable_TableCodeMaxBoundary` | 0.004 |
| `TC-F015-08` | `UT-F015` | B | CreateTableRequest capacity min-1 (0) fails and min (1) passes | **PASSED** | `TableServiceImplUnitTest.createTable_CapacityMinBoundary` | 0.005 |
| `TC-F015-09` | `UT-F015` | A | CreateTableRequest negative capacity fails @Min(1) | **PASSED** | `TableServiceImplUnitTest.createTable_NegativeCapacity_Fails` | 0.005 |
| `TC-F016-01` | `UT-F016` | N | Deactivate table with no active session | **PASSED** | `TableServiceImplUnitTest.updateTableStatus_DeactivateFree_Succeeds` | 0.001 |
| `TC-F016-02` | `UT-F016` | N | Activate table | **PASSED** | `TableServiceImplUnitTest.updateTableStatus_Activate_SkipsSessionCheck` | 0.001 |
| `TC-F016-03` | `UT-F016` | A | Table not found | **PASSED** | `TableServiceImplUnitTest.updateTableStatus_NotFound_Throws` | 0.001 |
| `TC-F016-04` | `UT-F016` | A | Deactivate table with ACTIVE session | **PASSED** | `TableServiceImplUnitTest.updateTableStatus_ActiveSession_Throws` | 0.006 |
| `TC-F016-05` | `UT-F016` | B | request.getIsActive() is null | **PASSED** | `TableServiceImplUnitTest.updateTableStatus_NullIsActive_SetsNull` | 0.002 |
| `TC-F017-01` | `UT-F017` | N | Staff opens session on active free table | **PASSED** | `ServiceSessionServiceImplUnitTest.openSession_StaffValid_OpensAndEmits` | 0.003 |
| `TC-F017-02` | `UT-F017` | N | TABLE_ACCOUNT opens session on its assigned table | **PASSED** | `ServiceSessionServiceImplUnitTest.openSession_TableAccountOwnTable_Succeeds` | 0.003 |
| `TC-F017-03` | `UT-F017` | A | Table inactive or linked tablet locked | **PASSED** | `ServiceSessionServiceImplUnitTest.openSession_InactiveTable_Throws` | 0.001 |
| `TC-F017-04` | `UT-F017` | A | TABLE_ACCOUNT opens session for another table | **PASSED** | `ServiceSessionServiceImplUnitTest.openSession_TableAccountWrongTable_Throws` | 0.001 |
| `TC-F017-05` | `UT-F017` | A | Table already has an ACTIVE session | **PASSED** | `ServiceSessionServiceImplUnitTest.openSession_AlreadyActive_Throws` | 0.003 |
| `TC-F018-01` | `UT-F018` | N | Staff closes ACTIVE session with 0 or only CANCELLED orders | **PASSED** | `ServiceSessionServiceImplUnitTest.closeSession_Valid_ClosesAndEmits2Events` | 0.088 |
| `TC-F018-02` | `UT-F018` | A | Session already CLOSED | **PASSED** | `ServiceSessionServiceImplUnitTest.closeSession_AlreadyClosed_Throws` | 0.001 |
| `TC-F018-03` | `UT-F018` | A | TABLE_ACCOUNT closes another table's session | **PASSED** | `ServiceSessionServiceImplUnitTest.closeSession_TableAccountWrongTable_Throws` | 0.003 |
| `TC-F018-04` | `UT-F018` | A | Session has active PENDING/COOKING/READY order | **PASSED** | `ServiceSessionServiceImplUnitTest.closeSession_HasNonCancelledOrders_Throws` | 0.002 |
| `TC-F018-05` | `UT-F018` | A | Session has COMPLETED order without bill | **PASSED** | `ServiceSessionServiceImplUnitTest.closeSession_CompletedOrderWithoutBill_Throws` | 0.002 |
| `TC-F019-01` | `UT-F019` | N | Transfer ACTIVE session to valid empty target table | **PASSED** | `ServiceSessionServiceImplUnitTest.transferTable_Valid_TransfersAndEmitsEvent` | 0.007 |
| `TC-F019-02` | `UT-F019` | A | Session is CLOSED | **PASSED** | `ServiceSessionServiceImplUnitTest.transferTable_ClosedSession_Throws` | 0.002 |
| `TC-F019-03` | `UT-F019` | A | Transfer to same table | **PASSED** | `ServiceSessionServiceImplUnitTest.transferTable_SameTable_Throws` | 0.002 |
| `TC-F019-04` | `UT-F019` | A | Target table inactive, tablet locked, or occupied | **PASSED** | `ServiceSessionServiceImplUnitTest.transferTable_TargetOccupied_Throws` | 0.002 |
| `TC-F019-05` | `UT-F019` | N | TABLE_ACCOUNT calls transferTable directly in service | **PASSED** | `ServiceSessionServiceImplUnitTest.transferTable_TableAccountInService_CurrentlyAllowed` | 0.003 |
| `TC-F020-01` | `UT-F020` | N | OWNER lists all items with forOrder=false | **PASSED** | `MenuItemServiceImplUnitTest.getMenuItems_Owner_QueriesAllStatuses` | 0.021 |
| `TC-F020-02` | `UT-F020` | N | TABLE_ACCOUNT or forOrder=true enforces BOM & active category | **PASSED** | `MenuItemServiceImplUnitTest.getMenuItems_TableAccount_RestrictsCatalog` | 0.002 |
| `TC-F020-03` | `UT-F020` | A | Non-owner/forOrder requests DISCONTINUED status | **PASSED** | `MenuItemServiceImplUnitTest.getMenuItems_StaffRequestsDiscontinued_ThrowsForbidden` | 0.009 |
| `TC-F020-04` | `UT-F020` | B | quantity=0 or categoryId<=0 or pageSize=101 | **PASSED** | `MenuItemServiceImplUnitTest.getMenuItems_Boundaries_ValidateAndClamp` | 0.010 |
| `TC-F020-05` | `UT-F020` | B | Empty page skips batch image query | **PASSED** | `MenuItemServiceImplUnitTest.getMenuItems_EmptyPage_SkipsImageQuery` | 0.001 |
| `TC-F021-01` | `UT-F021` | N | OWNER sets AVAILABLE with valid BOM and stocked ingredients | **PASSED** | `MenuAvailabilityServiceImplUnitTest.updateMenuStatus_OwnerValid_UpdatesAndInvalidates` | 0.005 |
| `TC-F021-02` | `UT-F021` | A | KITCHEN_STAFF tries to set or re-enable DISCONTINUED | **PASSED** | `MenuAvailabilityServiceImplUnitTest.updateMenuStatus_KitchenDiscontinued_ThrowsForbidden` | 0.002 |
| `TC-F021-03` | `UT-F021` | A | Set AVAILABLE with empty BOM or insufficient/inactive stock | **PASSED** | `MenuAvailabilityServiceImplUnitTest.updateMenuStatus_NoRecipe_Throws` | 0.003 |
| `TC-F021-04` | `UT-F021` | B | Exact 1-serving stock vs 0.001 short | **PASSED** | `MenuAvailabilityServiceImplUnitTest.updateMenuStatus_StockShort_Throws` | 0.003 |
| `TC-F021-05` | `UT-F021` | N | No active TX synchronization (unit test context) | **PASSED** | `MenuAvailabilityServiceImplUnitTest.updateMenuStatus_NoTxSync_InvalidatesDirectly` | 0.004 |
| `TC-F022-01` | `UT-F022` | N | AVAILABLE item with 2 stocked ingredients (max 5 and 3) | **PASSED** | `MenuAvailabilityServiceImplUnitTest.checkSellability_Valid_ComputesMaxPossible` | 0.002 |
| `TC-F022-02` | `UT-F022` | N | Stock enough for 1 serving but quantity=3 requested | **PASSED** | `MenuAvailabilityServiceImplUnitTest.checkSellability_InsufficientForQty_ReturnsFalse` | 0.003 |
| `TC-F022-03` | `UT-F022` | A | Menu item not found | **PASSED** | `MenuAvailabilityServiceImplUnitTest.checkSellability_NotFound_Throws` | 0.004 |
| `TC-F022-04` | `UT-F022` | B | quantity is null, 0, or negative | **PASSED** | `MenuAvailabilityServiceImplUnitTest.checkSellability_NonPositiveQty_NormalizesTo1` | 0.004 |
| `TC-F022-05` | `UT-F022` | B | Empty BOM or inactive ingredient | **PASSED** | `MenuAvailabilityServiceImplUnitTest.checkSellability_InactiveIngredient_Returns0` | 0.001 |
| `TC-F022-06` | `UT-F022` | B | Recipe with quantityRequired <= 0 | **PASSED** | `MenuAvailabilityServiceImplUnitTest.checkSellability_ZeroQtyRequired_YieldsMax0` | 0.002 |
| `TC-F023-01` | `UT-F023` | N | 1 of 2 affected AVAILABLE items becomes insufficient | **PASSED** | `MenuAvailabilityServiceImplUnitTest.autoPause_MixedStock_PausesOnlyInsufficient` | 0.005 |
| `TC-F023-02` | `UT-F023` | N | All affected items still have sufficient stock | **PASSED** | `MenuAvailabilityServiceImplUnitTest.autoPause_AllSufficient_NoSideEffects` | 0.001 |
| `TC-F023-03` | `UT-F023` | B | ingredientIds is null or empty | **PASSED** | `MenuAvailabilityServiceImplUnitTest.autoPause_EmptyIds_NoOp` | 0.039 |
| `TC-F024-01` | `UT-F024` | N | Valid 2-item active recipe replaces old BOM | **PASSED** | `RecipeItemServiceImplUnitTest.replaceRecipe_Valid_ReplacesAndInvalidates` | 0.006 |
| `TC-F024-02` | `UT-F024` | A | Duplicate ingredientId in request | **PASSED** | `RecipeItemServiceImplUnitTest.replaceRecipe_DuplicateIngredient_Throws` | 0.004 |
| `TC-F024-03` | `UT-F024` | A | Inactive ingredient in request | **PASSED** | `RecipeItemServiceImplUnitTest.replaceRecipe_InactiveIngredient_Throws` | 0.002 |
| `TC-F024-04` | `UT-F024` | B | Empty items list wipes BOM | **PASSED** | `RecipeItemServiceImplUnitTest.replaceRecipe_EmptyList_WipesBom` | 0.003 |
| `TC-F024-05` | `UT-F024` | A | MenuItem or Ingredient not found | **PASSED** | `RecipeItemServiceImplUnitTest.replaceRecipe_NotFound_Throws` | 0.004 |
| `TC-F025-01` | `UT-F025` | N | OWNER uploads valid PNG/JPEG/WebP under 5MB | **PASSED** | `MenuItemImageServiceImplUnitTest.uploadImage_ValidPng_UploadsAndInvalidates` | 0.006 |
| `TC-F025-02` | `UT-F025` | A | Non-owner attempts upload | **PASSED** | `MenuItemImageServiceImplUnitTest.uploadImage_NonOwner_ThrowsForbidden` | 0.042 |
| `TC-F025-03` | `UT-F025` | A | Spoofed MIME type or non-image bytes | **PASSED** | `MenuItemImageServiceImplUnitTest.uploadImage_SpoofedMime_ThrowsValidation` | 0.000 |
| `TC-F025-04` | `UT-F025` | B | File size 5MB (valid) vs 5MB + 1 byte (rejected) | **PASSED** | `MenuItemImageServiceImplUnitTest.uploadImage_Over5Mb_ThrowsValidation` | 0.001 |
| `TC-F026-01` | `UT-F026` | N | Delete middle category (order 2 of 3) with no items | **PASSED** | `CatalogDeletionServiceImplUnitTest.deleteCategory_MiddleCategory_CompactsOrder` | 0.006 |
| `TC-F026-02` | `UT-F026` | A | Category still has non-deleted menu items | **PASSED** | `CatalogDeletionServiceImplUnitTest.deleteCategory_InUse_Throws` | 0.004 |
| `TC-F026-03` | `UT-F026` | B | id <= 0 or null, or delete last remaining category | **PASSED** | `CatalogDeletionServiceImplUnitTest.deleteCategory_InvalidId_ThrowsValidation` | 0.156 |
| `TC-F026-04` | `UT-F026` | A | Non-owner or category not found | **PASSED** | `CatalogDeletionServiceImplUnitTest.deleteCategory_NonOwnerOrMissing_Throws` | 0.003 |
| `TC-F027-01` | `UT-F027` | N | Valid .xlsx with 1 new category, 1 existing, 2 new items | **PASSED** | `MenuExcelServiceImplUnitTest.importMenu_Valid_SavesAndInvalidates` | 0.058 |
| `TC-F027-02` | `UT-F027` | N | Duplicates present with matching SHA-256 confirmationToken | **PASSED** | `MenuExcelServiceImplUnitTest.importMenu_WithValidConfirmationToken_SkipsDuplicates` | 0.049 |
| `TC-F027-03` | `UT-F027` | A | Formula cell, wrong sheet name, extra column, or cross-category item conflict | **PASSED** | `MenuExcelServiceImplUnitTest.importMenu_FormulaCell_ThrowsValidation` | 0.097 |
| `TC-F027-04` | `UT-F027` | A | Duplicates detected without valid confirmationToken | **PASSED** | `MenuExcelServiceImplUnitTest.importMenu_DuplicatesWithoutToken_Throws` | 0.034 |
| `TC-F027-05` | `UT-F027` | B | File size >5MB or rows >5000 or price scale >2 | **PASSED** | `MenuExcelServiceImplUnitTest.importMenu_Over5Mb_ThrowsValidation` | 0.002 |
| `TC-F027-06` | `UT-F027` | B | All items are duplicates and confirmed | **PASSED** | `MenuExcelServiceImplUnitTest.importMenu_ZeroNewWrites_SkipsInvalidator` | 0.076 |
| `TC-F028-01` | `UT-F028` | N | Valid .xlsx with 1 new + 1 existing inactive ingredient | **PASSED** | `IngredientExcelServiceImplUnitTest.importIngredients_Valid_InsertsAndUpdates` | 0.038 |
| `TC-F028-02` | `UT-F028` | A | Null/empty file, invalid extension, or corrupt bytes | **PASSED** | `IngredientExcelServiceImplUnitTest.importIngredients_CsvFormat_Throws` | 0.007 |
| `TC-F028-03` | `UT-F028` | A | Row with blank name/unit or negative stock | **PASSED** | `IngredientExcelServiceImplUnitTest.importIngredients_PartialRowError_SavesValidRow` | 0.036 |
| `TC-F028-04` | `UT-F028` | B | Stock = 0 (valid) vs -0.001 (rejected); blank stock defaults to 0 | **PASSED** | `IngredientExcelServiceImplUnitTest.importIngredients_ZeroVsNegativeStock` | 1.016 |
| `TC-F028-05` | `UT-F028` | A | Malformed non-numeric stock string ('abc') or duplicate name in same file | **PASSED** | `IngredientExcelServiceImplUnitTest.importIngredients_MalformedStockString_DefaultsToZero` | 0.033 |
| `TC-F029-01` | `UT-F029` | N | Staff creates order with multiple items sharing ingredients | **PASSED** | `OrderServiceImplUnitTest.createOrder_StaffMultipleItems_DeductsStockInAscOrderAndPublishes` | 0.004 |
| `TC-F029-02` | `UT-F029` | N | TABLE_ACCOUNT creates order for own table | **PASSED** | `OrderServiceImplUnitTest.createOrder_TableAccountOwnTable_SucceedsAndSnapshotsVat` | 0.003 |
| `TC-F029-03` | `UT-F029` | A | TABLE_ACCOUNT orders for another table or disallowed role | **PASSED** | `OrderServiceImplUnitTest.createOrder_ForbiddenRoleOrTable_ThrowsForbidden` | 0.003 |
| `TC-F029-04` | `UT-F029` | A | Session not ACTIVE, empty items, unavailable item, or no recipe | **PASSED** | `OrderServiceImplUnitTest.createOrder_InvalidStates_ThrowBusinessRule` | 0.004 |
| `TC-F029-05` | `UT-F029` | A | Combined BOM across 2 items exceeds shared ingredient stock | **PASSED** | `OrderServiceImplUnitTest.createOrder_CombinedBomExceedsStock_ThrowsWithZeroSaves` | 0.002 |
| `TC-F029-06` | `UT-F029` | B | Exact stock match (currentStock == required) vs 0.001 short | **PASSED** | `OrderServiceImplUnitTest.createOrder_ExactStockVsShort_Behavior` | 0.075 |
| `TC-F029-07` | `UT-F029` | B | MenuItem.taxCategory == null falls back to 8.00 | **PASSED** | `OrderServiceImplUnitTest.createOrder_NullTaxCategory_DefaultsTo8` | 0.004 |
| `TC-F029-08` | `UT-F029` | A | CreateOrderRequest null sessionId and empty items fail @NotNull/@NotEmpty | **PASSED** | `OrderServiceImplUnitTest.createOrder_MissingRequiredDtoFields_Violations` | 0.025 |
| `TC-F029-09` | `UT-F029` | B | CreateOrderItemRequest quantity min-1 (0) fails and min (1) passes | **PASSED** | `OrderServiceImplUnitTest.createOrder_ItemQuantityMinBoundary` | 0.025 |
| `TC-F029-10` | `UT-F029` | A | CreateOrderItemRequest negative quantity and null menuItemId fail | **PASSED** | `OrderServiceImplUnitTest.createOrder_NegativeQtyAndNullMenuId_Fail` | 0.029 |
| `TC-F029-11` | `UT-F029` | B | CreateOrderItemRequest note max (255) passes and max+1 (256) fails | **PASSED** | `OrderServiceImplUnitTest.createOrder_ItemNoteMaxBoundary` | 0.065 |
| `TC-F030-01` | `UT-F030` | N | Staff cancels PENDING order with PENDING items | **PASSED** | `OrderServiceImplUnitTest.cancelOrder_PendingOrder_RestoresStockAndPublishes` | 0.005 |
| `TC-F030-02` | `UT-F030` | A | Order is COOKING, COMPLETED, or CANCELLED | **PASSED** | `OrderServiceImplUnitTest.cancelOrder_NotPending_Throws` | 0.004 |
| `TC-F030-03` | `UT-F030` | A | TABLE_ACCOUNT cancels another table's order | **PASSED** | `OrderServiceImplUnitTest.cancelOrder_TableAccountWrongTable_ThrowsForbidden` | 0.003 |
| `TC-F030-04` | `UT-F030` | N | Order has mix of PENDING and already-CANCELLED items | **PASSED** | `OrderServiceImplUnitTest.cancelOrder_MixedPendingAndCancelled_RestoresOnlyPending` | 0.005 |
| `TC-F030-05` | `UT-F030` | N | PENDING order contains COOKING/READY item | **PASSED** | `OrderServiceImplUnitTest.cancelOrder_PendingOrderWithCookingItem_SkipsCookingItem` | 0.002 |
| `TC-F031-01` | `UT-F031` | N | Full cancel of last active item auto-cancels parent PENDING order | **PASSED** | `OrderServiceImplUnitTest.cancelOrderItem_LastActiveItem_AutoCancelsParentOrder` | 0.004 |
| `TC-F031-02` | `UT-F031` | N | Partial cancel (1 of 3) splits item and restores 1/3 stock | **PASSED** | `OrderServiceImplUnitTest.cancelOrderItem_PartialCancel_SplitsAndRestoresProportionalStock` | 0.003 |
| `TC-F031-03` | `UT-F031` | A | Item not PENDING or belongs to different orderId | **PASSED** | `OrderServiceImplUnitTest.cancelOrderItem_NotPendingOrWrongOrder_Throws` | 0.003 |
| `TC-F031-04` | `UT-F031` | B | cancelQty = 0 or cancelQty = currentQty + 1 | **PASSED** | `OrderServiceImplUnitTest.cancelOrderItem_InvalidCancelQty_Throws` | 0.003 |
| `TC-F031-05` | `UT-F031` | N | cancelOrderItem when session is CLOSED | **PASSED** | `OrderServiceImplUnitTest.cancelOrderItem_ClosedSession_StillAllowsPendingItemCancel` | 0.002 |
| `TC-F032-01` | `UT-F032` | N | Return 2 of 5 direct-sale items (delta = +2) | **PASSED** | `OrderServiceImplUnitTest.returnSessionDirectSaleItems_PositiveDelta_IncreasesStock` | 0.004 |
| `TC-F032-02` | `UT-F032` | N | Reduce returnedQuantity from 3 to 1 (delta = -2) | **PASSED** | `OrderServiceImplUnitTest.returnSessionDirectSaleItems_NegativeDelta_DecreasesStock` | 0.013 |
| `TC-F032-03` | `UT-F032` | A | Session not ACTIVE, bill exists, not COMPLETED, or not direct-sale | **PASSED** | `OrderServiceImplUnitTest.returnSessionDirectSaleItems_InvalidStates_Throw` | 0.007 |
| `TC-F032-04` | `UT-F032` | B | targetReturn = -1 or quantity + 1 | **PASSED** | `OrderServiceImplUnitTest.returnSessionDirectSaleItems_OutOfBoundsTarget_Throws` | 0.005 |
| `TC-F032-05` | `UT-F032` | B | delta = 0 (unchanged) skips locks; negative delta causes stock < 0 | **PASSED** | `OrderServiceImplUnitTest.returnSessionDirectSaleItems_ZeroDelta_SkipsIngredientLocks` | 0.003 |
| `TC-F033-01` | `UT-F033` | N | KITCHEN_STAFF accepts PENDING order | **PASSED** | `KitchenServiceImplUnitTest.acceptOrder_KitchenStaff_TransitionsToCooking` | 0.003 |
| `TC-F033-02` | `UT-F033` | A | SERVICE_STAFF or TABLE_ACCOUNT attempts acceptOrder | **PASSED** | `KitchenServiceImplUnitTest.acceptOrder_ServiceStaff_ThrowsForbidden` | 0.002 |
| `TC-F033-03` | `UT-F033` | A | Order not found or not PENDING | **PASSED** | `KitchenServiceImplUnitTest.acceptOrder_MissingOrNotPending_Throws` | 0.003 |
| `TC-F034-01` | `UT-F034` | N | KITCHEN_STAFF: PENDING->COOKING cascades PENDING parent to COOKING | **PASSED** | `KitchenServiceImplUnitTest.updateOrderItemStatus_PendingToCooking_CascadesParent` | 0.005 |
| `TC-F034-02` | `UT-F034` | N | KITCHEN_STAFF: COOKING->READY triggers publishDishReady | **PASSED** | `KitchenServiceImplUnitTest.updateOrderItemStatus_CookingToReady_TriggersDishReady` | 0.005 |
| `TC-F034-03` | `UT-F034` | N | SERVICE_STAFF: READY->COMPLETED on last active item completes order | **PASSED** | `KitchenServiceImplUnitTest.updateOrderItemStatus_ReadyToCompletedLastItem_CompletesOrder` | 0.005 |
| `TC-F034-04` | `UT-F034` | A | Wrong role for transition (SERVICE_STAFF COOKING or KITCHEN_STAFF COMPLETED) | **PASSED** | `KitchenServiceImplUnitTest.updateOrderItemStatus_WrongRole_ThrowsForbidden` | 0.002 |
| `TC-F034-05` | `UT-F034` | A | Invalid transition (PENDING->READY or backward) | **PASSED** | `KitchenServiceImplUnitTest.updateOrderItemStatus_InvalidTransition_Throws` | 0.008 |
| `TC-F035-01` | `UT-F035` | N | ACTIVE session, COMPLETED items, VAT excluded, mixed 8% & 10% rates | **PASSED** | `BillServiceImplUnitTest.getBillPreview_VatExcludedMixedRates_ComputesGroupedTaxes` | 0.010 |
| `TC-F035-02` | `UT-F035` | N | menuPriceIncludesVat=true | **PASSED** | `BillServiceImplUnitTest.getBillPreview_VatIncluded_ZeroTax` | 0.003 |
| `TC-F035-03` | `UT-F035` | A | Session CLOSED or has unfinished PENDING/COOKING/READY items | **PASSED** | `BillServiceImplUnitTest.getBillPreview_ClosedOrUnfinished_Throws` | 0.007 |
| `TC-F035-04` | `UT-F035` | B | Promotion at maxUses vs maxUses-1; item fully returned (effectiveQty=0) | **PASSED** | `BillServiceImplUnitTest.getBillPreview_ExhaustedPromoAndFullyReturnedItem_Excluded` | 0.441 |
| `TC-F035-05` | `UT-F035` | B | All items CANCELLED or fully returned | **PASSED** | `BillServiceImplUnitTest.getBillPreview_AllCancelled_ReturnsZeros` | 0.006 |
| `TC-F036-01` | `UT-F036` | N | Valid checkout without promo and exact CASH payment | **PASSED** | `BillServiceImplUnitTest.checkout_NoPromoExactCash_GeneratesBillAndClosesSession` | 0.007 |
| `TC-F036-02` | `UT-F036` | N | Checkout with PERCENT promo (trimmed lowercase) & split payments | **PASSED** | `BillServiceImplUnitTest.checkout_PercentPromoSplitPayments_ComputesDiscountAndReconciles` | 0.005 |
| `TC-F036-03` | `UT-F036` | A | Unfinished items, empty bill, or payment mismatch | **PASSED** | `BillServiceImplUnitTest.checkout_UnfinishedEmptyOrPaymentMismatch_Throws` | 0.010 |
| `TC-F036-04` | `UT-F036` | A | Invalid, inactive, not-started, expired, or maxed-out promotion | **PASSED** | `BillServiceImplUnitTest.checkout_InvalidPromotionStates_Throw` | 0.013 |
| `TC-F036-05` | `UT-F036` | B | FIXED_AMOUNT promo > amountBeforeDiscount; today == startDate/endDate | **PASSED** | `BillServiceImplUnitTest.checkout_FixedPromoExceedsTotalOnBoundaryDates_CapsAtZero` | 0.028 |
| `TC-F037-01` | `UT-F037` | N | Valid PERCENT promotion with null startDate & isActive | **PASSED** | `PromotionServiceImplUnitTest.createPromotion_NullDefaults_AppliesDefaultsAndUppercasesCode` | 0.003 |
| `TC-F037-02` | `UT-F037` | A | PERCENT > 100 or endDate < startDate or duplicate code | **PASSED** | `PromotionServiceImplUnitTest.createPromotion_InvalidRules_Throws` | 0.003 |
| `TC-F037-03` | `UT-F037` | B | PERCENT == 100 and endDate == startDate | **PASSED** | `PromotionServiceImplUnitTest.createPromotion_Boundary100AndSameDate_Succeeds` | 0.002 |
| `TC-F037-04` | `UT-F037` | B | FIXED_AMOUNT > 100 or discountValue <= 0 | **PASSED** | `PromotionServiceImplUnitTest.createPromotion_FixedOver100OrZero_Behavior` | 0.015 |
| `TC-F037-05` | `UT-F037` | A | PromotionWriteRequest invalid code pattern and blank name fail | **PASSED** | `PromotionServiceImplUnitTest.createPromotion_InvalidCodePatternAndBlankName_Fail` | 0.009 |
| `TC-F037-06` | `UT-F037` | B | PromotionWriteRequest code max (50) passes vs max+1 (51) and name max+1 (256) fail | **PASSED** | `PromotionServiceImplUnitTest.createPromotion_CodeAndNameMaxBoundary` | 0.029 |
| `TC-F037-07` | `UT-F037` | B | PromotionWriteRequest discountValue 0 fails @Positive and 0.01 passes | **PASSED** | `PromotionServiceImplUnitTest.createPromotion_DiscountValueBoundary` | 0.009 |
| `TC-F037-08` | `UT-F037` | A | PromotionWriteRequest negative discountValue and maxUses=0 fail | **PASSED** | `PromotionServiceImplUnitTest.createPromotion_NegativeDiscountAndZeroMaxUses_Fail` | 0.115 |
| `TC-F038-01` | `UT-F038` | N | Existing rate found after normalization | **PASSED** | `TaxCategoryServiceImplUnitTest.findOrCreateByRate_ExistingRate_ReturnsExisting` | 0.002 |
| `TC-F038-02` | `UT-F038` | N | Rate absent -> creates new TaxCategory | **PASSED** | `TaxCategoryServiceImplUnitTest.findOrCreateByRate_AbsentRate_CreatesNew` | 0.002 |
| `TC-F038-03` | `UT-F038` | A | rate is null or negative | **PASSED** | `TaxCategoryServiceImplUnitTest.findOrCreateByRate_NullOrNegative_Throws` | 0.002 |
| `TC-F038-04` | `UT-F038` | B | rate = 0 or > 100 | **PASSED** | `TaxCategoryServiceImplUnitTest.findOrCreateByRate_ZeroAndOver100_Accepted` | 0.002 |
| `TC-F038-05` | `UT-F038` | A | Concurrent insert throws DataIntegrityViolationException (Integration) | **PASSED** | `TaxCategoryServiceImplUnitTest.findOrCreateByRate_ConcurrentInsert_Refetches` | 0.032 |
| `TC-F039-01` | `UT-F039` | N | 2 distinct valid ingredients | **PASSED** | `IngredientServiceImplUnitTest.importIngredients_TwoValid_SavesAndReturnsTwo` | 0.007 |
| `TC-F039-02` | `UT-F039` | A | Duplicate name inside batch or already in DB | **PASSED** | `IngredientServiceImplUnitTest.importIngredients_DuplicateInBatchOrDb_Throws` | 0.003 |
| `TC-F039-03` | `UT-F039` | A | minimumStock < 0, > 999999999.999, or scale > 3 | **PASSED** | `IngredientServiceImplUnitTest.importIngredients_InvalidMinimumStock_Throws` | 0.004 |
| `TC-F039-04` | `UT-F039` | B | minimumStock = 0, 999999999.999, or 1.2300 (trailing zeros) | **PASSED** | `IngredientServiceImplUnitTest.importIngredients_BoundaryValidStocks_Accepted` | 0.031 |
| `TC-F039-05` | `UT-F039` | B | Empty requests list | **PASSED** | `IngredientServiceImplUnitTest.importIngredients_EmptyList_ReturnsEmpty` | 0.006 |
| `TC-F039-06` | `UT-F039` | A | CreateIngredientRequest missing name/unit and negative minimumStock fail | **PASSED** | `IngredientServiceImplUnitTest.importIngredients_MissingFieldsAndNegativeMinStock_Fail` | 0.011 |
| `TC-F039-07` | `UT-F039` | B | CreateIngredientRequest unit max (20) passes and max+1 (21) fails | **PASSED** | `IngredientServiceImplUnitTest.importIngredients_UnitMaxBoundary` | 0.263 |
| `TC-F040-01` | `UT-F040` | N | Valid userId and 2 active items | **PASSED** | `PurchaseServiceImplUnitTest.createPurchase_ValidTwoItems_LocksAscAndComputesTotal` | 0.009 |
| `TC-F040-02` | `UT-F040` | N | userId is null (system purchase) | **PASSED** | `PurchaseServiceImplUnitTest.createPurchase_NullUserId_SystemPurchase` | 0.005 |
| `TC-F040-03` | `UT-F040` | A | Inactive ingredient in purchase | **PASSED** | `PurchaseServiceImplUnitTest.createPurchase_InactiveIngredient_Throws` | 0.003 |
| `TC-F040-04` | `UT-F040` | B | ingredient.currentStock == null or empty items | **PASSED** | `PurchaseServiceImplUnitTest.createPurchase_NullCurrentStockAndEmptyItems_Handled` | 0.003 |
| `TC-F040-05` | `UT-F040` | A | userId or ingredientId not found | **PASSED** | `PurchaseServiceImplUnitTest.createPurchase_MissingUserOrIngredient_ThrowsNotFound` | 0.004 |
| `TC-F040-06` | `UT-F040` | A | CreatePurchaseRequest null purchaseDate and empty items fail | **PASSED** | `PurchaseServiceImplUnitTest.createPurchase_MissingRequiredDtoFields_Fail` | 0.016 |
| `TC-F040-07` | `UT-F040` | B | PurchaseItemRequest quantity 0.000 fails and 0.001 passes | **PASSED** | `PurchaseServiceImplUnitTest.createPurchase_QuantityMinBoundary` | 0.019 |
| `TC-F040-08` | `UT-F040` | A | CreatePurchaseRequest note max+1 (256) and negative unitPrice fail | **PASSED** | `PurchaseServiceImplUnitTest.createPurchase_NoteMaxPlus1AndNegativePrice_Fail` | 0.018 |
| `TC-F041-01` | `UT-F041` | N | Increase qty (10->15) and update unitPrice | **PASSED** | `PurchaseServiceImplUnitTest.correctPurchaseItem_IncreaseQty_UpdatesStockTotalAndLogs` | 0.002 |
| `TC-F041-02` | `UT-F041` | N | Price-only change (deltaQuantity == 0) | **PASSED** | `PurchaseServiceImplUnitTest.correctPurchaseItem_ZeroDeltaQty_SkipsRecordPurchase` | 0.002 |
| `TC-F041-03` | `UT-F041` | A | Decreasing qty causes currentStock < 0 | **PASSED** | `PurchaseServiceImplUnitTest.correctPurchaseItem_NegativeResultingStock_Throws` | 0.003 |
| `TC-F041-04` | `UT-F041` | B | Exact reduction to zero (currentStock=5, delta=-5) | **PASSED** | `PurchaseServiceImplUnitTest.correctPurchaseItem_ExactReductionToZero_Allowed` | 0.062 |
| `TC-F042-01` | `UT-F042` | N | 1 shortage (diff < 0) and 1 surplus (diff > 0) | **PASSED** | `InventoryCheckServiceImplUnitTest.createInventoryCheck_ShortageAndSurplus_LogsBothAndAutoPausesShortage` | 0.155 |
| `TC-F042-02` | `UT-F042` | N | actualQuantity == systemQuantity (diff == 0) | **PASSED** | `InventoryCheckServiceImplUnitTest.createInventoryCheck_ZeroDiff_SkipsAdjustments` | 0.003 |
| `TC-F042-03` | `UT-F042` | A | Missing userId or ingredientId | **PASSED** | `InventoryCheckServiceImplUnitTest.createInventoryCheck_MissingUserOrIngredient_Throws` | 0.006 |
| `TC-F042-04` | `UT-F042` | B | userId=null, checkedAt=null, currentStock=null | **PASSED** | `InventoryCheckServiceImplUnitTest.createInventoryCheck_NullDefaults_Handled` | 0.003 |
| `TC-F043-01` | `UT-F043` | N | Explicit date range with non-null sums | **PASSED** | `DashboardServiceImplUnitTest.getOverview_ExplicitRange_ComputesNetProfit` | 0.004 |
| `TC-F043-02` | `UT-F043` | N | Null startDate and endDate | **PASSED** | `DashboardServiceImplUnitTest.getOverview_NullDates_DefaultsTo30Days` | 0.002 |
| `TC-F043-03` | `UT-F043` | A | startDate after endDate | **PASSED** | `DashboardServiceImplUnitTest.getOverview_StartAfterEnd_Throws` | 0.003 |
| `TC-F043-04` | `UT-F043` | B | Repositories return null BigDecimal sums | **PASSED** | `DashboardServiceImplUnitTest.getOverview_NullSums_CoalesceToZero` | 0.179 |
| `TC-F043-05` | `UT-F043` | B | startDate equals endDate (single-day range) | **PASSED** | `DashboardServiceImplUnitTest.getOverview_SingleDay_QueriesFullDayRange` | 0.005 |
| `TC-F044-01` | `UT-F044` | N | Configured Gemini returns valid JSON with stocked AVAILABLE items | **PASSED** | `AiAssistantServiceImplUnitTest.getRecommendations_GeminiConfiguredValidJson_ReturnsValidatedItems` | 1.989 |
| `TC-F044-02` | `UT-F044` | N | Gemini unconfigured + specific ingredient query ('thịt bò') | **PASSED** | `AiAssistantServiceImplUnitTest.getRecommendations_UnconfiguredSpecificIngredient_ReturnsMatchingDish` | 0.029 |
| `TC-F044-03` | `UT-F044` | A | Gemini throws exception or returns malformed JSON | **PASSED** | `AiAssistantServiceImplUnitTest.getRecommendations_GeminiThrows_FallsBackToDb` | 0.037 |
| `TC-F044-04` | `UT-F044` | A | Gemini hallucinates DISCONTINUED or out-of-stock item ID | **PASSED** | `AiAssistantServiceImplUnitTest.getRecommendations_DiscontinuedOrUnstocked_FilteredOut` | 0.192 |
| `TC-F044-05` | `UT-F044` | N | All available dishes contain diner's allergen | **PASSED** | `AiAssistantServiceImplUnitTest.getRecommendations_AllContainAllergen_FallsBackToAvailable` | 0.021 |
| `TC-F045-01` | `UT-F045` | N | KITCHEN_STAFF->kitchen, SERVICE_STAFF->tables/bills/session, TABLE_ACCOUNT->own session | **PASSED** | `StompDestinationsUnitTest.isAuthorizedToSubscribe_ValidRolesAndTable_ReturnsTrue` | 0.002 |
| `TC-F045-02` | `UT-F045` | A | TABLE_ACCOUNT subscribes to another table's session or kitchen/bills | **PASSED** | `StompDestinationsUnitTest.isAuthorizedToSubscribe_TableAccountUnauthorized_ReturnsFalse` | 0.001 |
| `TC-F045-03` | `UT-F045` | A | Null role or null destination | **PASSED** | `StompDestinationsUnitTest.isAuthorizedToSubscribe_NullRoleOrDestination_ReturnsFalse` | 0.001 |
| `TC-F045-04` | `UT-F045` | N | OWNER on arbitrary destination or any role on /user/... queue | **PASSED** | `StompDestinationsUnitTest.isAuthorizedToSubscribe_OwnerAndUserQueue_ReturnsTrue` | 0.000 |
| `TC-F046-01` | `UT-F046` | N | CONNECT with valid Bearer JWT, active user, active session | **PASSED** | `WebSocketAuthChannelInterceptorUnitTest.preSend_ConnectValidJwt_Authenticates` | 0.004 |
| `TC-F046-02` | `UT-F046` | N | SUBSCRIBE by TABLE_ACCOUNT to own session topic | **PASSED** | `WebSocketAuthChannelInterceptorUnitTest.preSend_SubscribeTableAccountOwnSession_Succeeds` | 0.001 |
| `TC-F046-03` | `UT-F046` | A | CONNECT missing token or invalid/expired session | **PASSED** | `WebSocketAuthChannelInterceptorUnitTest.preSend_ConnectMissingOrExpired_Throws` | 0.003 |
| `TC-F046-04` | `UT-F046` | A | SUBSCRIBE unauthenticated or unauthorized destination | **PASSED** | `WebSocketAuthChannelInterceptorUnitTest.preSend_SubscribeUnauthorized_ThrowsAccessDenied` | 0.182 |
| `TC-F046-05` | `UT-F046` | N | Null accessor, immutable accessor, or SEND/DISCONNECT frame | **PASSED** | `WebSocketAuthChannelInterceptorUnitTest.preSend_ImmutableAccessorAndSend_Handled` | 0.106 |
| `TC-F047-01` | `UT-F047` | N | OWNER creates item with explicit taxCategoryId | **PASSED** | `MenuItemServiceImplUnitTest.createMenuItem_OwnerExplicitTax_SavesDiscontinued` | 0.004 |
| `TC-F047-02` | `UT-F047` | N | taxCategoryId omitted falls back to 8.00 rate | **PASSED** | `MenuItemServiceImplUnitTest.createMenuItem_NullTax_FallsBackTo8` | 0.003 |
| `TC-F047-03` | `UT-F047` | A | Non-owner attempts createMenuItem | **PASSED** | `MenuItemServiceImplUnitTest.createMenuItem_NonOwner_ThrowsForbidden` | 0.003 |
| `TC-F047-04` | `UT-F047` | A | Category or explicit taxCategoryId not found | **PASSED** | `MenuItemServiceImplUnitTest.createMenuItem_MissingCategory_ThrowsNotFound` | 0.003 |
| `TC-F047-05` | `UT-F047` | B | taxCategoryId=null and no 8.00 rate in DB | **PASSED** | `MenuItemServiceImplUnitTest.createMenuItem_No8RateInDb_SavesNullTax` | 0.001 |
| `TC-F047-06` | `UT-F047` | A | MenuItemWriteRequest missing required fields fail @NotNull/@NotBlank | **PASSED** | `MenuItemServiceImplUnitTest.createMenuItem_MissingRequiredDtoFields_Violations` | 0.041 |
| `TC-F047-07` | `UT-F047` | B | MenuItemWriteRequest name max (255) passes and max+1 (256) fails | **PASSED** | `MenuItemServiceImplUnitTest.createMenuItem_NameMaxBoundary` | 0.008 |
| `TC-F047-08` | `UT-F047` | B | MenuItemWriteRequest price min (0.00) passes and min-1 (-0.01) fails | **PASSED** | `MenuItemServiceImplUnitTest.createMenuItem_PriceMinBoundary` | 0.050 |
| `TC-F047-09` | `UT-F047` | A | MenuItemWriteRequest price scale > 2 and categoryId <= 0 fail | **PASSED** | `MenuItemServiceImplUnitTest.createMenuItem_ScaleAndNonPositiveCategory_Fail` | 0.024 |
| `TC-F048-01` | `UT-F048` | N | Update item with taxCategoryId=null preserves existing tax | **PASSED** | `MenuItemServiceImplUnitTest.updateMenuItem_NullTax_PreservesExisting` | 0.045 |
| `TC-F048-02` | `UT-F048` | N | Update item with new explicit taxCategoryId | **PASSED** | `MenuItemServiceImplUnitTest.updateMenuItem_ExplicitTax_SwitchesTax` | 0.002 |
| `TC-F048-03` | `UT-F048` | A | Non-owner, invalid id <= 0, or missing item/category | **PASSED** | `MenuItemServiceImplUnitTest.updateMenuItem_InvalidId_Throws` | 0.003 |
| `TC-F049-01` | `UT-F049` | N | Valid update changing name, code, discount, dates, isActive | **PASSED** | `PromotionServiceImplUnitTest.updatePromotion_Valid_UpdatesAndReturnsUsedCount` | 0.001 |
| `TC-F049-02` | `UT-F049` | N | Keep same code differing only in case ('summer20' vs 'SUMMER20') | **PASSED** | `PromotionServiceImplUnitTest.updatePromotion_SameCodeDifferentCase_Succeeds` | 0.004 |
| `TC-F049-03` | `UT-F049` | A | Not found, isDeleted=true, PERCENT>100, endDate<startDate, or duplicate code | **PASSED** | `PromotionServiceImplUnitTest.updatePromotion_InvalidCases_Throw` | 0.002 |
| `TC-F049-04` | `UT-F049` | N | Edit promotion that already has used bills (usedCount > 0) | **PASSED** | `PromotionServiceImplUnitTest.updatePromotion_WithUsedCountGreaterThanZero_Allowed` | 0.002 |
| `TC-F050-01` | `UT-F050` | N | SERVICE_STAFF completes READY item while sibling is COOKING | **PASSED** | `OrderServiceImplUnitTest.completeOrderItem_SiblingStillCooking_OrderRemainsCooking` | 0.003 |
| `TC-F050-02` | `UT-F050` | N | Last active READY item completed (siblings COMPLETED/CANCELLED) | **PASSED** | `OrderServiceImplUnitTest.completeOrderItem_LastActiveItem_CompletesParentOrder` | 0.006 |
| `TC-F050-03` | `UT-F050` | A | TABLE_ACCOUNT or KITCHEN_STAFF attempts completeOrderItem | **PASSED** | `OrderServiceImplUnitTest.completeOrderItem_UnauthorizedRole_ThrowsForbidden` | 0.002 |
| `TC-F050-04` | `UT-F050` | A | Item not READY or belongs to different orderId | **PASSED** | `OrderServiceImplUnitTest.completeOrderItem_NotReadyOrWrongOrder_Throws` | 0.003 |
| `TC-F051-01` | `UT-F051` | N | PENDING order with 2 PENDING + 1 COOKING items | **PASSED** | `KitchenServiceImplUnitTest.cookAll_PendingOrder_TransitionsPendingItemsAndOrder` | 0.003 |
| `TC-F051-02` | `UT-F051` | N | Order already COOKING with 1 PENDING item | **PASSED** | `KitchenServiceImplUnitTest.cookAll_AlreadyCookingOrder_DoesNotReEmitOrderStatusChanged` | 0.088 |
| `TC-F051-03` | `UT-F051` | A | Unauthorized role or missing order | **PASSED** | `KitchenServiceImplUnitTest.cookAll_UnauthorizedOrMissing_Throws` | 0.004 |
| `TC-F051-04` | `UT-F051` | N | Order is CANCELLED or COMPLETED with no PENDING items | **PASSED** | `KitchenServiceImplUnitTest.cookAll_CancelledOrderWithNoPendingItems_CompletesSilently` | 0.002 |
| `TC-F052-01` | `UT-F052` | N | Cancel active expense by authenticated user | **PASSED** | `ExpenseServiceImplUnitTest.cancelExpense_ActiveExpense_SetsCancellationFields` | 0.009 |
| `TC-F052-02` | `UT-F052` | A | Expense already cancelled | **PASSED** | `ExpenseServiceImplUnitTest.cancelExpense_AlreadyCancelled_Throws` | 0.012 |
| `TC-F052-03` | `UT-F052` | A | Expense not found or missing auth user | **PASSED** | `ExpenseServiceImplUnitTest.cancelExpense_MissingAuthOrExpense_Throws` | 0.005 |
| `TC-F053-01` | `UT-F053` | N | MethodArgumentNotValidException maps field errors to 400 | **PASSED** | `GlobalExceptionHandlerUnitTest.handleMethodArgumentNotValid_MapsFieldErrors` | 0.172 |
| `TC-F053-02` | `UT-F053` | N | BusinessRuleException maps to 409 CONFLICT | **PASSED** | `GlobalExceptionHandlerUnitTest.handleBusinessRuleException_MapsTo409` | 0.002 |
| `TC-F053-03` | `UT-F053` | N | Generic Exception maps to 500 masking internal message | **PASSED** | `GlobalExceptionHandlerUnitTest.handleGenericException_MasksInternalMessage` | 0.005 |
| `TC-F053-04` | `UT-F053` | N | Duplicate FieldErrors on same field | **PASSED** | `GlobalExceptionHandlerUnitTest.handleMethodArgumentNotValid_DuplicateField_KeepsLater` | 0.002 |
| `TC-F054-01` | `UT-F054` | N | computeStockStatus: >min -> NORMAL, <=min -> LOW, 0 -> OUT_OF_STOCK | **PASSED** | `MapperStatusHelpersUnitTest.computeStockStatus_ClassifiesLevels` | 0.001 |
| `TC-F054-02` | `UT-F054` | B | computeStockStatus: currentStock == minimumStock (5.00 vs 5) | **PASSED** | `MapperStatusHelpersUnitTest.computeStockStatus_BoundaryEqual_ReturnsLow` | 0.000 |
| `TC-F054-03` | `UT-F054` | N | toResponseWithStatus: active+null->EMPTY, active+ACTIVE->OCCUPIED, inactive->OUT_OF_SERVICE | **PASSED** | `MapperStatusHelpersUnitTest.toResponseWithStatus_DerivesRealtimeStatus` | 0.001 |
| `TC-F054-04` | `UT-F054` | N | toResponseWithStatus: isActive=false AND activeSession=ACTIVE | **PASSED** | `MapperStatusHelpersUnitTest.toResponseWithStatus_InactiveWithActiveSession_PrioritizesOutOfService` | 0.002 |
