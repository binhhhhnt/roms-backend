package com.roms.service;

import com.roms.dto.request.UpdateOrderItemStatusRequest;
import com.roms.dto.response.KitchenOrderResponse;
import com.roms.dto.response.OrderItemResponse;
import com.roms.entity.MenuItem;
import com.roms.entity.Order;
import com.roms.entity.OrderItem;
import com.roms.entity.ServiceSession;
import com.roms.enums.OrderItemStatus;
import com.roms.enums.OrderStatus;
import com.roms.enums.UserRole;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ForbiddenException;
import com.roms.repository.OrderItemRepository;
import com.roms.repository.OrderRepository;
import com.roms.security.UserPrincipal;
import com.roms.service.impl.KitchenServiceImpl;
import com.roms.websocket.OrderEventPublisher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KitchenServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private OrderEventPublisher orderEventPublisher;

    @Mock
    private com.roms.service.PrinterService printerService;

    @InjectMocks
    private KitchenServiceImpl kitchenService;

    private Order testOrder;
    private OrderItem testItem1;
    private OrderItem testItem2;

    @BeforeEach
    void setUp() {
        ServiceSession session = ServiceSession.builder()
                .id(100L)
                .build();

        testOrder = Order.builder()
                .id(10L)
                .serviceSession(session)
                .status(OrderStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        MenuItem pho = MenuItem.builder()
                .id(1L)
                .name("Phở Bò Tái Nạm")
                .price(BigDecimal.valueOf(65000))
                .build();

        testItem1 = OrderItem.builder()
                .id(101L)
                .order(testOrder)
                .menuItem(pho)
                .quantity(1)
                .unitPrice(BigDecimal.valueOf(65000))
                .status(OrderItemStatus.PENDING)
                .build();

        testItem2 = OrderItem.builder()
                .id(102L)
                .order(testOrder)
                .menuItem(pho)
                .quantity(1)
                .unitPrice(BigDecimal.valueOf(65000))
                .status(OrderItemStatus.PENDING)
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(UserRole role) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(5L)
                .username("chef")
                .role(role)
                .active(true)
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @Test
    @DisplayName("cookAll: advances PENDING order and all PENDING items to COOKING")
    void shouldCookAllPendingItemsSuccessfully() {
        authenticate(UserRole.KITCHEN_STAFF);
        testOrder.setStatus(OrderStatus.PENDING);
        testItem1.setStatus(OrderItemStatus.PENDING);
        testItem2.setStatus(OrderItemStatus.PENDING);

        when(orderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testOrder));
        when(orderRepository.save(any(Order.class))).thenAnswer(i -> i.getArgument(0));
        when(orderItemRepository.findByOrderIdWithMenuItem(10L)).thenReturn(List.of(testItem1, testItem2));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(i -> i.getArgument(0));

        KitchenOrderResponse response = kitchenService.cookAll(10L);

        assertThat(response).isNotNull();
        assertThat(testOrder.getStatus()).isEqualTo(OrderStatus.COOKING);
        assertThat(testItem1.getStatus()).isEqualTo(OrderItemStatus.COOKING);
        assertThat(testItem2.getStatus()).isEqualTo(OrderItemStatus.COOKING);
        verify(orderEventPublisher, times(2)).publishOrderItemStatusChanged(any(), eq(OrderItemStatus.PENDING), eq(OrderItemStatus.COOKING));
        verify(orderEventPublisher).publishOrderStatusChanged(testOrder, OrderStatus.PENDING, OrderStatus.COOKING);
    }

    @Test
    @DisplayName("readyAll: transitions all COOKING items to READY and emits ready alerts")
    void shouldReadyAllCookingItemsSuccessfully() {
        authenticate(UserRole.KITCHEN_STAFF);
        testOrder.setStatus(OrderStatus.COOKING);
        testItem1.setStatus(OrderItemStatus.COOKING);
        testItem2.setStatus(OrderItemStatus.COOKING);

        when(orderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByOrderIdWithMenuItem(10L)).thenReturn(List.of(testItem1, testItem2));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(i -> i.getArgument(0));

        KitchenOrderResponse response = kitchenService.readyAll(10L);

        assertThat(response).isNotNull();
        assertThat(testItem1.getStatus()).isEqualTo(OrderItemStatus.READY);
        assertThat(testItem2.getStatus()).isEqualTo(OrderItemStatus.READY);
        verify(orderEventPublisher, times(2)).publishOrderItemStatusChanged(any(), eq(OrderItemStatus.COOKING), eq(OrderItemStatus.READY));
        verify(orderEventPublisher, times(2)).publishDishReady(any());
    }

    @Test
    @DisplayName("getKitchenOrders: returns FIFO ordered list")
    void shouldReturnFifoOrders() {
        authenticate(UserRole.KITCHEN_STAFF);
        when(orderRepository.findKitchenOrdersFifo(OrderStatus.PENDING)).thenReturn(List.of(testOrder));
        when(orderItemRepository.findByOrderIdWithMenuItem(10L)).thenReturn(List.of(testItem1, testItem2));

        List<KitchenOrderResponse> list = kitchenService.getKitchenOrders(OrderStatus.PENDING);

        assertThat(list).hasSize(1);
        verify(orderRepository).findKitchenOrdersFifo(OrderStatus.PENDING);
    }

    @Test
    @DisplayName("updateOrderItemStatus: PENDING -> COOKING advances parent order from PENDING to COOKING")
    void shouldAdvanceParentOrderToCookingWhenItemStartsCooking() {
        authenticate(UserRole.KITCHEN_STAFF);

        when(orderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(testItem1));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(orderItemRepository.findByOrderId(10L)).thenReturn(List.of(testItem1, testItem2));

        OrderItemResponse response = kitchenService.updateOrderItemStatus(10L, 101L,
                new UpdateOrderItemStatusRequest(OrderItemStatus.COOKING));

        assertThat(response.getStatus()).isEqualTo(OrderItemStatus.COOKING);
        assertThat(testOrder.getStatus()).isEqualTo(OrderStatus.COOKING);
        verify(orderRepository).save(testOrder);
    }

    @Test
    @DisplayName("updateOrderItemStatus: COOKING -> READY transitions successfully and emits dish ready")
    void shouldTransitionCookingToReady() {
        authenticate(UserRole.KITCHEN_STAFF);
        testItem1.setStatus(OrderItemStatus.COOKING);
        testOrder.setStatus(OrderStatus.COOKING);

        when(orderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(testItem1));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(orderItemRepository.findByOrderId(10L)).thenReturn(List.of(testItem1, testItem2));

        OrderItemResponse response = kitchenService.updateOrderItemStatus(10L, 101L,
                new UpdateOrderItemStatusRequest(OrderItemStatus.READY));

        assertThat(response.getStatus()).isEqualTo(OrderItemStatus.READY);
        verify(orderEventPublisher).publishDishReady(testItem1);
    }

    @Test
    @DisplayName("updateOrderItemStatus: READY -> COMPLETED by SERVICE_STAFF completes order when all items done")
    void shouldAutoCompleteOrderWhenAllNonCancelledItemsAreCompleted() {
        authenticate(UserRole.SERVICE_STAFF);
        testItem1.setStatus(OrderItemStatus.READY);
        testItem2.setStatus(OrderItemStatus.COMPLETED); // Item 2 already completed
        testOrder.setStatus(OrderStatus.COOKING);

        when(orderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(testItem1));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(invocation -> {
            OrderItem i = invocation.getArgument(0);
            i.setStatus(OrderItemStatus.COMPLETED);
            return i;
        });
        when(orderItemRepository.findByOrderId(10L)).thenReturn(List.of(testItem1, testItem2));

        OrderItemResponse response = kitchenService.updateOrderItemStatus(10L, 101L,
                new UpdateOrderItemStatusRequest(OrderItemStatus.COMPLETED));

        assertThat(response.getStatus()).isEqualTo(OrderItemStatus.COMPLETED);
        // Parent order must automatically transition to COMPLETED!
        assertThat(testOrder.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        verify(orderRepository).save(testOrder);
    }

    @Test
    @DisplayName("updateOrderItemStatus: throws 403 Forbidden if SERVICE_STAFF tries to start cooking")
    void shouldThrowForbiddenWhenServiceStaffStartsCooking() {
        authenticate(UserRole.SERVICE_STAFF);

        when(orderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(testItem1));

        assertThatThrownBy(() -> kitchenService.updateOrderItemStatus(10L, 101L,
                new UpdateOrderItemStatusRequest(OrderItemStatus.COOKING)))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("Only KITCHEN_STAFF or OWNER can start cooking");
    }

    @Test
    @DisplayName("updateOrderItemStatus: throws 403 Forbidden if KITCHEN_STAFF tries to complete an item (READY -> COMPLETED)")
    void shouldThrowForbiddenWhenKitchenStaffCompletesItem() {
        authenticate(UserRole.KITCHEN_STAFF);
        testItem1.setStatus(OrderItemStatus.READY);

        when(orderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(testItem1));

        assertThatThrownBy(() -> kitchenService.updateOrderItemStatus(10L, 101L,
                new UpdateOrderItemStatusRequest(OrderItemStatus.COMPLETED)))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("Only SERVICE_STAFF, CASHIER_STAFF, or OWNER can mark an item COMPLETED");
    }

    @Test
    @DisplayName("updateOrderItemStatus: throws 409 Conflict on invalid transition (e.g. PENDING -> COMPLETED)")
    void shouldThrowConflictOnInvalidTransition() {
        authenticate(UserRole.KITCHEN_STAFF);

        when(orderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(testItem1));

        assertThatThrownBy(() -> kitchenService.updateOrderItemStatus(10L, 101L,
                new UpdateOrderItemStatusRequest(OrderItemStatus.COMPLETED)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Invalid status transition from PENDING to COMPLETED");
    }

    @Test
    @DisplayName("updateOrderItemStatus: mixed order with 1 COMPLETED and 1 CANCELLED -> parent order completes")
    void shouldAutoCompleteOrderWithMixedCompletedAndCancelledItems() {
        authenticate(UserRole.SERVICE_STAFF);
        testItem1.setStatus(OrderItemStatus.READY);
        testItem2.setStatus(OrderItemStatus.CANCELLED);
        testOrder.setStatus(OrderStatus.COOKING);

        when(orderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(testItem1));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(invocation -> {
            OrderItem i = invocation.getArgument(0);
            i.setStatus(OrderItemStatus.COMPLETED);
            return i;
        });
        when(orderItemRepository.findByOrderId(10L)).thenReturn(List.of(testItem1, testItem2));

        OrderItemResponse response = kitchenService.updateOrderItemStatus(10L, 101L,
                new UpdateOrderItemStatusRequest(OrderItemStatus.COMPLETED));

        assertThat(response.getStatus()).isEqualTo(OrderItemStatus.COMPLETED);
        // Because item 2 was CANCELLED and item 1 is COMPLETED, all active items are done -> order COMPLETED
        assertThat(testOrder.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        verify(orderRepository).save(testOrder);
    }

    @Test
    @DisplayName("updateOrderItemStatus: throws 409 Conflict on invalid backward transition (READY -> COOKING)")
    void shouldThrowConflictOnBackwardTransition() {
        authenticate(UserRole.KITCHEN_STAFF);
        testItem1.setStatus(OrderItemStatus.READY);

        when(orderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(testItem1));

        assertThatThrownBy(() -> kitchenService.updateOrderItemStatus(10L, 101L,
                new UpdateOrderItemStatusRequest(OrderItemStatus.COOKING)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Invalid status transition from READY to COOKING");
    }

    @Test
    @DisplayName("updateOrderItemStatus: partial READY splits COOKING item into remaining COOKING + new READY row")
    void shouldSplitCookingItemOnPartialReady() {
        authenticate(UserRole.KITCHEN_STAFF);
        testOrder.setStatus(OrderStatus.COOKING);
        testItem1.setStatus(OrderItemStatus.COOKING);
        testItem1.setQuantity(5);

        when(orderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(testItem1));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(invocation -> {
            OrderItem saved = invocation.getArgument(0);
            if (saved.getId() == null) {
                saved.setId(999L);
            }
            return saved;
        });

        OrderItemResponse response = kitchenService.updateOrderItemStatus(10L, 101L,
                new UpdateOrderItemStatusRequest(OrderItemStatus.READY, 3));

        assertThat(response.getId()).isEqualTo(999L);
        assertThat(response.getStatus()).isEqualTo(OrderItemStatus.READY);
        assertThat(response.getQuantity()).isEqualTo(3);
        assertThat(testItem1.getStatus()).isEqualTo(OrderItemStatus.COOKING);
        assertThat(testItem1.getQuantity()).isEqualTo(2);

        verify(orderEventPublisher).publishDishReady(argThat(i -> i.getId().equals(999L) && i.getQuantity() == 3));
        verify(printerService).printKitchenReadyTicket(10L, List.of(999L));
    }

    @Test
    @DisplayName("updateOrderItemStatus: throws 409 INVALID_READY_QUANTITY when quantity exceeds current COOKING quantity")
    void shouldThrowWhenPartialReadyQuantityExceedsAvailable() {
        authenticate(UserRole.KITCHEN_STAFF);
        testItem1.setStatus(OrderItemStatus.COOKING);
        testItem1.setQuantity(2);

        when(orderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(testItem1));

        assertThatThrownBy(() -> kitchenService.updateOrderItemStatus(10L, 101L,
                new UpdateOrderItemStatusRequest(OrderItemStatus.READY, 3)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Số lượng báo xong");
    }

    @Test
    @DisplayName("rejectCancelRequest: clears PENDING cancel request and publishes CANCEL_REQUEST_REJECTED")
    void shouldRejectCancelRequest() {
        authenticate(UserRole.KITCHEN_STAFF);
        testItem1.setStatus(OrderItemStatus.COOKING);
        testItem1.setCancelRequestStatus("PENDING");
        testItem1.setCancelRequestQuantity(2);
        testItem1.setTerminationReason("Khách đổi món");

        when(orderItemRepository.findOrderIdById(101L)).thenReturn(Optional.of(10L));
        when(orderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(testItem1));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(i -> i.getArgument(0));

        OrderItemResponse response = kitchenService.rejectCancelRequest(101L, "Đã lên chảo nấu dở");

        assertThat(response.getCancelRequestStatus()).isNull();
        assertThat(testItem1.getTerminationReason()).isNull();
        verify(orderEventPublisher).publishCancelRequestEvent("CANCEL_REQUEST_REJECTED", testItem1, 2, "Đã lên chảo nấu dở");
    }

    @Test
    @DisplayName("updateOrderItemStatus: marking READY auto-rejects PENDING cancel request")
    void shouldAutoRejectPendingCancelRequestWhenMarkedReady() {
        authenticate(UserRole.KITCHEN_STAFF);
        testItem1.setStatus(OrderItemStatus.COOKING);
        testItem1.setCancelRequestStatus("PENDING");
        testItem1.setCancelRequestQuantity(1);

        when(orderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testOrder));
        when(orderItemRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(testItem1));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(i -> i.getArgument(0));
        when(orderItemRepository.findByOrderId(10L)).thenReturn(List.of(testItem1));

        OrderItemResponse response = kitchenService.updateOrderItemStatus(10L, 101L,
                new UpdateOrderItemStatusRequest(OrderItemStatus.READY));

        assertThat(response.getStatus()).isEqualTo(OrderItemStatus.READY);
        assertThat(response.getCancelRequestStatus()).isNull();
        verify(orderEventPublisher).publishCancelRequestEvent(
                "CANCEL_REQUEST_REJECTED", testItem1, 1, "Món đã chế biến xong và ra quầy");
    }
}
