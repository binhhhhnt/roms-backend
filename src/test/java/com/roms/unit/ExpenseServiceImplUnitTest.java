package com.roms.unit;

import com.roms.dto.request.CancelExpenseRequest;
import com.roms.dto.response.ExpenseResponse;
import com.roms.entity.Expense;
import com.roms.entity.User;
import com.roms.enums.UserRole;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ForbiddenException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.mapper.ExpenseMapper;
import com.roms.repository.ExpenseRepository;
import com.roms.repository.UserRepository;
import com.roms.security.UserPrincipal;
import com.roms.service.impl.ExpenseServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceImplUnitTest {

    @Mock private ExpenseRepository expenseRepository;
    @Mock private UserRepository userRepository;

    private ExpenseServiceImpl expenseService;

    @BeforeEach
    void setUp() {
        expenseService = new ExpenseServiceImpl(expenseRepository, userRepository, new ExpenseMapper());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void mockAuth() {
        UserPrincipal p = new UserPrincipal(1L, "owner", "Password@123", "Owner", UserRole.OWNER, null, 1L, true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    @Test
    @DisplayName("UTCID01 (TC-F052-01) - Cancel active expense records cancelledAt, cancelledBy, and cancelReason")
    void cancelExpense_ActiveExpense_SetsCancellationFields() {
        mockAuth();
        User u = new User(); u.setId(1L); u.setUsername("owner");
        Expense exp = Expense.builder().id(10L).name("Electricity").amount(new BigDecimal("500")).expenseDate(LocalDate.now()).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(expenseRepository.findById(10L)).thenReturn(Optional.of(exp));
        when(expenseRepository.save(any(Expense.class))).thenAnswer(inv -> inv.getArgument(0));

        CancelExpenseRequest req = new CancelExpenseRequest();
        req.setCancelReason("Duplicate entry");

        ExpenseResponse res = expenseService.cancelExpense(10L, req);

        assertThat(res.getCancelledAt()).isNotNull();
        assertThat(res.getCancelReason()).isEqualTo("Duplicate entry");
    }

    @Test
    @DisplayName("UTCID02 (TC-F052-02) - Already cancelled expense throws BusinessRuleException")
    void cancelExpense_AlreadyCancelled_Throws() {
        mockAuth();
        Expense exp = Expense.builder().id(10L).cancelledAt(LocalDateTime.now()).build();

        when(expenseRepository.findById(10L)).thenReturn(Optional.of(exp));

        assertThatThrownBy(() -> expenseService.cancelExpense(10L, new CancelExpenseRequest()))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @DisplayName("UTCID03 (TC-F052-03) - Missing auth user or missing expense throws")
    void cancelExpense_MissingAuthOrExpense_Throws() {
        Expense exp = Expense.builder().id(10L).name("Electricity").build();
        when(expenseRepository.findById(10L)).thenReturn(Optional.of(exp));
        assertThatThrownBy(() -> expenseService.cancelExpense(10L, new CancelExpenseRequest()))
                .isInstanceOf(ForbiddenException.class);

        mockAuth();
        when(expenseRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> expenseService.cancelExpense(99L, new CancelExpenseRequest()))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
