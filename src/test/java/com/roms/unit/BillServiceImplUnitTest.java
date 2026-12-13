package com.roms.unit;

import com.roms.dto.request.CheckoutBillRequest;
import com.roms.dto.request.PaymentItemDto;
import com.roms.dto.response.BillPreviewResponse;
import com.roms.dto.response.BillResponse;
import com.roms.entity.*;
import com.roms.enums.*;
import com.roms.exception.BusinessRuleException;
import com.roms.repository.*;
import com.roms.security.UserPrincipal;
import com.roms.service.RestaurantSettingService;
import com.roms.service.impl.BillServiceImpl;
import com.roms.websocket.StompEventPublisher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BillServiceImplUnitTest {

    @Mock private BillRepository billRepository;
    @Mock private ServiceSessionRepository sessionRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private PromotionRepository promotionRepository;
    @Mock private UserRepository userRepository;
    @Mock private RestaurantSettingService settingService;
    @Mock private StompEventPublisher stompEventPublisher;

    @InjectMocks
    private BillServiceImpl billService;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void mockAuth() {
        UserPrincipal p = new UserPrincipal(1L, "staff", "Password@123", "Staff", UserRole.SERVICE_STAFF, null, 1L, true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    private ServiceSession activeSession() {
        RestaurantTable table = new RestaurantTable();
        table.setId(10L);
        table.setTableCode("T10");
        ServiceSession s = new ServiceSession();
        s.setId(100L);
        s.setSessionCode("SES-100");
        s.setTable(table);
        s.setStatus(ServiceSessionStatus.ACTIVE);
        s.setOpenedAt(LocalDateTime.now().minusHours(1));
        return s;
    }

    private OrderItem completedItem(Long id, String price, int qty, int returned, String taxRate) {
        MenuItem mi = new MenuItem();
        mi.setId(id);
        mi.setName("Dish " + id);
        return OrderItem.builder()
                .id(id)
                .menuItem(mi)
                .unitPrice(new BigDecimal(price))
                .quantity(qty)
                .returnedQuantity(returned)
                .taxRate(new BigDecimal(taxRate))
                .isVatInclusive(false)
                .status(OrderItemStatus.COMPLETED)
                .build();
    }

    // ==================== UT-F035: getBillPreview ====================

    @Test
    @DisplayName("UTCID01 (TC-F035-01) - Preview computes grouped sorted VAT taxes and eligible promos")
    void getBillPreview_VatExcludedMixedRates_ComputesGroupedTaxes() {
        ServiceSession session = activeSession();
        OrderItem i1 = completedItem(1L, "100.00", 1, 0, "10.00");
        OrderItem i2 = completedItem(2L, "50.00", 2, 0, "8.00");

        Promotion eligible = Promotion.builder()
                .id(1L).code("SAVE10").name("Save 10%").discountType(DiscountType.PERCENT)
                .discountValue(new BigDecimal("10")).isActive(true).isDeleted(false)
                .startDate(LocalDate.now().minusDays(1)).endDate(LocalDate.now().plusDays(1))
                .maxUses(10).build();

        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(session));
        when(orderItemRepository.findAllBySessionIdWithMenuItem(100L)).thenReturn(List.of(i1, i2));
        when(settingService.isMenuPriceIncludesVat()).thenReturn(false);
        when(promotionRepository.findValidPromotions(any(LocalDate.class))).thenReturn(List.of(eligible));
        when(promotionRepository.countUsedBills(1L)).thenReturn(2L);

        BillPreviewResponse res = billService.getBillPreview(100L);

        assertThat(res.getSubtotal()).isEqualByComparingTo("200.00");
        assertThat(res.getTaxBreakdowns()).hasSize(2);
        assertThat(res.getTaxBreakdowns().get(0).getRate()).isEqualByComparingTo("8.00");
        assertThat(res.getTaxBreakdowns().get(1).getRate()).isEqualByComparingTo("10.00");
        assertThat(res.getTotalTax()).isEqualByComparingTo("18.00");
        assertThat(res.getAmountBeforeDiscount()).isEqualByComparingTo("218.00");
        assertThat(res.getAvailablePromotions()).hasSize(1);
    }

    @Test
    @DisplayName("UTCID02 (TC-F035-02) - menuPriceIncludesVat=true returns empty taxBreakdowns and totalTax=0")
    void getBillPreview_VatIncluded_ZeroTax() {
        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(activeSession()));
        when(orderItemRepository.findAllBySessionIdWithMenuItem(100L)).thenReturn(List.of(completedItem(1L, "100.00", 1, 0, "10.00")));
        when(settingService.isMenuPriceIncludesVat()).thenReturn(true);
        when(promotionRepository.findValidPromotions(any())).thenReturn(List.of());

        BillPreviewResponse res = billService.getBillPreview(100L);

        assertThat(res.getTaxBreakdowns()).isEmpty();
        assertThat(res.getTotalTax()).isEqualByComparingTo("0");
        assertThat(res.getAmountBeforeDiscount()).isEqualByComparingTo("100.00");
    }

    @Test
    @DisplayName("UTCID03 (TC-F035-03) - Closed session or unfinished items throws")
    void getBillPreview_ClosedOrUnfinished_Throws() {
        ServiceSession closed = activeSession();
        closed.setStatus(ServiceSessionStatus.CLOSED);
        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(closed));
        assertThatThrownBy(() -> billService.getBillPreview(100L))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "SESSION_NOT_ACTIVE");

        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(activeSession()));
        OrderItem pending = completedItem(1L, "50.00", 1, 0, "8.00");
        pending.setStatus(OrderItemStatus.PENDING);
        when(orderItemRepository.findAllBySessionIdWithMenuItem(100L)).thenReturn(List.of(pending));
        assertThatThrownBy(() -> billService.getBillPreview(100L))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "SESSION_HAS_UNFINISHED_ITEMS");
    }

    @Test
    @DisplayName("UTCID04 (TC-F035-04) - Exhausted promotion and fully returned item excluded")
    void getBillPreview_ExhaustedPromoAndFullyReturnedItem_Excluded() {
        Promotion exhausted = Promotion.builder().id(1L).code("MAX").maxUses(5).build();
        OrderItem fullyReturned = completedItem(1L, "50.00", 2, 2, "8.00");

        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(activeSession()));
        when(orderItemRepository.findAllBySessionIdWithMenuItem(100L)).thenReturn(List.of(fullyReturned));
        when(settingService.isMenuPriceIncludesVat()).thenReturn(false);
        when(promotionRepository.findValidPromotions(any())).thenReturn(List.of(exhausted));
        when(promotionRepository.countUsedBills(1L)).thenReturn(5L);

        BillPreviewResponse res = billService.getBillPreview(100L);

        assertThat(res.getItems()).isEmpty();
        assertThat(res.getAvailablePromotions()).isEmpty();
    }

    @Test
    @DisplayName("UTCID05 (TC-F035-05) - All items cancelled returns subtotal=0 and totalTax=0")
    void getBillPreview_AllCancelled_ReturnsZeros() {
        OrderItem cancelled = completedItem(1L, "50.00", 1, 0, "8.00");
        cancelled.setStatus(OrderItemStatus.CANCELLED);
        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(activeSession()));
        when(orderItemRepository.findAllBySessionIdWithMenuItem(100L)).thenReturn(List.of(cancelled));
        when(settingService.isMenuPriceIncludesVat()).thenReturn(false);
        when(promotionRepository.findValidPromotions(any())).thenReturn(List.of());

        BillPreviewResponse res = billService.getBillPreview(100L);

        assertThat(res.getSubtotal()).isEqualByComparingTo("0");
        assertThat(res.getTotalTax()).isEqualByComparingTo("0");
    }

    // ==================== UT-F036: checkout ====================

    private CheckoutBillRequest checkoutReq(String promoCode, PaymentItemDto... payments) {
        CheckoutBillRequest req = new CheckoutBillRequest();
        req.setPromotionCode(promoCode);
        req.setPayments(List.of(payments));
        return req;
    }

    private PaymentItemDto pay(PaymentMethod method, String amount) {
        PaymentItemDto p = new PaymentItemDto();
        p.setPaymentMethod(method);
        p.setAmount(new BigDecimal(amount));
        return p;
    }

    @Test
    @DisplayName("UTCID01 (TC-F036-01) - Valid checkout without promo and exact CASH payment")
    void checkout_NoPromoExactCash_GeneratesBillAndClosesSession() {
        mockAuth();
        User u = new User(); u.setId(1L); u.setFullName("Staff");
        ServiceSession session = activeSession();
        Order openOrder = new Order(); openOrder.setId(50L); openOrder.setStatus(OrderStatus.COOKING);

        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(sessionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(session));
        when(billRepository.findByServiceSessionId(100L)).thenReturn(Optional.empty());
        when(orderItemRepository.findAllBySessionIdWithMenuItem(100L)).thenReturn(List.of(completedItem(1L, "100.00", 1, 0, "8.00")));
        when(settingService.isMenuPriceIncludesVat()).thenReturn(false);
        when(billRepository.findMaxSequenceForDate(anyString())).thenReturn(0);
        when(billRepository.save(any(Bill.class))).thenAnswer(inv -> {
            Bill b = inv.getArgument(0);
            b.setId(900L);
            return b;
        });
        when(orderRepository.findByServiceSessionId(100L)).thenReturn(List.of(openOrder));

        BillResponse res = billService.checkout(100L, checkoutReq(null, pay(PaymentMethod.CASH, "108.00")));

        assertThat(res.getBillCode()).endsWith("-0001");
        assertThat(res.getTotalAmount()).isEqualByComparingTo("108.00");
        assertThat(session.getStatus()).isEqualTo(ServiceSessionStatus.CLOSED);
        assertThat(openOrder.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        verify(stompEventPublisher, times(3)).publishAfterCommit(anyString(), any());
    }

    @Test
    @DisplayName("UTCID02 (TC-F036-02) - Checkout with trimmed lowercase PERCENT promo and split payments")
    void checkout_PercentPromoSplitPayments_ComputesDiscountAndReconciles() {
        mockAuth();
        User u = new User(); u.setId(1L); u.setFullName("Staff");
        ServiceSession session = activeSession();
        Promotion promo = Promotion.builder()
                .id(7L).code("SALE10").name("Sale 10%").discountType(DiscountType.PERCENT)
                .discountValue(new BigDecimal("10")).isActive(true).isDeleted(false)
                .startDate(LocalDate.now().minusDays(1)).endDate(LocalDate.now().plusDays(1))
                .maxUses(null).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(sessionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(session));
        when(billRepository.findByServiceSessionId(100L)).thenReturn(Optional.empty());
        when(orderItemRepository.findAllBySessionIdWithMenuItem(100L)).thenReturn(List.of(completedItem(1L, "100.00", 1, 0, "8.00")));
        when(settingService.isMenuPriceIncludesVat()).thenReturn(true);
        when(promotionRepository.findByCodeAndIsDeletedFalse("SALE10")).thenReturn(Optional.of(promo));
        when(billRepository.findMaxSequenceForDate(anyString())).thenReturn(5);
        when(billRepository.save(any(Bill.class))).thenAnswer(inv -> {
            Bill b = inv.getArgument(0);
            b.setId(901L);
            return b;
        });
        when(orderRepository.findByServiceSessionId(100L)).thenReturn(List.of());

        BillResponse res = billService.checkout(100L, checkoutReq(" sale10 ",
                pay(PaymentMethod.CASH, "50.00"), pay(PaymentMethod.BANK_TRANSFER, "40.00")));

        assertThat(res.getDiscountAmount()).isEqualByComparingTo("10.00");
        assertThat(res.getTotalAmount()).isEqualByComparingTo("90.00");
        assertThat(res.getPayments()).hasSize(2);
    }

    @Test
    @DisplayName("UTCID03 (TC-F036-03) - Unfinished items, empty bill, or payment mismatch throws")
    void checkout_UnfinishedEmptyOrPaymentMismatch_Throws() {
        mockAuth();
        User u = new User(); u.setId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(sessionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(activeSession()));
        when(billRepository.findByServiceSessionId(100L)).thenReturn(Optional.empty());

        OrderItem cooking = completedItem(1L, "100.00", 1, 0, "8.00");
        cooking.setStatus(OrderItemStatus.COOKING);
        when(orderItemRepository.findAllBySessionIdWithMenuItem(100L)).thenReturn(List.of(cooking));
        assertThatThrownBy(() -> billService.checkout(100L, checkoutReq(null, pay(PaymentMethod.CASH, "100.00"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "SESSION_HAS_UNFINISHED_ITEMS");

        OrderItem cancelled = completedItem(1L, "100.00", 1, 0, "8.00");
        cancelled.setStatus(OrderItemStatus.CANCELLED);
        when(orderItemRepository.findAllBySessionIdWithMenuItem(100L)).thenReturn(List.of(cancelled));
        assertThatThrownBy(() -> billService.checkout(100L, checkoutReq(null, pay(PaymentMethod.CASH, "0.00"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "EMPTY_BILL");

        when(orderItemRepository.findAllBySessionIdWithMenuItem(100L)).thenReturn(List.of(completedItem(1L, "100.00", 1, 0, "8.00")));
        when(settingService.isMenuPriceIncludesVat()).thenReturn(true);
        assertThatThrownBy(() -> billService.checkout(100L, checkoutReq(null, pay(PaymentMethod.CASH, "99.00"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "PAYMENT_AMOUNT_MISMATCH");
    }

    @Test
    @DisplayName("UTCID04 (TC-F036-04) - Invalid, inactive, not-started, expired, or maxed-out promo throws")
    void checkout_InvalidPromotionStates_Throw() {
        mockAuth();
        User u = new User(); u.setId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(sessionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(activeSession()));
        when(billRepository.findByServiceSessionId(100L)).thenReturn(Optional.empty());
        when(orderItemRepository.findAllBySessionIdWithMenuItem(100L)).thenReturn(List.of(completedItem(1L, "100.00", 1, 0, "8.00")));
        when(settingService.isMenuPriceIncludesVat()).thenReturn(true);

        when(promotionRepository.findByCodeAndIsDeletedFalse("MISSING")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> billService.checkout(100L, checkoutReq("MISSING", pay(PaymentMethod.CASH, "100.00"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_PROMOTION_CODE");

        Promotion inactive = Promotion.builder().id(1L).code("OFF").isActive(false).build();
        when(promotionRepository.findByCodeAndIsDeletedFalse("OFF")).thenReturn(Optional.of(inactive));
        assertThatThrownBy(() -> billService.checkout(100L, checkoutReq("OFF", pay(PaymentMethod.CASH, "100.00"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "PROMOTION_INACTIVE");

        Promotion future = Promotion.builder().id(2L).code("FUT").isActive(true).startDate(LocalDate.now().plusDays(1)).endDate(LocalDate.now().plusDays(5)).build();
        when(promotionRepository.findByCodeAndIsDeletedFalse("FUT")).thenReturn(Optional.of(future));
        assertThatThrownBy(() -> billService.checkout(100L, checkoutReq("FUT", pay(PaymentMethod.CASH, "100.00"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "PROMOTION_NOT_STARTED");

        Promotion expired = Promotion.builder().id(3L).code("EXP").isActive(true).startDate(LocalDate.now().minusDays(5)).endDate(LocalDate.now().minusDays(1)).build();
        when(promotionRepository.findByCodeAndIsDeletedFalse("EXP")).thenReturn(Optional.of(expired));
        assertThatThrownBy(() -> billService.checkout(100L, checkoutReq("EXP", pay(PaymentMethod.CASH, "100.00"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "PROMOTION_EXPIRED");

        Promotion maxed = Promotion.builder().id(4L).code("MAX").isActive(true).startDate(LocalDate.now().minusDays(1)).endDate(LocalDate.now().plusDays(1)).maxUses(5).build();
        when(promotionRepository.findByCodeAndIsDeletedFalse("MAX")).thenReturn(Optional.of(maxed));
        when(promotionRepository.findByIdForUpdate(4L)).thenReturn(Optional.of(maxed));
        when(promotionRepository.countUsedBills(4L)).thenReturn(5L);
        assertThatThrownBy(() -> billService.checkout(100L, checkoutReq("MAX", pay(PaymentMethod.CASH, "100.00"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "PROMOTION_MAX_USES_REACHED");
    }

    @Test
    @DisplayName("UTCID05 (TC-F036-05) - FIXED_AMOUNT promo > amountBeforeDiscount caps at total=0 on boundary dates")
    void checkout_FixedPromoExceedsTotalOnBoundaryDates_CapsAtZero() {
        mockAuth();
        User u = new User(); u.setId(1L); u.setFullName("Staff");
        ServiceSession session = activeSession();
        LocalDate today = LocalDate.now();
        Promotion promo = Promotion.builder()
                .id(8L).code("BIG500").name("Big 500").discountType(DiscountType.FIXED_AMOUNT)
                .discountValue(new BigDecimal("500.00")).isActive(true).isDeleted(false)
                .startDate(today).endDate(today).maxUses(null).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(sessionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(session));
        when(billRepository.findByServiceSessionId(100L)).thenReturn(Optional.empty());
        when(orderItemRepository.findAllBySessionIdWithMenuItem(100L)).thenReturn(List.of(completedItem(1L, "100.00", 1, 0, "8.00")));
        when(settingService.isMenuPriceIncludesVat()).thenReturn(true);
        when(promotionRepository.findByCodeAndIsDeletedFalse("BIG500")).thenReturn(Optional.of(promo));
        when(billRepository.findMaxSequenceForDate(anyString())).thenReturn(0);
        when(billRepository.save(any(Bill.class))).thenAnswer(inv -> {
            Bill b = inv.getArgument(0);
            b.setId(902L);
            return b;
        });
        when(orderRepository.findByServiceSessionId(100L)).thenReturn(List.of());

        BillResponse res = billService.checkout(100L, checkoutReq("BIG500", pay(PaymentMethod.CASH, "0.00")));

        assertThat(res.getDiscountAmount()).isEqualByComparingTo("100.00");
        assertThat(res.getTotalAmount()).isEqualByComparingTo("0.00");
    }
}
