package com.roms.unit;

import com.roms.dto.request.ChangePasswordRequest;
import com.roms.dto.request.CreateUserRequest;
import com.roms.dto.request.UpdateUserRequest;
import com.roms.dto.request.UpdateUserStatusRequest;
import com.roms.dto.response.UserResponse;
import com.roms.entity.RestaurantTable;
import com.roms.entity.User;
import com.roms.enums.ServiceSessionStatus;
import com.roms.enums.UserRole;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.exception.UnauthorizedException;
import com.roms.mapper.UserMapper;
import com.roms.repository.RestaurantTableRepository;
import com.roms.repository.ServiceSessionRepository;
import com.roms.repository.UserRepository;
import com.roms.security.UserPrincipal;
import com.roms.service.RefreshTokenService;
import com.roms.service.impl.UserServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplUnitTest {

    @Mock private UserRepository userRepository;
    @Mock private RestaurantTableRepository tableRepository;
    @Mock private ServiceSessionRepository sessionRepository;
    @Mock private RefreshTokenService refreshTokenService;
    @Mock private PasswordEncoder passwordEncoder;

    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        userService = new UserServiceImpl(
                userRepository, tableRepository, sessionRepository,
                refreshTokenService, passwordEncoder, new UserMapper(sessionRepository)
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void mockAuth(Long userId, UserRole role) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(userId).username("admin").role(role).active(true).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );
    }

    @Test
    @DisplayName("UTCID01 (TC-F010-01) - Create staff user with normalized lowercase email")
    void createUser_StaffWithEmail_NormalizesAndSaves() {
        CreateUserRequest req = CreateUserRequest.builder()
                .username("staff1").password("123456").fullName("Staff One")
                .email(" Staff@Roms.VN ").role(UserRole.SERVICE_STAFF).tableId(null).build();
        when(userRepository.existsByUsername("staff1")).thenReturn(false);
        when(userRepository.existsByEmail("staff@roms.vn")).thenReturn(false);
        when(passwordEncoder.encode("123456")).thenReturn("enc");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0); u.setId(10L); return u;
        });

        UserResponse res = userService.createUser(req);

        assertThat(res.getId()).isEqualTo(10L);
        assertThat(res.getEmail()).isEqualTo("staff@roms.vn");
        assertThat(res.getIsActive()).isTrue();
    }

    @Test
    @DisplayName("UTCID02 (TC-F010-02) - Create TABLE_ACCOUNT with active unassigned table and blank email")
    void createUser_TableAccount_LinksTableAndNullsBlankEmail() {
        RestaurantTable table = new RestaurantTable();
        table.setId(5L); table.setTableCode("T05"); table.setIsActive(true);
        CreateUserRequest req = CreateUserRequest.builder()
                .username("t05").password("123456").fullName("Table 05")
                .email("   ").role(UserRole.TABLE_ACCOUNT).tableId(5L).build();
        when(userRepository.existsByUsername("t05")).thenReturn(false);
        when(tableRepository.findById(5L)).thenReturn(Optional.of(table));
        when(userRepository.findByTableId(5L)).thenReturn(Optional.empty());
        when(passwordEncoder.encode("123456")).thenReturn("enc");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse res = userService.createUser(req);

        assertThat(res.getEmail()).isNull();
        assertThat(res.getTableId()).isEqualTo(5L);
    }

    @Test
    @DisplayName("UTCID03 (TC-F010-03) - Duplicate username throws DUPLICATE_USERNAME")
    void createUser_DuplicateUsername_Throws() {
        CreateUserRequest req = CreateUserRequest.builder()
                .username("dup").password("123456").fullName("Dup").role(UserRole.OWNER).build();
        when(userRepository.existsByUsername("dup")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(req))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("DUPLICATE_USERNAME");
    }

    @Test
    @DisplayName("UTCID04 (TC-F010-04) - TABLE_ACCOUNT missing tableId throws TABLE_ID_REQUIRED")
    void createUser_TableAccountMissingTable_Throws() {
        CreateUserRequest req = CreateUserRequest.builder()
                .username("t1").password("123").fullName("T1").role(UserRole.TABLE_ACCOUNT).tableId(null).build();
        when(userRepository.existsByUsername("t1")).thenReturn(false);

        assertThatThrownBy(() -> userService.createUser(req))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("TABLE_ID_REQUIRED");
    }

    @Test
    @DisplayName("UTCID05 (TC-F010-05) - Staff role assigned a tableId throws INVALID_TABLE_ASSIGNMENT")
    void createUser_StaffWithTableId_Throws() {
        CreateUserRequest req = CreateUserRequest.builder()
                .username("o1").password("123").fullName("O1").role(UserRole.OWNER).tableId(5L).build();
        when(userRepository.existsByUsername("o1")).thenReturn(false);

        assertThatThrownBy(() -> userService.createUser(req))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("INVALID_TABLE_ASSIGNMENT");
    }

    @Test
    @DisplayName("UTCID01 (TC-F011-01) - Update fullName and email without password skips session revocation")
    void updateUser_NoPasswordChange_SkipsRevocation() {
        User existing = new User(); existing.setId(1L); existing.setEmail("old@roms.vn"); existing.setRole(UserRole.SERVICE_STAFF);
        UpdateUserRequest req = UpdateUserRequest.builder()
                .fullName("New Name").email("new@roms.vn").role(UserRole.SERVICE_STAFF).password("   ").build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(userRepository.existsByEmail("new@roms.vn")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse res = userService.updateUser(1L, req);

        assertThat(res.getFullName()).isEqualTo("New Name");
        verify(refreshTokenService, never()).revokeAllUserSessions(any());
    }

    @Test
    @DisplayName("UTCID02 (TC-F011-02) - Update with non-blank password encodes and revokes all sessions")
    void updateUser_WithPassword_RevokesAllSessions() {
        User existing = new User(); existing.setId(1L); existing.setRole(UserRole.SERVICE_STAFF);
        UpdateUserRequest req = UpdateUserRequest.builder()
                .fullName("Name").role(UserRole.SERVICE_STAFF).password(" newpass ").build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(passwordEncoder.encode("newpass")).thenReturn("enc");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        userService.updateUser(1L, req);

        verify(refreshTokenService).revokeAllUserSessions(1L);
    }

    @Test
    @DisplayName("UTCID03 (TC-F011-03) - TABLE_ACCOUNT keeping own tableId passes self-exclusion check")
    void updateUser_SameTableId_Succeeds() {
        RestaurantTable table = new RestaurantTable(); table.setId(5L); table.setIsActive(true);
        User existing = new User(); existing.setId(2L); existing.setRole(UserRole.TABLE_ACCOUNT); existing.setTable(table);
        UpdateUserRequest req = UpdateUserRequest.builder()
                .fullName("T5").role(UserRole.TABLE_ACCOUNT).tableId(5L).build();
        when(userRepository.findById(2L)).thenReturn(Optional.of(existing));
        when(tableRepository.findById(5L)).thenReturn(Optional.of(table));
        when(userRepository.findByTableId(5L)).thenReturn(Optional.of(existing));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse res = userService.updateUser(2L, req);

        assertThat(res.getTableId()).isEqualTo(5L);
    }

    @Test
    @DisplayName("UTCID04 (TC-F011-04) - Colliding email throws DUPLICATE_EMAIL")
    void updateUser_DuplicateEmail_Throws() {
        User existing = new User(); existing.setId(1L); existing.setEmail("a@roms.vn"); existing.setRole(UserRole.OWNER);
        UpdateUserRequest req = UpdateUserRequest.builder()
                .fullName("A").email("b@roms.vn").role(UserRole.OWNER).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(userRepository.existsByEmail("b@roms.vn")).thenReturn(true);

        assertThatThrownBy(() -> userService.updateUser(1L, req))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("DUPLICATE_EMAIL");
    }

    @Test
    @DisplayName("UTCID05 (TC-F011-05) - Inactive table allowed on updateUser (NEED CONFIRMATION)")
    void updateUser_InactiveTable_CurrentlyAllowed() {
        RestaurantTable inactiveTable = new RestaurantTable(); inactiveTable.setId(9L); inactiveTable.setIsActive(false);
        User existing = new User(); existing.setId(2L); existing.setRole(UserRole.TABLE_ACCOUNT);
        UpdateUserRequest req = UpdateUserRequest.builder()
                .fullName("T9").role(UserRole.TABLE_ACCOUNT).tableId(9L).build();
        when(userRepository.findById(2L)).thenReturn(Optional.of(existing));
        when(tableRepository.findById(9L)).thenReturn(Optional.of(inactiveTable));
        when(userRepository.findByTableId(9L)).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse res = userService.updateUser(2L, req);

        assertThat(res.getTableId()).isEqualTo(9L);
    }

    @Test
    @DisplayName("UTCID01 (TC-F012-01) - Deactivate another user revokes all sessions")
    void updateUserStatus_DeactivateOther_RevokesSessions() {
        mockAuth(1L, UserRole.OWNER);
        User target = new User(); target.setId(2L); target.setRole(UserRole.SERVICE_STAFF);
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(target));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse res = userService.updateUserStatus(2L, UpdateUserStatusRequest.builder().isActive(false).build());

        assertThat(res.getIsActive()).isFalse();
        verify(refreshTokenService).revokeAllUserSessions(2L);
    }

    @Test
    @DisplayName("UTCID02 (TC-F012-02) - Activate user skips self/session checks and revocation")
    void updateUserStatus_Activate_SkipsChecks() {
        mockAuth(1L, UserRole.OWNER);
        User target = new User(); target.setId(1L); target.setRole(UserRole.OWNER);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(target));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse res = userService.updateUserStatus(1L, UpdateUserStatusRequest.builder().isActive(true).build());

        assertThat(res.getIsActive()).isTrue();
        verify(refreshTokenService, never()).revokeAllUserSessions(any());
    }

    @Test
    @DisplayName("UTCID03 (TC-F012-03) - Self-deactivation throws CANNOT_DEACTIVATE_SELF")
    void updateUserStatus_SelfDeactivate_Throws() {
        mockAuth(1L, UserRole.OWNER);
        User target = new User(); target.setId(1L); target.setRole(UserRole.OWNER);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(target));

        assertThatThrownBy(() -> userService.updateUserStatus(1L, UpdateUserStatusRequest.builder().isActive(false).build()))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("CANNOT_DEACTIVATE_SELF");
    }

    @Test
    @DisplayName("UTCID04 (TC-F012-04) - Deactivating TABLE_ACCOUNT with ACTIVE session throws TABLE_HAS_ACTIVE_SESSION")
    void updateUserStatus_TableAccountActiveSession_Throws() {
        mockAuth(1L, UserRole.OWNER);
        RestaurantTable table = new RestaurantTable(); table.setId(5L);
        User target = new User(); target.setId(2L); target.setRole(UserRole.TABLE_ACCOUNT); target.setTable(table);
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(target));
        when(sessionRepository.existsByTableIdAndStatus(5L, ServiceSessionStatus.ACTIVE)).thenReturn(true);

        assertThatThrownBy(() -> userService.updateUserStatus(2L, UpdateUserStatusRequest.builder().isActive(false).build()))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("TABLE_HAS_ACTIVE_SESSION");
    }

    @Test
    @DisplayName("UTCID05 (TC-F012-05) - Deactivating TABLE_ACCOUNT with null table skips session check")
    void updateUserStatus_TableAccountNullTable_Deactivates() {
        mockAuth(1L, UserRole.OWNER);
        User target = new User(); target.setId(2L); target.setRole(UserRole.TABLE_ACCOUNT); target.setTable(null);
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(target));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse res = userService.updateUserStatus(2L, UpdateUserStatusRequest.builder().isActive(false).build());

        assertThat(res.getIsActive()).isFalse();
    }

    @Test
    @DisplayName("UTCID01 (TC-F013-01) - Valid current and distinct new password updates hash and revokes sessions")
    void changePassword_Valid_UpdatesAndRevokes() {
        mockAuth(1L, UserRole.OWNER);
        User user = new User(); user.setId(1L); user.setPasswordHash("oldHash");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("OldPass@123", "oldHash")).thenReturn(true);
        when(passwordEncoder.matches("NewPass@123", "oldHash")).thenReturn(false);
        when(passwordEncoder.encode("NewPass@123")).thenReturn("newHash");

        userService.changePassword(ChangePasswordRequest.builder().currentPassword("OldPass@123").newPassword("NewPass@123").build());

        assertThat(user.getPasswordHash()).isEqualTo("newHash");
        verify(refreshTokenService).revokeAllUserSessions(1L);
    }

    @Test
    @DisplayName("UTCID02 (TC-F013-02) - Unauthenticated caller throws UnauthorizedException")
    void changePassword_Unauthenticated_Throws() {
        assertThatThrownBy(() -> userService.changePassword(
                ChangePasswordRequest.builder().currentPassword("OldPass@123").newPassword("NewPass@123").build()))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("UTCID03 (TC-F013-03) - Wrong current password throws INVALID_CURRENT_PASSWORD")
    void changePassword_WrongCurrent_Throws() {
        mockAuth(1L, UserRole.OWNER);
        User user = new User(); user.setId(1L); user.setPasswordHash("oldHash");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("WrongPass@123", "oldHash")).thenReturn(false);

        assertThatThrownBy(() -> userService.changePassword(
                ChangePasswordRequest.builder().currentPassword("WrongPass@123").newPassword("NewPass@123").build()))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("INVALID_CURRENT_PASSWORD");
    }

    @Test
    @DisplayName("UTCID04 (TC-F013-04) - Identical new password throws PASSWORD_UNCHANGED")
    void changePassword_SamePassword_Throws() {
        mockAuth(1L, UserRole.OWNER);
        User user = new User(); user.setId(1L); user.setPasswordHash("oldHash");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("OldPass@123", "oldHash")).thenReturn(true);

        assertThatThrownBy(() -> userService.changePassword(
                ChangePasswordRequest.builder().currentPassword("OldPass@123").newPassword("OldPass@123").build()))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("PASSWORD_UNCHANGED");
    }

    @Test
    @DisplayName("UTCID05 (TC-F013-05) - Authenticated user missing in DB throws ResourceNotFoundException")
    void changePassword_UserMissing_ThrowsNotFound() {
        mockAuth(99L, UserRole.OWNER);
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.changePassword(
                ChangePasswordRequest.builder().currentPassword("OldPass@123").newPassword("NewPass@123").build()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private jakarta.validation.Validator dtoValidator() {
        return jakarta.validation.Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("UTCID06 (TC-F010-06) - CreateUserRequest missing required fields fail @NotBlank/@NotNull")
    void createUser_MissingRequiredDtoFields_Violations() {
        CreateUserRequest req = CreateUserRequest.builder()
                .username("").password("   ").fullName("").role(null).build();
        assertThat(dtoValidator().validate(req)).extracting(cv -> cv.getPropertyPath().toString())
                .contains("username", "password", "fullName", "role");
    }

    @Test
    @DisplayName("UTCID07 (TC-F010-07) - CreateUserRequest invalid email format fails @Email")
    void createUser_InvalidEmailFormat_Violation() {
        CreateUserRequest req = CreateUserRequest.builder()
                .username("staff01").password("123456").fullName("Nguyen Van A").email("not-an-email").role(UserRole.SERVICE_STAFF).build();
        assertThat(dtoValidator().validate(req)).extracting(cv -> cv.getPropertyPath().toString())
                .containsExactly("email");
    }

    @Test
    @DisplayName("UTCID08 (TC-F010-08) - CreateUserRequest username min-1 (2) fails and min (3) passes")
    void createUser_UsernameMinBoundary() {
        var v = dtoValidator();
        CreateUserRequest req = CreateUserRequest.builder()
                .username("ab").password("123456").fullName("Nguyen Van A").email("a@roms.vn").role(UserRole.SERVICE_STAFF).build();
        assertThat(v.validate(req)).hasSize(1);
        req.setUsername("abc");
        assertThat(v.validate(req)).isEmpty();
    }

    @Test
    @DisplayName("UTCID09 (TC-F010-09) - CreateUserRequest username max (50) passes and max+1 (51) fails")
    void createUser_UsernameMaxBoundary() {
        var v = dtoValidator();
        CreateUserRequest req = CreateUserRequest.builder()
                .username("a".repeat(50)).password("123456").fullName("Nguyen Van A").email("a@roms.vn").role(UserRole.SERVICE_STAFF).build();
        assertThat(v.validate(req)).isEmpty();
        req.setUsername("a".repeat(51));
        assertThat(v.validate(req)).hasSize(1);
    }

    @Test
    @DisplayName("UTCID10 (TC-F010-10) - CreateUserRequest password min-1 (5) fails and min (6) passes")
    void createUser_PasswordMinBoundary() {
        var v = dtoValidator();
        CreateUserRequest req = CreateUserRequest.builder()
                .username("staff01").password("12345").fullName("Nguyen Van A").email("a@roms.vn").role(UserRole.SERVICE_STAFF).build();
        assertThat(v.validate(req)).hasSize(1);
        req.setPassword("123456");
        assertThat(v.validate(req)).isEmpty();
    }

    @Test
    @DisplayName("UTCID11 (TC-F010-11) - CreateUserRequest fullName and email max+1 (256 chars) fail @Size")
    void createUser_FullNameAndEmailMaxPlus1_Fail() {
        CreateUserRequest req = CreateUserRequest.builder()
                .username("staff01").password("123456").fullName("a".repeat(256))
                .email("a".repeat(250) + "@a.com").role(UserRole.SERVICE_STAFF).build();
        assertThat(dtoValidator().validate(req)).extracting(cv -> cv.getPropertyPath().toString())
                .contains("fullName", "email");
    }
}
