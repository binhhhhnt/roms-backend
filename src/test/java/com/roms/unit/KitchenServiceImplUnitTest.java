package com.roms.unit;

import com.roms.dto.request.UpdateOrderItemStatusRequest;
import com.roms.dto.response.KitchenOrderResponse;
import com.roms.dto.response.OrderItemResponse;
import com.roms.entity.MenuItem;
import com.roms.entity.Order;
import com.roms.entity.OrderItem;
import com.roms.entity.RestaurantTable;
import com.roms.entity.ServiceSession;
import com.roms.enums.OrderItemStatus;
import com.roms.enums.OrderStatus;
import com.roms.enums.UserRole;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ForbiddenException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.repository.OrderItemRepository;
import com.roms.repository.OrderRepository;
import com.roms.security.UserPrincipal;
import com.roms.service.PrinterService;
import com.roms.service.impl.KitchenServiceImpl;
import com.roms.websocket.OrderEventPublisher;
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
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KitchenServiceImplUnitTest {

    @Mock private OrderRepository orderRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private OrderEventPublisher orderEventPublisher;
    @Mock private PrinterService printerService;

    private KitchenServiceImpl kitchenService;

    @BeforeEach
    void setUp() {
        kitchenService = new KitchenServiceImpl(orderRepository, orderItemRepository, orderEventPublisher, printerService);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void mockAuth(Long userId, UserRole role) {
        UserPrincipal p = new UserPrincipal(userId, "user" + userId, "Password@123", "User", role, null, 1L, true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    private Order makeOrder(Long id, OrderStatus status) {
        RestaurantTable table = new RestaurantTable();
        table.setId(1L);
        table.setTableCode("T01");
        ServiceSession session = new ServiceSession();
        session.setId(100L);
        session.setSessionCode("SES-01");
        session.setTable(table);

        Order o = new Order();
        o.setId(id);
        o.setStatus(status);
        o.setServiceSession(session);
        return o;
    }

    private OrderItem makeItem(Long id, Order order, OrderItemStatus status) {
        MenuItem mi = new MenuItem();
        mi.setId(10L);
        mi.setName("Pho Bo");
        mi.setPrice(new BigDecimal("50000"));
        OrderItem item = new OrderItem();
        item.setId(id);
        item.setOrder(order);
        item.setMenuItem(mi);
        item.setQuantity(1);
        item.setUnitPrice(new BigDecimal("50000"));
        item.setStatus(status);
        return item;
    }

    // ==================== UT-F033: acceptOrder ====================

    @Test
    @DisplayName("UTCID01 (TC-F033-01) - KITCHEN_STAFF accepts PENDING order")
    void acceptOrder_KitchenStaff_TransitionsToCooking() {
        mockAuth(1L, UserRole.KITCHEN_STAFF);
        Order order = makeOrder(5L, OrderStatus.PENDING);
        when(orderRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.findByOrderIdWithMenuItem(5L)).thenReturn(List.of());

        KitchenOrderResponse res = kitchenService.acceptOrder(5L);

        assertThat(res.getStatus()).isEqualTo(OrderStatus.COOKING);
        verify(orderEventPublisher).publishOrderStatusChanged(any(), any(), any());
    }

    @Test
    @DisplayName("UTCID02 (TC-F033-02) - SERVICE_STAFF cannot acceptOrder")
    void acceptOrder_ServiceStaff_ThrowsForbidden() {
        mockAuth(2L, UserRole.SERVICE_STAFF);

        assertThatThrownBy(() -> kitchenService.acceptOrder(5L))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("UTCID03 (TC-F033-03) - Order missing or not PENDING throws")
    void acceptOrder_MissingOrNotPending_Throws() {
        mockAuth(1L, UserRole.KITCHEN_STAFF);
        when(orderRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> kitchenService.acceptOrder(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        Order cooking = makeOrder(6L, OrderStatus.COOKING);
        when(orderRepository.findByIdForUpdate(6L)).thenReturn(Optional.of(cooking));
        assertThatThrownBy(() -> kitchenService.acceptOrder(6L))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_ORDER_STATUS");
    }

    // ==================== UT-F034: updateOrderItemStatus ====================

    @Test
    @DisplayName("UTCID01 (TC-F034-01) - PENDING to COOKING cascades PENDING parent order to COOKING")
    void updateOrderItemStatus_PendingToCooking_CascadesParent() {
        mockAuth(1L, UserRole.KITCHEN_STAFF);
        Order order = makeOrder(5L, OrderStatus.PENDING);
        OrderItem item = makeItem(10L, order, OrderItemStatus.PENDING);

        when(orderRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(item));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateOrderItemStatusRequest req = new UpdateOrderItemStatusRequest();
        req.setStatus(OrderItemStatus.COOKING);

        OrderItemResponse res = kitchenService.updateOrderItemStatus(5L, 10L, req);

        assertThat(res.getStatus()).isEqualTo(OrderItemStatus.COOKING);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.COOKING);
        verify(orderEventPublisher).publishOrderItemStatusChanged(any(), any(), any());
        verify(orderEventPublisher).publishOrderStatusChanged(any(), any(), any());
    }

    @Test
    @DisplayName("UTCID02 (TC-F034-02) - COOKING to READY triggers publishDishReady")
    void updateOrderItemStatus_CookingToReady_TriggersDishReady() {
        mockAuth(1L, UserRole.KITCHEN_STAFF);
        Order order = makeOrder(5L, OrderStatus.COOKING);
        OrderItem item = makeItem(10L, order, OrderItemStatus.COOKING);

        when(orderRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(item));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateOrderItemStatusRequest req = new UpdateOrderItemStatusRequest();
        req.setStatus(OrderItemStatus.READY);

        OrderItemResponse res = kitchenService.updateOrderItemStatus(5L, 10L, req);

        assertThat(res.getStatus()).isEqualTo(OrderItemStatus.READY);
        verify(orderEventPublisher).publishOrderItemStatusChanged(any(), any(), any());
        verify(orderEventPublisher).publishDishReady(any());
    }

    @Test
    @DisplayName("UTCID03 (TC-F034-03) - READY to COMPLETED on last active item completes parent order")
    void updateOrderItemStatus_ReadyToCompletedLastItem_CompletesOrder() {
        mockAuth(2L, UserRole.SERVICE_STAFF);
        Order order = makeOrder(5L, OrderStatus.COOKING);
        OrderItem item1 = makeItem(10L, order, OrderItemStatus.READY);
        OrderItem item2 = makeItem(11L, order, OrderItemStatus.CANCELLED);

        when(orderRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(item1));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.findByOrderId(5L)).thenReturn(List.of(item1, item2));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateOrderItemStatusRequest req = new UpdateOrderItemStatusRequest();
        req.setStatus(OrderItemStatus.COMPLETED);

        OrderItemResponse res = kitchenService.updateOrderItemStatus(5L, 10L, req);

        assertThat(res.getStatus()).isEqualTo(OrderItemStatus.COMPLETED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        verify(orderEventPublisher).publishOrderStatusChanged(any(), any(), any());
    }

    @Test
    @DisplayName("UTCID04 (TC-F034-04) - Wrong role for transition throws ForbiddenException")
    void updateOrderItemStatus_WrongRole_ThrowsForbidden() {
        mockAuth(2L, UserRole.SERVICE_STAFF);
        Order order = makeOrder(5L, OrderStatus.PENDING);
        OrderItem item = makeItem(10L, order, OrderItemStatus.PENDING);
        when(orderRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(item));

        UpdateOrderItemStatusRequest req = new UpdateOrderItemStatusRequest();
        req.setStatus(OrderItemStatus.COOKING);

        assertThatThrownBy(() -> kitchenService.updateOrderItemStatus(5L, 10L, req))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("UTCID05 (TC-F034-05) - Invalid transition PENDING to READY throws")
    void updateOrderItemStatus_InvalidTransition_Throws() {
        mockAuth(1L, UserRole.KITCHEN_STAFF);
        Order order = makeOrder(5L, OrderStatus.PENDING);
        OrderItem item = makeItem(10L, order, OrderItemStatus.PENDING);
        when(orderRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(item));

        UpdateOrderItemStatusRequest req = new UpdateOrderItemStatusRequest();
        req.setStatus(OrderItemStatus.READY);

        assertThatThrownBy(() -> kitchenService.updateOrderItemStatus(5L, 10L, req))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_ORDER_ITEM_TRANSITION");
    }

    // ==================== UT-F051: cookAll ====================

    @Test
    @DisplayName("UTCID01 (TC-F051-01) - PENDING order with 2 PENDING + 1 COOKING items transitions PENDING items and order")
    void cookAll_PendingOrder_TransitionsPendingItemsAndOrder() {
        mockAuth(1L, UserRole.KITCHEN_STAFF);
        Order order = makeOrder(5L, OrderStatus.PENDING);
        OrderItem i1 = makeItem(10L, order, OrderItemStatus.PENDING);
        OrderItem i2 = makeItem(11L, order, OrderItemStatus.PENDING);
        OrderItem i3 = makeItem(12L, order, OrderItemStatus.COOKING);

        when(orderRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.findByOrderIdWithMenuItem(5L)).thenReturn(List.of(i1, i2, i3));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));

        KitchenOrderResponse res = kitchenService.cookAll(5L);

        assertThat(res.getStatus()).isEqualTo(OrderStatus.COOKING);
        verify(orderEventPublisher, times(2)).publishOrderItemStatusChanged(any(), any(), any());
        verify(orderEventPublisher, times(1)).publishOrderStatusChanged(any(), any(), any());
    }

    @Test
    @DisplayName("UTCID02 (TC-F051-02) - Already COOKING order transitions PENDING item without re-emitting order status event")
    void cookAll_AlreadyCookingOrder_DoesNotReEmitOrderStatusChanged() {
        mockAuth(1L, UserRole.KITCHEN_STAFF);
        Order order = makeOrder(5L, OrderStatus.COOKING);
        OrderItem i1 = makeItem(10L, order, OrderItemStatus.PENDING);

        when(orderRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByOrderIdWithMenuItem(5L)).thenReturn(List.of(i1));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));

        KitchenOrderResponse res = kitchenService.cookAll(5L);

        assertThat(res.getStatus()).isEqualTo(OrderStatus.COOKING);
        verify(orderEventPublisher, times(1)).publishOrderItemStatusChanged(any(), any(), any());
        verify(orderEventPublisher, never()).publishOrderStatusChanged(any(), any(), any());
    }

    @Test
    @DisplayName("UTCID03 (TC-F051-03) - Unauthorized role or missing order throws")
    void cookAll_UnauthorizedOrMissing_Throws() {
        mockAuth(2L, UserRole.SERVICE_STAFF);
        assertThatThrownBy(() -> kitchenService.cookAll(5L)).isInstanceOf(ForbiddenException.class);

        mockAuth(1L, UserRole.KITCHEN_STAFF);
        when(orderRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> kitchenService.cookAll(99L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F051-04) - CANCELLED order with no PENDING items completes silently")
    void cookAll_CancelledOrderWithNoPendingItems_CompletesSilently() {
        mockAuth(1L, UserRole.KITCHEN_STAFF);
        Order order = makeOrder(5L, OrderStatus.CANCELLED);
        OrderItem i1 = makeItem(10L, order, OrderItemStatus.CANCELLED);

        when(orderRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByOrderIdWithMenuItem(5L)).thenReturn(List.of(i1));

        KitchenOrderResponse res = kitchenService.cookAll(5L);

        assertThat(res.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        verifyNoInteractions(orderEventPublisher);
    }
}
