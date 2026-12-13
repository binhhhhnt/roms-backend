package com.roms.unit;

import com.roms.dto.response.DashboardOverviewResponse;
import com.roms.enums.OrderStatus;
import com.roms.enums.ServiceSessionStatus;
import com.roms.exception.BusinessRuleException;
import com.roms.repository.*;
import com.roms.service.impl.DashboardServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceImplUnitTest {

    @Mock private OrderItemRepository orderItemRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private ExpenseRepository expenseRepository;
    @Mock private PurchaseRepository purchaseRepository;
    @Mock private ServiceSessionRepository sessionRepository;
    @Mock private IngredientRepository ingredientRepository;

    @InjectMocks
    private DashboardServiceImpl dashboardService;

    private void stubAllZeros() {
        when(orderItemRepository.sumRevenueBetweenDates(any(), any())).thenReturn(BigDecimal.ZERO);
        when(expenseRepository.sumActiveExpensesBetweenDates(any(), any())).thenReturn(BigDecimal.ZERO);
        when(purchaseRepository.sumPurchasesBetweenDates(any(), any())).thenReturn(BigDecimal.ZERO);
        when(orderRepository.countByStatusAndCreatedAtBetween(eq(OrderStatus.COMPLETED), any(), any())).thenReturn(0L);
        when(orderRepository.countByStatusAndCreatedAtBetween(eq(OrderStatus.CANCELLED), any(), any())).thenReturn(0L);
        when(sessionRepository.countByStatus(ServiceSessionStatus.ACTIVE)).thenReturn(0L);
        when(ingredientRepository.countLowStockIngredients()).thenReturn(0L);
    }

    @Test
    @DisplayName("UTCID01 (TC-F043-01) - Explicit date range computes netProfit and exact counts")
    void getOverview_ExplicitRange_ComputesNetProfit() {
        LocalDate start = LocalDate.of(2026, 3, 1);
        LocalDate end = LocalDate.of(2026, 3, 10);

        when(orderItemRepository.sumRevenueBetweenDates(any(), any())).thenReturn(new BigDecimal("1000"));
        when(expenseRepository.sumActiveExpensesBetweenDates(start, end)).thenReturn(new BigDecimal("300"));
        when(purchaseRepository.sumPurchasesBetweenDates(start, end)).thenReturn(new BigDecimal("200"));
        when(orderRepository.countByStatusAndCreatedAtBetween(eq(OrderStatus.COMPLETED), any(), any())).thenReturn(12L);
        when(orderRepository.countByStatusAndCreatedAtBetween(eq(OrderStatus.CANCELLED), any(), any())).thenReturn(1L);
        when(sessionRepository.countByStatus(ServiceSessionStatus.ACTIVE)).thenReturn(4L);
        when(ingredientRepository.countLowStockIngredients()).thenReturn(2L);

        DashboardOverviewResponse res = dashboardService.getOverview(start, end);

        assertThat(res.getTotalRevenue()).isEqualByComparingTo("1000");
        assertThat(res.getNetProfit()).isEqualByComparingTo("500");
        assertThat(res.getCompletedOrdersCount()).isEqualTo(12L);
        assertThat(res.getLowStockIngredientsCount()).isEqualTo(2L);
    }

    @Test
    @DisplayName("UTCID02 (TC-F043-02) - Null startDate and endDate defaults to [today-30, today]")
    void getOverview_NullDates_DefaultsTo30Days() {
        stubAllZeros();
        dashboardService.getOverview(null, null);

        LocalDate today = LocalDate.now();
        verify(expenseRepository).sumActiveExpensesBetweenDates(today.minusDays(30), today);
    }

    @Test
    @DisplayName("UTCID03 (TC-F043-03) - startDate after endDate throws BusinessRuleException")
    void getOverview_StartAfterEnd_Throws() {
        assertThatThrownBy(() -> dashboardService.getOverview(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 1)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F043-04) - Null BigDecimal sums coalesce to ZERO")
    void getOverview_NullSums_CoalesceToZero() {
        when(orderItemRepository.sumRevenueBetweenDates(any(), any())).thenReturn(null);
        when(expenseRepository.sumActiveExpensesBetweenDates(any(), any())).thenReturn(null);
        when(purchaseRepository.sumPurchasesBetweenDates(any(), any())).thenReturn(null);

        DashboardOverviewResponse res = dashboardService.getOverview(LocalDate.now(), LocalDate.now());

        assertThat(res.getTotalRevenue()).isEqualByComparingTo("0");
        assertThat(res.getNetProfit()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("UTCID05 (TC-F043-05) - Single-day range queries [00:00:00, 23:59:59.999999999]")
    void getOverview_SingleDay_QueriesFullDayRange() {
        stubAllZeros();
        LocalDate d = LocalDate.of(2026, 3, 15);
        dashboardService.getOverview(d, d);

        verify(orderItemRepository).sumRevenueBetweenDates(d.atStartOfDay(), d.atTime(LocalTime.MAX));
    }
}
