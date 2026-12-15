package com.roms.service;

import com.roms.dto.request.CancelOrderItemRequest;
import com.roms.dto.request.CancelOrderRequest;
import com.roms.dto.request.CreateOrderItemRequest;
import com.roms.dto.request.CreateOrderRequest;
import com.roms.dto.response.OrderItemResponse;
import com.roms.dto.response.OrderResponse;
import com.roms.entity.*;
import com.roms.enums.*;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ForbiddenException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.repository.*;
import com.roms.security.UserPrincipal;
import com.roms.service.MenuAvailabilityService;
import com.roms.service.RestaurantSettingService;
import com.roms.service.impl.OrderServiceImpl;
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

import java.util.Set;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

        @Mock
        private OrderRepository orderRepository;

        @Mock
        private OrderItemRepository orderItemRepository;

        @Mock
        private MenuItemRepository menuItemRepository;

        @Mock
        private RecipeItemRepository recipeItemRepository;

        @Mock
        private IngredientRepository ingredientRepository;

        @Mock
        private StockMovementRepository stockMovementRepository;

        @Mock
        private ServiceSessionRepository serviceSessionRepository;

        @Mock
        private com.roms.repository.BillRepository billRepository;

        @Mock
        private UserRepository userRepository;

        @Mock
        private OrderEventPublisher orderEventPublisher;

        @Mock
        private RestaurantSettingService restaurantSettingService;

        @Mock
        private MenuAvailabilityService menuAvailabilityService;

        @InjectMocks
        private OrderServiceImpl orderService;

        private RestaurantTable table1;
        private ServiceSession session1;
        private User tableUser;
        private MenuItem menuItemPho;
        private Ingredient beefIngredient;
        private RecipeItem recipePho;

        @BeforeEach
        void setUp() {
                table1 = RestaurantTable.builder()
                                .id(1L)
                                .tableCode("T01")
                                .capacity(4)
                                .isActive(true)
                                .build();

                session1 = ServiceSession.builder()
                                .id(100L)
                                .table(table1)
                                .status(ServiceSessionStatus.ACTIVE)
                                .openedAt(LocalDateTime.now())
                                .build();

                tableUser = User.builder()
                                .id(10L)
                                .username("table_t01")
                                .role(UserRole.TABLE_ACCOUNT)
                                .table(table1)
                                .isActive(true)
                                .build();

                menuItemPho = MenuItem.builder()
                                .id(1L)
                                .name("Phở Bò Tái Nạm")
                                .price(BigDecimal.valueOf(65000))
                                .status(MenuItemStatus.AVAILABLE)
                                .build();

                beefIngredient = Ingredient.builder()
                                .id(201L)
                                .name("Thịt Bò")
                                .unit("kg")
                                .currentStock(BigDecimal.valueOf(10.0))
                                .isActive(true)
                                .build();

                lenient().when(restaurantSettingService.isMenuPriceIncludesVat()).thenReturn(true);

                recipePho = RecipeItem.builder()
                                .id(501L)
                                .menuItem(menuItemPho)
                                .ingredient(beefIngredient)
                                .quantityRequired(BigDecimal.valueOf(0.150)) // 150g beef per dish
                                .build();
        }

        @AfterEach
        void tearDown() {
                SecurityContextHolder.clearContext();
        }

        private void authenticate(UserRole role, Long tableId) {
                UserPrincipal principal = UserPrincipal.builder()
                                .id(10L)
                                .username("test_user")
                                .role(role)
                                .tableId(tableId)
                                .active(true)
                                .build();
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(principal,
                                null, principal.getAuthorities());
                SecurityContextHolder.getContext().setAuthentication(authentication);
        }

        @Test
        @DisplayName("createOrder: successfully creates order, deducts stock, records negative movements, and publishes STOMP event")
        void shouldCreateOrderSuccessfully() {
                authenticate(UserRole.TABLE_ACCOUNT, 1L);

                when(serviceSessionRepository.findById(100L)).thenReturn(Optional.of(session1));
                when(menuItemRepository.findByIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(menuItemPho));
                when(recipeItemRepository.findByMenuItemIdInWithIngredient(Set.of(1L))).thenReturn(List.of(recipePho));
                when(ingredientRepository.findAllByIdInForUpdate(List.of(201L))).thenReturn(List.of(beefIngredient));
                when(userRepository.findById(10L)).thenReturn(Optional.of(tableUser));

                when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
                        Order o = invocation.getArgument(0);
                        o.setId(901L);
                        o.setCreatedAt(LocalDateTime.now());
                        o.setUpdatedAt(LocalDateTime.now());
                        return o;
                });

                when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(invocation -> {
                        OrderItem oi = invocation.getArgument(0);
                        oi.setId(801L);
                        oi.setCreatedAt(LocalDateTime.now());
                        return oi;
                });

                CreateOrderItemRequest itemReq = CreateOrderItemRequest.builder()
                                .menuItemId(1L)
                                .quantity(2)
                                .note("Ít hành")
                                .build();
                CreateOrderRequest request = CreateOrderRequest.builder()
                                .sessionId(100L)
                                .items(List.of(itemReq))
                                .build();

                OrderResponse response = orderService.createOrder(request);

                assertThat(response).isNotNull();
                assertThat(response.getId()).isEqualTo(901L);
                assertThat(response.getStatus()).isEqualTo(OrderStatus.PENDING);
                assertThat(response.getItems()).hasSize(1);
                assertThat(response.getItems().get(0).getQuantity()).isEqualTo(2);
                assertThat(response.getTotalAmount()).isEqualByComparingTo(BigDecimal.valueOf(130000));

                // 2 dishes * 0.150kg = 0.300kg deducted from 10.0kg -> 9.700kg
                assertThat(beefIngredient.getCurrentStock()).isEqualByComparingTo(BigDecimal.valueOf(9.700));
                verify(ingredientRepository).save(beefIngredient);

                // Verify negative ORDER_CONSUMPTION movement
                verify(stockMovementRepository)
                                .save(argThat(m -> m.getMovementType() == StockMovementType.ORDER_CONSUMPTION &&
                                                m.getQuantityChange().compareTo(BigDecimal.valueOf(-0.300)) == 0 &&
                                                m.getBalanceAfter().compareTo(BigDecimal.valueOf(9.700)) == 0));

                // Verify STOMP after-commit events published
                verify(orderEventPublisher).publishOrderCreated(any(Order.class), eq(1));
        }

        @Test
        @DisplayName("createOrder: throws 403 Forbidden if TABLE_ACCOUNT places order for another table")
        void shouldThrowForbiddenWhenTableAccountOrdersForOtherTable() {
                authenticate(UserRole.TABLE_ACCOUNT, 2L); // Table 2 authenticated

                when(serviceSessionRepository.findById(100L)).thenReturn(Optional.of(session1)); // Session is table 1

                CreateOrderRequest request = CreateOrderRequest.builder()
                                .sessionId(100L)
                                .items(List.of(new CreateOrderItemRequest(1L, 1, null)))
                                .build();

                assertThatThrownBy(() -> orderService.createOrder(request))
                                .isInstanceOf(ForbiddenException.class)
                                .hasMessageContaining("cannot place orders for other tables");
        }

        @Test
        @DisplayName("createOrder: throws 409 Conflict if service session is CLOSED")
        void shouldThrowConflictWhenSessionNotActive() {
                authenticate(UserRole.SERVICE_STAFF, null);
                session1.setStatus(ServiceSessionStatus.CLOSED);

                when(serviceSessionRepository.findById(100L)).thenReturn(Optional.of(session1));

                CreateOrderRequest request = CreateOrderRequest.builder()
                                .sessionId(100L)
                                .items(List.of(new CreateOrderItemRequest(1L, 1, null)))
                                .build();

                assertThatThrownBy(() -> orderService.createOrder(request))
                                .isInstanceOf(BusinessRuleException.class)
                                .hasMessageContaining("Service session is not ACTIVE");
        }

        @Test
        @DisplayName("createOrder: throws 409 Conflict if menu item is TEMPORARILY_UNAVAILABLE")
        void shouldThrowConflictWhenMenuItemUnavailable() {
                authenticate(UserRole.SERVICE_STAFF, null);
                menuItemPho.setStatus(MenuItemStatus.TEMPORARILY_UNAVAILABLE);

                when(serviceSessionRepository.findById(100L)).thenReturn(Optional.of(session1));
                when(menuItemRepository.findByIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(menuItemPho));

                CreateOrderRequest request = CreateOrderRequest.builder()
                                .sessionId(100L)
                                .items(List.of(new CreateOrderItemRequest(1L, 1, null)))
                                .build();

                assertThatThrownBy(() -> orderService.createOrder(request))
                                .isInstanceOf(BusinessRuleException.class)
                                .hasMessageContaining("currently TEMPORARILY_UNAVAILABLE");
        }

        @Test
        @DisplayName("createOrder: throws 409 Conflict if ingredient stock is insufficient (no order saved, no stock changed)")
        void shouldThrowConflictWhenStockInsufficient() {
                authenticate(UserRole.SERVICE_STAFF, null);
                beefIngredient.setCurrentStock(BigDecimal.valueOf(0.100)); // Only 100g in stock, needs 300g

                when(serviceSessionRepository.findById(100L)).thenReturn(Optional.of(session1));
                when(menuItemRepository.findByIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(menuItemPho));
                when(recipeItemRepository.findByMenuItemIdInWithIngredient(Set.of(1L))).thenReturn(List.of(recipePho));
                when(ingredientRepository.findAllByIdInForUpdate(List.of(201L))).thenReturn(List.of(beefIngredient));

                CreateOrderRequest request = CreateOrderRequest.builder()
                                .sessionId(100L)
                                .items(List.of(new CreateOrderItemRequest(1L, 2, null))) // needs 0.300
                                .build();

                assertThatThrownBy(() -> orderService.createOrder(request))
                                .isInstanceOf(BusinessRuleException.class)
                                .hasMessageContaining("Insufficient stock")
                                .satisfies(ex -> {
                                        BusinessRuleException bre = (BusinessRuleException) ex;
                                        assertThat(bre.getCode()).isEqualTo("INSUFFICIENT_STOCK");
                                        assertThat(bre.getDetails()).isNotNull();
                                        @SuppressWarnings("unchecked")
                                        Map<String, Object> details = (Map<String, Object>) bre.getDetails();
                                        assertThat(details).containsKey("affectedMenuItems");
                                        assertThat(details).containsKey("insufficientIngredients");
                                });

                // Assert nothing saved
                verify(orderRepository, never()).save(any());
                verify(stockMovementRepository, never()).save(any());
                assertThat(beefIngredient.getCurrentStock()).isEqualByComparingTo(BigDecimal.valueOf(0.100));
        }

        @Test
        @DisplayName("cancelOrder: cancels PENDING order, restores ingredient stock, appends compensating movement")
        void shouldCancelPendingOrderAndRestoreStock() {
                authenticate(UserRole.SERVICE_STAFF, null);

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.PENDING)
                                .build();

                OrderItem item = OrderItem.builder()
                                .id(801L)
                                .order(order)
                                .menuItem(menuItemPho)
                                .quantity(2)
                                .unitPrice(BigDecimal.valueOf(65000))
                                .status(OrderItemStatus.PENDING)
                                .build();

                StockMovement initialConsumption = StockMovement.builder()
                                .id(301L)
                                .ingredient(beefIngredient)
                                .movementType(StockMovementType.ORDER_CONSUMPTION)
                                .quantityChange(BigDecimal.valueOf(-0.300))
                                .orderItem(item)
                                .build();

                beefIngredient.setCurrentStock(BigDecimal.valueOf(9.700));

                when(orderRepository.findByIdForUpdate(901L)).thenReturn(Optional.of(order));
                when(userRepository.findById(10L)).thenReturn(Optional.of(tableUser));
                when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
                when(orderItemRepository.findByOrderIdWithMenuItem(901L)).thenReturn(List.of(item));
                when(orderItemRepository.save(any(OrderItem.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));
                when(stockMovementRepository.findByOrderItemId(801L)).thenReturn(List.of(initialConsumption));
                when(ingredientRepository.findByIdForUpdate(201L)).thenReturn(Optional.of(beefIngredient));

                CancelOrderRequest cancelReq = new CancelOrderRequest("Khách đổi ý");
                OrderResponse response = orderService.cancelOrder(901L, cancelReq);

                assertThat(response.getStatus()).isEqualTo(OrderStatus.CANCELLED);
                assertThat(item.getStatus()).isEqualTo(OrderItemStatus.CANCELLED);
                assertThat(item.getTerminationReason()).isEqualTo("Khách đổi ý");

                // 9.700 + 0.300 = 10.000 restored
                assertThat(beefIngredient.getCurrentStock()).isEqualByComparingTo(BigDecimal.valueOf(10.000));

                // Positive compensating movement
                verify(stockMovementRepository)
                                .save(argThat(m -> m.getMovementType() == StockMovementType.ORDER_CONSUMPTION &&
                                                m.getQuantityChange().compareTo(BigDecimal.valueOf(0.300)) == 0 &&
                                                m.getBalanceAfter().compareTo(BigDecimal.valueOf(10.000)) == 0));
        }

        @Test
        @DisplayName("cancelOrder: throws 403 Forbidden if TABLE_ACCOUNT attempts to cancel order")
        void shouldThrowForbiddenWhenTableAccountCancelsOrder() {
                authenticate(UserRole.TABLE_ACCOUNT, 1L);

                assertThatThrownBy(() -> orderService.cancelOrder(901L, new CancelOrderRequest("Lý do")))
                                .isInstanceOf(ForbiddenException.class)
                                .hasMessageContaining("not permitted to cancel orders");

                verify(orderRepository, never()).findByIdForUpdate(any());
        }

        @Test
        @DisplayName("cancelOrderItem: throws 403 Forbidden if TABLE_ACCOUNT attempts to cancel order item")
        void shouldThrowForbiddenWhenTableAccountCancelsOrderItem() {
                authenticate(UserRole.TABLE_ACCOUNT, 1L);

                assertThatThrownBy(() -> orderService.cancelOrderItem(901L, 801L, new CancelOrderItemRequest("Lý do")))
                                .isInstanceOf(ForbiddenException.class)
                                .hasMessageContaining("not permitted to cancel order items");

                verify(orderRepository, never()).findByIdForUpdate(any());
        }

        @Test
        @DisplayName("cancelOrder: throws 409 Conflict if order is COOKING or already CANCELLED")
        void shouldThrowConflictWhenCancellingNonPendingOrder() {
                authenticate(UserRole.SERVICE_STAFF, null);

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.COOKING)
                                .build();

                when(orderRepository.findByIdForUpdate(901L)).thenReturn(Optional.of(order));

                assertThatThrownBy(() -> orderService.cancelOrder(901L, new CancelOrderRequest("Lý do")))
                                .isInstanceOf(BusinessRuleException.class)
                                .hasMessageContaining("Only PENDING orders can be cancelled");

                verify(orderRepository, never()).save(any());
                verify(stockMovementRepository, never()).save(any());
        }

        @Test
        @DisplayName("cancelOrderItem: cancels single item, restores stock, and cancels parent order if all items cancelled")
        void shouldCancelSingleOrderItemAndCancelParentOrder() {
                authenticate(UserRole.SERVICE_STAFF, null);

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.PENDING)
                                .build();

                OrderItem item = OrderItem.builder()
                                .id(801L)
                                .order(order)
                                .menuItem(menuItemPho)
                                .quantity(1)
                                .unitPrice(BigDecimal.valueOf(65000))
                                .status(OrderItemStatus.PENDING)
                                .build();

                StockMovement consumption = StockMovement.builder()
                                .id(301L)
                                .ingredient(beefIngredient)
                                .movementType(StockMovementType.ORDER_CONSUMPTION)
                                .quantityChange(BigDecimal.valueOf(-0.150))
                                .orderItem(item)
                                .build();

                beefIngredient.setCurrentStock(BigDecimal.valueOf(9.850));

                when(orderRepository.findByIdForUpdate(901L)).thenReturn(Optional.of(order));
                when(orderItemRepository.findByIdForUpdate(801L)).thenReturn(Optional.of(item));
                when(userRepository.findById(10L)).thenReturn(Optional.of(tableUser));
                when(orderItemRepository.save(any(OrderItem.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));
                when(stockMovementRepository.findByOrderItemId(801L)).thenReturn(List.of(consumption));
                when(ingredientRepository.findByIdForUpdate(201L)).thenReturn(Optional.of(beefIngredient));
                when(orderItemRepository.findByOrderId(901L)).thenReturn(List.of(item)); // Only 1 item, now cancelled

                OrderItemResponse response = orderService.cancelOrderItem(901L, 801L,
                                new CancelOrderItemRequest("Món này hết"));

                assertThat(response.getStatus()).isEqualTo(OrderItemStatus.CANCELLED);
                assertThat(beefIngredient.getCurrentStock()).isEqualByComparingTo(BigDecimal.valueOf(10.000));

                // Parent order also marked CANCELLED because it was PENDING and all items are
                // cancelled
                assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
                verify(orderRepository).save(order);
                verify(orderEventPublisher).publishOrderStatusChanged(order, OrderStatus.PENDING,
                                OrderStatus.CANCELLED);
        }

        @Test
        @DisplayName("cancelOrderItem: idempotent protection prevents restoring stock twice")
        void shouldNotRestoreStockTwiceForSameItem() {
                authenticate(UserRole.SERVICE_STAFF, null);

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.PENDING)
                                .build();

                OrderItem item = OrderItem.builder()
                                .id(801L)
                                .order(order)
                                .menuItem(menuItemPho)
                                .quantity(1)
                                .unitPrice(BigDecimal.valueOf(65000))
                                .status(OrderItemStatus.PENDING)
                                .build();

                StockMovement consumption = StockMovement.builder()
                                .id(301L)
                                .ingredient(beefIngredient)
                                .movementType(StockMovementType.ORDER_CONSUMPTION)
                                .quantityChange(BigDecimal.valueOf(-0.150))
                                .orderItem(item)
                                .build();

                StockMovement alreadyRestored = StockMovement.builder()
                                .id(302L)
                                .ingredient(beefIngredient)
                                .movementType(StockMovementType.ORDER_CONSUMPTION)
                                .quantityChange(BigDecimal.valueOf(0.150)) // Positive already exists!
                                .orderItem(item)
                                .build();

                when(orderRepository.findByIdForUpdate(901L)).thenReturn(Optional.of(order));
                when(orderItemRepository.findByIdForUpdate(801L)).thenReturn(Optional.of(item));
                when(userRepository.findById(10L)).thenReturn(Optional.of(tableUser));
                when(orderItemRepository.save(any(OrderItem.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));
                when(stockMovementRepository.findByOrderItemId(801L)).thenReturn(List.of(consumption, alreadyRestored));
                when(orderItemRepository.findByOrderId(901L)).thenReturn(List.of(item));

                orderService.cancelOrderItem(901L, 801L, new CancelOrderItemRequest("Hủy lại"));

                // No new stock movements saved because it was already compensated
                verify(stockMovementRepository, never()).save(any());
        }

        @Test
        @DisplayName("createOrder: throws 409 Conflict if menu item is DISCONTINUED")
        void shouldThrowConflictWhenMenuItemDiscontinued() {
                authenticate(UserRole.SERVICE_STAFF, null);
                menuItemPho.setStatus(MenuItemStatus.DISCONTINUED);

                when(serviceSessionRepository.findById(100L)).thenReturn(Optional.of(session1));
                when(menuItemRepository.findByIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(menuItemPho));

                CreateOrderRequest request = CreateOrderRequest.builder()
                                .sessionId(100L)
                                .items(List.of(new CreateOrderItemRequest(1L, 1, null)))
                                .build();

                assertThatThrownBy(() -> orderService.createOrder(request))
                                .isInstanceOf(BusinessRuleException.class)
                                .hasMessageContaining("currently DISCONTINUED");
        }

        @Test
        @DisplayName("cancelOrder: throws 409 Conflict if order is COMPLETED")
        void shouldThrowConflictWhenCancellingCompletedOrder() {
                authenticate(UserRole.SERVICE_STAFF, null);

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.COMPLETED)
                                .build();

                when(orderRepository.findByIdForUpdate(901L)).thenReturn(Optional.of(order));

                assertThatThrownBy(() -> orderService.cancelOrder(901L, new CancelOrderRequest("Lý do")))
                                .isInstanceOf(BusinessRuleException.class)
                                .hasMessageContaining("Only PENDING orders can be cancelled");
        }

        @Test
        @DisplayName("cancelOrderItem: throws 409 Conflict if order item is COOKING")
        void shouldThrowConflictWhenCancellingCookingOrderItem() {
                authenticate(UserRole.SERVICE_STAFF, null);

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.COOKING)
                                .build();

                OrderItem item = OrderItem.builder()
                                .id(801L)
                                .order(order)
                                .menuItem(menuItemPho)
                                .quantity(1)
                                .status(OrderItemStatus.COOKING)
                                .build();

                when(orderRepository.findByIdForUpdate(901L)).thenReturn(Optional.of(order));
                when(orderItemRepository.findByIdForUpdate(801L)).thenReturn(Optional.of(item));

                assertThatThrownBy(() -> orderService.cancelOrderItem(901L, 801L, new CancelOrderItemRequest("Lý do")))
                                .isInstanceOf(BusinessRuleException.class)
                                .hasMessageContaining("Món đang chế biến");
        }

        @Test
        @DisplayName("cancelOrderItem: throws 409 Conflict if order item is COMPLETED")
        void shouldThrowConflictWhenCancellingCompletedOrderItem() {
                authenticate(UserRole.SERVICE_STAFF, null);

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.COMPLETED)
                                .build();

                OrderItem item = OrderItem.builder()
                                .id(801L)
                                .order(order)
                                .menuItem(menuItemPho)
                                .quantity(1)
                                .status(OrderItemStatus.COMPLETED)
                                .build();

                when(orderRepository.findByIdForUpdate(901L)).thenReturn(Optional.of(order));
                when(orderItemRepository.findByIdForUpdate(801L)).thenReturn(Optional.of(item));

                assertThatThrownBy(() -> orderService.cancelOrderItem(901L, 801L, new CancelOrderItemRequest("Lý do")))
                                .isInstanceOf(BusinessRuleException.class)
                                .hasMessageContaining("Only PENDING order items can be cancelled");
        }

        @Test
        @DisplayName("cancelOrder: throws 403 Forbidden if non-permitted role tries to cancel order")
        void shouldThrowForbiddenWhenNonPermittedRoleCancelsOrder() {
                authenticate(UserRole.KITCHEN_STAFF, null);

                assertThatThrownBy(() -> orderService.cancelOrder(901L, new CancelOrderRequest("Lý do")))
                                .isInstanceOf(ForbiddenException.class)
                                .hasMessageContaining("is not permitted to cancel orders");

                verify(orderRepository, never()).findByIdForUpdate(any());
        }

        @Test
        @DisplayName("cancelOrder: allows SERVICE_STAFF to cancel PENDING order")
        void shouldAllowServiceStaffToCancelOrder() {
                authenticate(UserRole.SERVICE_STAFF, null);

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.PENDING)
                                .build();

                when(orderRepository.findByIdForUpdate(901L)).thenReturn(Optional.of(order));
                when(orderRepository.save(any(Order.class))).thenAnswer(i -> i.getArgument(0));
                when(orderItemRepository.findByOrderIdWithMenuItem(901L)).thenReturn(Collections.emptyList());

                OrderResponse response = orderService.cancelOrder(901L, new CancelOrderRequest("Khách đổi ý"));

                assertThat(response).isNotNull();
                assertThat(response.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        }

        @Test
        @DisplayName("cancelOrderItem: throws 403 Forbidden if non-permitted role tries to cancel order item")
        void shouldThrowForbiddenWhenNonPermittedRoleCancelsOrderItem() {
                authenticate(UserRole.KITCHEN_STAFF, null);

                assertThatThrownBy(() -> orderService.cancelOrderItem(901L, 801L, new CancelOrderItemRequest("Lý do")))
                                .isInstanceOf(ForbiddenException.class)
                                .hasMessageContaining("is not permitted to cancel order items");

                verify(orderRepository, never()).findByIdForUpdate(any());
        }

        @Test
        @DisplayName("completeOrderItem: SERVICE_STAFF marks READY item as COMPLETED and auto-completes order")
        void shouldCompleteOrderItemSuccessfully() {
                authenticate(UserRole.SERVICE_STAFF, null);

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.COOKING)
                                .build();

                OrderItem item = OrderItem.builder()
                                .id(801L)
                                .order(order)
                                .menuItem(menuItemPho)
                                .quantity(1)
                                .unitPrice(BigDecimal.valueOf(65000))
                                .status(OrderItemStatus.READY)
                                .build();

                when(orderRepository.findByIdForUpdate(901L)).thenReturn(Optional.of(order));
                when(orderItemRepository.findByIdForUpdate(801L)).thenReturn(Optional.of(item));
                when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(i -> i.getArgument(0));
                when(orderItemRepository.findByOrderIdWithMenuItem(901L)).thenReturn(List.of(item));
                when(orderRepository.save(any(Order.class))).thenAnswer(i -> i.getArgument(0));

                OrderItemResponse response = orderService.completeOrderItem(901L, 801L);

                assertThat(response).isNotNull();
                assertThat(response.getStatus()).isEqualTo(OrderItemStatus.COMPLETED);
                assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);
                verify(orderEventPublisher).publishOrderItemStatusChanged(item, OrderItemStatus.READY,
                                OrderItemStatus.COMPLETED);
                verify(orderEventPublisher).publishOrderStatusChanged(order, OrderStatus.COOKING,
                                OrderStatus.COMPLETED);
        }

        @Test
        @DisplayName("completeOrderItem: throws 409 Conflict if item is not READY")
        void shouldThrowConflictWhenCompletingNonReadyItem() {
                authenticate(UserRole.SERVICE_STAFF, null);

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.COOKING)
                                .build();

                OrderItem item = OrderItem.builder()
                                .id(801L)
                                .order(order)
                                .menuItem(menuItemPho)
                                .status(OrderItemStatus.COOKING)
                                .build();

                when(orderRepository.findByIdForUpdate(901L)).thenReturn(Optional.of(order));
                when(orderItemRepository.findByIdForUpdate(801L)).thenReturn(Optional.of(item));

                assertThatThrownBy(() -> orderService.completeOrderItem(901L, 801L))
                                .isInstanceOf(BusinessRuleException.class)
                                .hasMessageContaining("Only READY items can be marked as COMPLETED");
        }

        @Test
        @DisplayName("completeOrderItem: throws 403 Forbidden if TABLE_ACCOUNT attempts to complete item")
        void shouldThrowForbiddenWhenTableAccountCompletesItem() {
                authenticate(UserRole.TABLE_ACCOUNT, 1L);

                assertThatThrownBy(() -> orderService.completeOrderItem(901L, 801L))
                                .isInstanceOf(ForbiddenException.class)
                                .hasMessageContaining("cannot complete order items");
        }

        @Test
        @DisplayName("returnSessionDirectSaleItems: success returns stock and records ORDER_RETURN movement")
        void returnSessionDirectSaleItems_Success() {
                authenticate(UserRole.SERVICE_STAFF, null);

                MenuItem beer = MenuItem.builder()
                                .id(101L)
                                .name("Bia Heineken lon")
                                .price(new BigDecimal("30000.00"))
                                .isDirectSale(true)
                                .build();

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.COMPLETED)
                                .build();

                OrderItem item = OrderItem.builder()
                                .id(801L)
                                .order(order)
                                .menuItem(beer)
                                .quantity(10)
                                .returnedQuantity(0)
                                .unitPrice(new BigDecimal("30000.00"))
                                .status(OrderItemStatus.COMPLETED)
                                .build();

                Ingredient beerCan = Ingredient.builder()
                                .id(501L)
                                .name("Lon bia Heineken")
                                .currentStock(new BigDecimal("20.000"))
                                .unit("lon")
                                .build();

                RecipeItem recipe = RecipeItem.builder()
                                .id(601L)
                                .menuItem(beer)
                                .ingredient(beerCan)
                                .quantityRequired(new BigDecimal("1.000"))
                                .build();

                when(serviceSessionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(session1));
                when(orderItemRepository.findAllByIdInForUpdate(List.of(801L))).thenReturn(List.of(item));
                when(recipeItemRepository.findByMenuItemIdInWithIngredient(anyCollection()))
                                .thenReturn(List.of(recipe));
                when(ingredientRepository.findAllByIdInForUpdate(List.of(501L))).thenReturn(List.of(beerCan));
                when(userRepository.findById(any()))
                                .thenReturn(Optional.of(User.builder().id(2L).username("waiter1").build()));
                when(orderItemRepository.findReturnableCompletedItemsBySessionId(100L)).thenReturn(List.of(item));
                when(serviceSessionRepository.existsById(100L)).thenReturn(true);

                var returnReq = com.roms.dto.request.ReturnOrderItemsRequest.builder()
                                .items(List.of(new com.roms.dto.request.ReturnOrderItemsRequest.ItemReturnDto(801L, 3,
                                                "Khách không dùng hết")))
                                .build();

                var result = orderService.returnSessionDirectSaleItems(100L, returnReq);

                assertThat(result).hasSize(1);
                assertThat(item.getReturnedQuantity()).isEqualTo(3);
                assertThat(item.getReturnReason()).isEqualTo("Khách không dùng hết");
                assertThat(beerCan.getCurrentStock()).isEqualByComparingTo(new BigDecimal("23.000")); // 20 + 3

                verify(stockMovementRepository).saveAll(argThat(movements -> {
                        var list = (List<StockMovement>) movements;
                        return list.size() == 1 &&
                                        list.get(0).getMovementType() == StockMovementType.ORDER_RETURN &&
                                        list.get(0).getQuantityChange().compareTo(new BigDecimal("3.000")) == 0 &&
                                        list.get(0).getNote().contains("Trả đồ Đơn #901 (Bia Heineken lon x3)");
                }));
        }

        @Test
        @DisplayName("returnSessionDirectSaleItems: throws error when return quantity exceeds unbilled quantity")
        void returnSessionDirectSaleItems_ExceedsQuantity_ThrowsException() {
                authenticate(UserRole.SERVICE_STAFF, null);

                MenuItem beer = MenuItem.builder()
                                .id(101L)
                                .name("Bia Heineken lon")
                                .isDirectSale(true)
                                .build();

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.COMPLETED)
                                .build();

                OrderItem item = OrderItem.builder()
                                .id(801L)
                                .order(order)
                                .menuItem(beer)
                                .quantity(10)
                                .returnedQuantity(8)
                                .status(OrderItemStatus.COMPLETED)
                                .build();

                when(serviceSessionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(session1));
                when(orderItemRepository.findAllByIdInForUpdate(List.of(801L))).thenReturn(List.of(item));

                var returnReq = com.roms.dto.request.ReturnOrderItemsRequest.builder()
                                .items(List.of(new com.roms.dto.request.ReturnOrderItemsRequest.ItemReturnDto(801L, 11,
                                                "Trả dư"))) // 11 > 10
                                .build();

                assertThatThrownBy(() -> orderService.returnSessionDirectSaleItems(100L, returnReq))
                                .isInstanceOf(BusinessRuleException.class)
                                .hasMessageContaining("unbilled quantity (10)");
        }

        @Test
        @DisplayName("returnSessionDirectSaleItems: cooked item with reason updates returnedQuantity without restoring stock")
        void returnSessionDirectSaleItems_CookedItemWithReason_DoesNotRestoreStock() {
                authenticate(UserRole.SERVICE_STAFF, null);

                MenuItem cookedDish = MenuItem.builder()
                                .id(102L)
                                .name("Phở Bò Tái Nạm")
                                .isDirectSale(false)
                                .build();

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.COMPLETED)
                                .build();

                OrderItem item = OrderItem.builder()
                                .id(802L)
                                .order(order)
                                .menuItem(cookedDish)
                                .quantity(2)
                                .returnedQuantity(0)
                                .status(OrderItemStatus.COMPLETED)
                                .build();

                when(serviceSessionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(session1));
                when(orderItemRepository.findAllByIdInForUpdate(List.of(802L))).thenReturn(List.of(item));
                when(userRepository.findById(any()))
                                .thenReturn(Optional.of(User.builder().id(2L).username("waiter1").build()));
                when(orderItemRepository.findReturnableCompletedItemsBySessionId(100L)).thenReturn(List.of(item));
                when(serviceSessionRepository.existsById(100L)).thenReturn(true);

                var returnReq = com.roms.dto.request.ReturnOrderItemsRequest.builder()
                                .items(List.of(new com.roms.dto.request.ReturnOrderItemsRequest.ItemReturnDto(802L, 1,
                                                "Món quá mặn")))
                                .build();

                var result = orderService.returnSessionDirectSaleItems(100L, returnReq);

                assertThat(result).hasSize(1);
                assertThat(item.getReturnedQuantity()).isEqualTo(1);
                assertThat(item.getReturnReason()).isEqualTo("Món quá mặn");
                verify(recipeItemRepository, never()).findByMenuItemIdInWithIngredient(anyCollection());
                verify(stockMovementRepository, never()).saveAll(anyCollection());
        }

        @Test
        @DisplayName("returnSessionDirectSaleItems: throws 409 RETURN_REASON_REQUIRED when reason is missing")
        void returnSessionDirectSaleItems_MissingReason_ThrowsException() {
                authenticate(UserRole.SERVICE_STAFF, null);

                MenuItem beer = MenuItem.builder()
                                .id(101L)
                                .name("Bia Heineken lon")
                                .isDirectSale(true)
                                .build();

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.COMPLETED)
                                .build();

                OrderItem item = OrderItem.builder()
                                .id(801L)
                                .order(order)
                                .menuItem(beer)
                                .quantity(5)
                                .returnedQuantity(0)
                                .status(OrderItemStatus.COMPLETED)
                                .build();

                when(serviceSessionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(session1));
                when(orderItemRepository.findAllByIdInForUpdate(List.of(801L))).thenReturn(List.of(item));

                var returnReq = com.roms.dto.request.ReturnOrderItemsRequest.builder()
                                .items(List.of(new com.roms.dto.request.ReturnOrderItemsRequest.ItemReturnDto(801L, 1,
                                                "  ")))
                                .build();

                assertThatThrownBy(() -> orderService.returnSessionDirectSaleItems(100L, returnReq))
                                .isInstanceOf(BusinessRuleException.class)
                                .hasMessageContaining("lý do trả lại");
        }

        @Test
        @DisplayName("approveCookingCancelItem: cancels COOKING item with PENDING request, restores stock, and cancels COOKING parent order")
        void shouldApproveCookingCancelItemAndCancelParentOrder() {
                authenticate(UserRole.SERVICE_STAFF, null);

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.COOKING)
                                .build();

                User staffUser = User.builder().id(10L).username("staff").role(UserRole.SERVICE_STAFF).build();
                OrderItem item = OrderItem.builder()
                                .id(801L)
                                .order(order)
                                .menuItem(menuItemPho)
                                .quantity(2)
                                .unitPrice(BigDecimal.valueOf(65000))
                                .status(OrderItemStatus.COOKING)
                                .cancelRequestStatus("PENDING")
                                .cancelRequestQuantity(2)
                                .terminationReason("Bếp báo hết nguyên liệu đột xuất")
                                .terminatedBy(staffUser)
                                .build();

                StockMovement consumption = StockMovement.builder()
                                .id(301L)
                                .ingredient(beefIngredient)
                                .movementType(StockMovementType.ORDER_CONSUMPTION)
                                .quantityChange(BigDecimal.valueOf(-0.300))
                                .orderItem(item)
                                .build();

                beefIngredient.setCurrentStock(BigDecimal.valueOf(9.700));

                when(orderRepository.findByIdForUpdate(901L)).thenReturn(Optional.of(order));
                when(orderItemRepository.findByIdForUpdate(801L)).thenReturn(Optional.of(item));
                when(orderItemRepository.save(any(OrderItem.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));
                when(stockMovementRepository.findByOrderItemId(801L)).thenReturn(List.of(consumption));
                when(ingredientRepository.findAllByIdInForUpdate(List.of(201L))).thenReturn(List.of(beefIngredient));
                when(orderItemRepository.findByOrderId(901L)).thenReturn(List.of(item));

                OrderItemResponse response = orderService.approveCookingCancelItem(901L, 801L, staffUser);

                assertThat(response.getStatus()).isEqualTo(OrderItemStatus.CANCELLED);
                assertThat(response.getCancelRequestStatus()).isNull();
                assertThat(beefIngredient.getCurrentStock()).isEqualByComparingTo(BigDecimal.valueOf(10.000));
                assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
                verify(orderEventPublisher).publishOrderStatusChanged(order, OrderStatus.COOKING,
                                OrderStatus.CANCELLED);
                verify(orderEventPublisher).publishOrderItemStatusChanged(item, OrderItemStatus.COOKING,
                                OrderItemStatus.CANCELLED);
                verify(orderEventPublisher).publishCancelRequestEvent("CANCEL_REQUEST_APPROVED", item, 2,
                                "Bếp báo hết nguyên liệu đột xuất");
        }

        @Test
        @DisplayName("approveCookingCancelItem: completes parent order when other items are COMPLETED")
        void shouldCompleteParentOrderWhenRemainingItemsAreCompleted() {
                authenticate(UserRole.SERVICE_STAFF, null);

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.COOKING)
                                .build();

                OrderItem completedItem = OrderItem.builder()
                                .id(800L)
                                .order(order)
                                .menuItem(menuItemPho)
                                .quantity(1)
                                .status(OrderItemStatus.COMPLETED)
                                .build();

                User staffUser = User.builder().id(10L).username("staff").role(UserRole.SERVICE_STAFF).build();
                OrderItem cookingItem = OrderItem.builder()
                                .id(801L)
                                .order(order)
                                .menuItem(menuItemPho)
                                .quantity(1)
                                .unitPrice(BigDecimal.valueOf(65000))
                                .status(OrderItemStatus.COOKING)
                                .cancelRequestStatus("PENDING")
                                .cancelRequestQuantity(1)
                                .terminationReason("Bếp báo hết")
                                .terminatedBy(staffUser)
                                .build();

                when(orderRepository.findByIdForUpdate(901L)).thenReturn(Optional.of(order));
                when(orderItemRepository.findByIdForUpdate(801L)).thenReturn(Optional.of(cookingItem));
                when(orderItemRepository.save(any(OrderItem.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));
                when(stockMovementRepository.findByOrderItemId(801L)).thenReturn(Collections.emptyList());
                when(orderItemRepository.findByOrderId(901L)).thenReturn(List.of(completedItem, cookingItem));

                orderService.approveCookingCancelItem(901L, 801L, staffUser);

                assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);
                verify(orderEventPublisher).publishOrderStatusChanged(order, OrderStatus.COOKING,
                                OrderStatus.COMPLETED);
        }

        @Test
        @DisplayName("requestCancelCookingItem: sets PENDING cancel request and requires reason")
        void shouldRequestCancelCookingItemAndRequireReason() {
                authenticate(UserRole.SERVICE_STAFF, null);

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.COOKING)
                                .build();

                OrderItem item = OrderItem.builder()
                                .id(801L)
                                .order(order)
                                .menuItem(menuItemPho)
                                .quantity(3)
                                .status(OrderItemStatus.COOKING)
                                .build();

                User staffUser = User.builder().id(10L).username("staff").role(UserRole.SERVICE_STAFF).build();
                when(orderRepository.findByIdForUpdate(901L)).thenReturn(Optional.of(order));
                when(orderItemRepository.findByIdForUpdate(801L)).thenReturn(Optional.of(item));

                assertThatThrownBy(() -> orderService.requestCancelCookingItem(901L, 801L,
                                new CancelOrderItemRequest("   ")))
                                .isInstanceOf(BusinessRuleException.class)
                                .hasMessageContaining("lý do hủy");

                when(userRepository.findById(10L)).thenReturn(Optional.of(staffUser));
                when(orderItemRepository.save(any(OrderItem.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                OrderItemResponse resp = orderService.requestCancelCookingItem(
                                901L, 801L, new CancelOrderItemRequest("Khách đổi món", 2));

                assertThat(resp.getCancelRequestStatus()).isEqualTo("PENDING");
                assertThat(resp.getCancelRequestQuantity()).isEqualTo(2);
                verify(orderEventPublisher).publishCancelRequestEvent("CANCEL_REQUEST_CREATED", item, 2,
                                "Khách đổi món");
        }

        @Test
        @DisplayName("approveCookingCancelItem: restores exact proportional stock for remaining COOKING item after partial READY split")
        void shouldRestoreExactStockAfterPartialReadySplit() {
                authenticate(UserRole.SERVICE_STAFF, null);

                Order order = Order.builder()
                                .id(901L)
                                .serviceSession(session1)
                                .status(OrderStatus.COOKING)
                                .build();

                User staffUser = User.builder().id(10L).username("staff").role(UserRole.SERVICE_STAFF).build();
                // Originally 5 portions (-0.750 kg). 3 portions were split to READY, leaving 2
                // portions in COOKING.
                OrderItem remainingCooking = OrderItem.builder()
                                .id(801L)
                                .order(order)
                                .menuItem(menuItemPho)
                                .quantity(2)
                                .unitPrice(BigDecimal.valueOf(65000))
                                .status(OrderItemStatus.COOKING)
                                .cancelRequestStatus("PENDING")
                                .cancelRequestQuantity(2)
                                .terminationReason("Hết thịt bò")
                                .terminatedBy(staffUser)
                                .build();

                StockMovement originalConsumption = StockMovement.builder()
                                .id(301L)
                                .ingredient(beefIngredient)
                                .movementType(StockMovementType.ORDER_CONSUMPTION)
                                .quantityChange(BigDecimal.valueOf(-0.750))
                                .orderItem(remainingCooking)
                                .build();

                beefIngredient.setCurrentStock(BigDecimal.valueOf(9.250));

                when(orderRepository.findByIdForUpdate(901L)).thenReturn(Optional.of(order));
                when(orderItemRepository.findByIdForUpdate(801L)).thenReturn(Optional.of(remainingCooking));
                when(orderItemRepository.save(any(OrderItem.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));
                when(stockMovementRepository.findByOrderItemId(801L)).thenReturn(List.of(originalConsumption));
                when(ingredientRepository.findAllByIdInForUpdate(List.of(201L))).thenReturn(List.of(beefIngredient));
                when(orderItemRepository.sumUncancelledSplitQuantity(801L)).thenReturn(3);
                when(orderItemRepository.findByOrderId(901L)).thenReturn(List.of(remainingCooking));

                orderService.approveCookingCancelItem(901L, 801L, staffUser);

                // Must restore only 2/5 of 0.750 = 0.300 kg (9.250 + 0.300 = 9.550)
                assertThat(beefIngredient.getCurrentStock()).isEqualByComparingTo(BigDecimal.valueOf(9.550));
        }
}
