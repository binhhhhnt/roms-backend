package com.roms.service.impl;

import com.roms.common.PageResponse;
import com.roms.dto.request.CancelExpenseRequest;
import com.roms.dto.request.CreateExpenseRequest;
import com.roms.dto.request.UpdateExpenseRequest;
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
import com.roms.security.SecurityUtils;
import com.roms.service.ExpenseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Slf4j
@Service
public class ExpenseServiceImpl implements ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;
    private final ExpenseMapper expenseMapper;

    public ExpenseServiceImpl(
            ExpenseRepository expenseRepository,
            UserRepository userRepository,
            ExpenseMapper expenseMapper) {
        this.expenseRepository = expenseRepository;
        this.userRepository = userRepository;
        this.expenseMapper = expenseMapper;
    }

    @Override
    @Transactional
    public ExpenseResponse createExpense(CreateExpenseRequest request) {
        Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));
        UserRole currentRole = SecurityUtils.getCurrentUserRole()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));

        if (currentRole == UserRole.CASHIER_STAFF) {
            LocalDate today = LocalDate.now();
            if (request.getExpenseDate() == null || !request.getExpenseDate().equals(today)) {
                throw new BusinessRuleException(
                        "EXPENSE_CASHIER_DATE_MUST_BE_TODAY",
                        "Cashier can only create expenses for today");
            }
        }

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found with id: " + currentUserId));

        Expense expense = expenseMapper.toEntity(request, currentUser);
        Expense savedExpense = expenseRepository.save(expense);

        log.info("Expense created with id: {} by user: {}", savedExpense.getId(), currentUser.getUsername());
        return expenseMapper.toResponse(savedExpense);
    }

    @Override
    @Transactional
    public ExpenseResponse updateExpense(Long id, UpdateExpenseRequest request) {
        Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));
        UserRole currentRole = SecurityUtils.getCurrentUserRole()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));

        Expense expense = expenseRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("EXPENSE_NOT_FOUND", "Expense not found with id: " + id));

        if (expense.getCancelledAt() != null) {
            throw new BusinessRuleException("EXPENSE_ALREADY_CANCELLED", "Expense has already been cancelled and cannot be updated");
        }

        if (currentRole == UserRole.CASHIER_STAFF) {
            if (expense.getCreatedBy() == null || !expense.getCreatedBy().getId().equals(currentUserId)) {
                throw new ForbiddenException(
                        "EXPENSE_EDIT_FORBIDDEN_NOT_CREATOR",
                        "You can only edit expenses created by yourself");
            }

            LocalDate today = LocalDate.now();
            if (expense.getCreatedAt() == null
                    || !expense.getCreatedAt().toLocalDate().equals(today)
                    || expense.getExpenseDate() == null
                    || !expense.getExpenseDate().equals(today)) {
                throw new BusinessRuleException(
                        "EXPENSE_EDIT_DATE_EXPIRED",
                        "Cashier can only edit expenses created for today");
            }

            if (request.getExpenseDate() == null || !request.getExpenseDate().equals(today)) {
                throw new BusinessRuleException(
                        "EXPENSE_CASHIER_DATE_MUST_BE_TODAY",
                        "Cashier can only set expense date to today");
            }
        }

        expenseMapper.updateEntity(expense, request);
        Expense updatedExpense = expenseRepository.save(expense);

        log.info("Expense updated with id: {}", updatedExpense.getId());
        return expenseMapper.toResponse(updatedExpense);
    }

    @Override
    @Transactional
    public ExpenseResponse cancelExpense(Long id, CancelExpenseRequest request) {
        Expense expense = expenseRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("EXPENSE_NOT_FOUND", "Expense not found with id: " + id));

        if (expense.getCancelledAt() != null) {
            throw new BusinessRuleException("EXPENSE_ALREADY_CANCELLED", "Expense has already been cancelled");
        }

        Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found with id: " + currentUserId));

        expense.setCancelledAt(LocalDateTime.now());
        expense.setCancelledBy(currentUser);
        expense.setCancelReason(request.getCancelReason());

        Expense cancelledExpense = expenseRepository.save(expense);
        log.info("Expense cancelled with id: {} by user: {}", cancelledExpense.getId(), currentUser.getUsername());

        return expenseMapper.toResponse(cancelledExpense);
    }

    @Override
    @Transactional(readOnly = true)
    public ExpenseResponse getExpenseById(Long id) {
        Expense expense = expenseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("EXPENSE_NOT_FOUND", "Expense not found with id: " + id));
        return expenseMapper.toResponse(expense);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ExpenseResponse> getExpenses(
            LocalDate startDate,
            LocalDate endDate,
            String status,
            Pageable pageable) {

        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BusinessRuleException("INVALID_DATE_RANGE", "startDate cannot be after endDate");
        }

        String normalizedStatus = null;
        if (status != null && !status.trim().isEmpty()) {
            normalizedStatus = status.trim().toUpperCase();
            if (!normalizedStatus.equals("ALL") && !normalizedStatus.equals("ACTIVE") && !normalizedStatus.equals("CANCELLED")) {
                throw new BusinessRuleException("INVALID_EXPENSE_STATUS_FILTER", "Invalid status filter. Allowed values: ALL, ACTIVE, CANCELLED");
            }
        }

        Page<Expense> page = expenseRepository.findFiltered(startDate, endDate, normalizedStatus, pageable);
        return PageResponse.from(page, expenseMapper::toResponse);
    }
}
