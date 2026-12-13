package com.roms.unit;

import com.roms.dto.request.CancelOrderItemRequest;
import com.roms.dto.request.CancelOrderRequest;
import com.roms.dto.request.CreateOrderItemRequest;
import com.roms.dto.request.CreateOrderRequest;
import com.roms.dto.request.ReturnOrderItemsRequest;
import com.roms.dto.response.DirectSaleItemDto;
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
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplUnitTest {

    @Mock private OrderRepository orderRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private MenuItemRepository menuItemRepository;
    @Mock private RecipeItemRepository recipeItemRepository;
    @Mock private IngredientRepository ingredientRepository;
    @Mock private StockMovementRepository stockMovementRepository;
    @Mock private ServiceSessionRepository serviceSessionRepository;
    @Mock private BillRepository billRepository;
    @Mock private UserRepository userRepository;
    @Mock private RestaurantSettingService restaurantSettingService;
    @Mock private OrderEventPublisher orderEventPublisher;
    @Mock private MenuAvailabilityService menuAvailabilityService;

    private OrderServiceImpl orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderServiceImpl(
                orderRepository, orderItemRepository, menuItemRepository, recipeItemRepository,
                ingredientRepository, stockMovementRepository, serviceSessionRepository,
                billRepository, userRepository, restaurantSettingService,
                orderEventPublisher, menuAvailabilityService
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void mockAuth(Long userId, UserRole role, Long tableId) {
        UserPrincipal p = new UserPrincipal(userId, "user" + userId, "Password@123", "User", role, tableId, 1L, true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    private ServiceSession activeSession(Long sessionId, Long tableId) {
        RestaurantTable table = new RestaurantTable();
        table.setId(tableId);
        table.setTableCode("T01");
        ServiceSession s = new ServiceSession();
        s.setId(sessionId);
        s.setSessionCode("SES-001");
        s.setTable(table);
        s.setStatus(ServiceSessionStatus.ACTIVE);
        return s;
    }

    private MenuItem availableMenuItem(Long id, String name, BigDecimal taxRate) {
        MenuItem mi = new MenuItem();
        mi.setId(id);
        mi.setName(name);
        mi.setPrice(new BigDecimal("50000"));
        mi.setStatus(MenuItemStatus.AVAILABLE);
        if (taxRate != null) {
            TaxCategory tc = new TaxCategory();
            tc.setId(1L);
            tc.setRate(taxRate);
            mi.setTaxCategory(tc);
        }
        return mi;
    }

    private Ingredient ingredient(Long id, String name, String stock) {
        Ingredient ing = new Ingredient();
        ing.setId(id);
        ing.setName(name);
        ing.setUnit("kg");
        ing.setCurrentStock(new BigDecimal(stock));
        ing.setIsActive(true);
        return ing;
    }

    private RecipeItem recipe(MenuItem mi, Ingredient ing, String qty) {
        RecipeItem r = new RecipeItem();
        r.setMenuItem(mi);
        r.setIngredient(ing);
        r.setQuantityRequired(new BigDecimal(qty));
        return r;
    }

    // ==================== UT-F029: createOrder ====================

    @Test
    @DisplayName("UTCID01 (TC-F029-01) - Staff creates order with multiple items sharing ingredients")
    void createOrder_StaffMultipleItems_DeductsStockInAscOrderAndPublishes() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession session = activeSession(100L, 10L);
        MenuItem m1 = availableMenuItem(1L, "Pho", new BigDecimal("8.00"));
        MenuItem m2 = availableMenuItem(2L, "Bun", new BigDecimal("10.00"));
        Ingredient ing5 = ingredient(5L, "Beef", "10.000");
        Ingredient ing2 = ingredient(2L, "Noodle", "10.000");

        when(serviceSessionRepository.findById(100L)).thenReturn(Optional.of(session));
        when(menuItemRepository.findByIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(m1));
        when(menuItemRepository.findByIdAndIsDeletedFalse(2L)).thenReturn(Optional.of(m2));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of(recipe(m1, ing5, "1.000"), recipe(m1, ing2, "0.500")));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(2L)).thenReturn(List.of(recipe(m2, ing5, "2.000")));
        when(ingredientRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(ing2));
        when(ingredientRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(ing5));
        when(restaurantSettingService.isMenuPriceIncludesVat()).thenReturn(false);
        User u = new User(); u.setId(1L); u.setUsername("service01");
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setId(500L);
            return o;
        });
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateOrderItemRequest i1 = new CreateOrderItemRequest(); i1.setMenuItemId(1L); i1.setQuantity(1);
        CreateOrderItemRequest i2 = new CreateOrderItemRequest(); i2.setMenuItemId(2L); i2.setQuantity(1);
        CreateOrderRequest req = new CreateOrderRequest();
        req.setSessionId(100L);
        req.setItems(List.of(i1, i2));

        OrderResponse res = orderService.createOrder(req);

        assertThat(res.getId()).isEqualTo(500L);
        assertThat(ing5.getCurrentStock()).isEqualByComparingTo("7.000");
        assertThat(ing2.getCurrentStock()).isEqualByComparingTo("9.500");
        verify(stockMovementRepository, times(3)).save(any(StockMovement.class));
        verify(menuAvailabilityService).autoPauseMenuItemsWithInsufficientStock(anySet());
        verify(orderEventPublisher).publishOrderCreated(any(), anyInt());
    }

    @Test
    @DisplayName("UTCID02 (TC-F029-02) - TABLE_ACCOUNT creates order for own table")
    void createOrder_TableAccountOwnTable_SucceedsAndSnapshotsVat() {
        mockAuth(2L, UserRole.TABLE_ACCOUNT, 10L);
        ServiceSession session = activeSession(100L, 10L);
        MenuItem m1 = availableMenuItem(1L, "Pho", new BigDecimal("10.00"));
        Ingredient ing = ingredient(1L, "Beef", "5.000");

        when(serviceSessionRepository.findById(100L)).thenReturn(Optional.of(session));
        when(menuItemRepository.findByIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(m1));
        lenient().when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of(recipe(m1, ing, "1.000")));
        lenient().when(ingredientRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(ing));
        when(restaurantSettingService.isMenuPriceIncludesVat()).thenReturn(true);
        User u2 = new User(); u2.setId(2L); u2.setUsername("user2");
        when(userRepository.findById(2L)).thenReturn(Optional.of(u2));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setId(501L);
            return o;
        });
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateOrderItemRequest i1 = new CreateOrderItemRequest(); i1.setMenuItemId(1L); i1.setQuantity(1);
        CreateOrderRequest req = new CreateOrderRequest();
        req.setSessionId(100L);
        req.setItems(List.of(i1));

        OrderResponse res = orderService.createOrder(req);

        assertThat(res.getItems().get(0).getTaxRate()).isEqualByComparingTo("10.00");
        assertThat(res.getItems().get(0).getIsVatInclusive()).isTrue();
    }

    @Test
    @DisplayName("UTCID03 (TC-F029-03) - TABLE_ACCOUNT wrong table or KITCHEN_STAFF throws ForbiddenException")
    void createOrder_ForbiddenRoleOrTable_ThrowsForbidden() {
        mockAuth(2L, UserRole.TABLE_ACCOUNT, 99L);
        when(serviceSessionRepository.findById(100L)).thenReturn(Optional.of(activeSession(100L, 10L)));
        CreateOrderRequest req = new CreateOrderRequest();
        req.setSessionId(100L);
        assertThatThrownBy(() -> orderService.createOrder(req)).isInstanceOf(ForbiddenException.class);

        mockAuth(3L, UserRole.KITCHEN_STAFF, null);
        assertThatThrownBy(() -> orderService.createOrder(req)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F029-04) - Closed session, empty items, unavailable item, or no recipe throws")
    void createOrder_InvalidStates_ThrowBusinessRule() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession closed = activeSession(100L, 10L);
        closed.setStatus(ServiceSessionStatus.CLOSED);
        when(serviceSessionRepository.findById(100L)).thenReturn(Optional.of(closed));
        CreateOrderRequest req = new CreateOrderRequest();
        req.setSessionId(100L);
        assertThatThrownBy(() -> orderService.createOrder(req))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "SESSION_NOT_ACTIVE");

        ServiceSession active = activeSession(101L, 10L);
        when(serviceSessionRepository.findById(101L)).thenReturn(Optional.of(active));
        req.setSessionId(101L);
        req.setItems(List.of());
        assertThatThrownBy(() -> orderService.createOrder(req))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "EMPTY_ORDER_ITEMS");

        MenuItem paused = availableMenuItem(1L, "Pho", null);
        paused.setStatus(MenuItemStatus.TEMPORARILY_UNAVAILABLE);
        when(menuItemRepository.findByIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(paused));
        CreateOrderItemRequest i1 = new CreateOrderItemRequest(); i1.setMenuItemId(1L); i1.setQuantity(1);
        req.setItems(List.of(i1));
        assertThatThrownBy(() -> orderService.createOrder(req))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "MENU_ITEM_UNAVAILABLE");

        MenuItem noRecipe = availableMenuItem(2L, "Tea", null);
        when(menuItemRepository.findByIdAndIsDeletedFalse(2L)).thenReturn(Optional.of(noRecipe));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(2L)).thenReturn(List.of());
        i1.setMenuItemId(2L);
        assertThatThrownBy(() -> orderService.createOrder(req))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "NO_RECIPE");
    }

    @Test
    @DisplayName("UTCID05 (TC-F029-05) - Combined BOM exceeding shared ingredient stock throws INSUFFICIENT_STOCK")
    void createOrder_CombinedBomExceedsStock_ThrowsWithZeroSaves() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession session = activeSession(100L, 10L);
        MenuItem m1 = availableMenuItem(1L, "Pho", null);
        MenuItem m2 = availableMenuItem(2L, "Bun", null);
        Ingredient beef = ingredient(1L, "Beef", "2.500");

        when(serviceSessionRepository.findById(100L)).thenReturn(Optional.of(session));
        when(menuItemRepository.findByIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(m1));
        when(menuItemRepository.findByIdAndIsDeletedFalse(2L)).thenReturn(Optional.of(m2));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of(recipe(m1, beef, "2.000")));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(2L)).thenReturn(List.of(recipe(m2, beef, "1.000")));
        when(ingredientRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(beef));

        CreateOrderItemRequest i1 = new CreateOrderItemRequest(); i1.setMenuItemId(1L); i1.setQuantity(1);
        CreateOrderItemRequest i2 = new CreateOrderItemRequest(); i2.setMenuItemId(2L); i2.setQuantity(1);
        CreateOrderRequest req = new CreateOrderRequest();
        req.setSessionId(100L);
        req.setItems(List.of(i1, i2));

        assertThatThrownBy(() -> orderService.createOrder(req))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INSUFFICIENT_STOCK");
        verify(orderRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTCID06 (TC-F029-06) - Boundary exact stock succeeds while 0.001 short throws")
    void createOrder_ExactStockVsShort_Behavior() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession session = activeSession(100L, 10L);
        MenuItem m1 = availableMenuItem(1L, "Pho", null);
        Ingredient beefExact = ingredient(1L, "Beef", "2.000");

        when(serviceSessionRepository.findById(100L)).thenReturn(Optional.of(session));
        when(menuItemRepository.findByIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(m1));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of(recipe(m1, beefExact, "2.000")));
        when(ingredientRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(beefExact));
        when(restaurantSettingService.isMenuPriceIncludesVat()).thenReturn(false);
        User u1 = new User(); u1.setId(1L); u1.setUsername("service01");
        when(userRepository.findById(1L)).thenReturn(Optional.of(u1));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateOrderItemRequest i1 = new CreateOrderItemRequest(); i1.setMenuItemId(1L); i1.setQuantity(1);
        CreateOrderRequest req = new CreateOrderRequest();
        req.setSessionId(100L);
        req.setItems(List.of(i1));

        orderService.createOrder(req);
        assertThat(beefExact.getCurrentStock()).isEqualByComparingTo("0.000");

        Ingredient beefShort = ingredient(1L, "Beef", "1.999");
        when(ingredientRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(beefShort));
        assertThatThrownBy(() -> orderService.createOrder(req))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INSUFFICIENT_STOCK");
    }

    @Test
    @DisplayName("UTCID07 (TC-F029-07) - Null taxCategory falls back to 8.00")
    void createOrder_NullTaxCategory_DefaultsTo8() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession session = activeSession(100L, 10L);
        MenuItem m1 = availableMenuItem(1L, "Pho", null);
        Ingredient ing = ingredient(1L, "Beef", "5.000");

        when(serviceSessionRepository.findById(100L)).thenReturn(Optional.of(session));
        when(menuItemRepository.findByIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(m1));
        lenient().when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of(recipe(m1, ing, "1.000")));
        lenient().when(ingredientRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(ing));
        when(restaurantSettingService.isMenuPriceIncludesVat()).thenReturn(false);
        User u1 = new User(); u1.setId(1L); u1.setUsername("service01");
        when(userRepository.findById(1L)).thenReturn(Optional.of(u1));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateOrderItemRequest i1 = new CreateOrderItemRequest(); i1.setMenuItemId(1L); i1.setQuantity(1);
        CreateOrderRequest req = new CreateOrderRequest();
        req.setSessionId(100L);
        req.setItems(List.of(i1));

        OrderResponse res = orderService.createOrder(req);
        assertThat(res.getItems().get(0).getTaxRate()).isEqualByComparingTo("8.00");
    }

    // ==================== UT-F030: cancelOrder ====================

    @Test
    @DisplayName("UTCID01 (TC-F030-01) - Staff cancels PENDING order and restores stock")
    void cancelOrder_PendingOrder_RestoresStockAndPublishes() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession session = activeSession(100L, 10L);
        Order order = new Order();
        order.setId(50L);
        order.setStatus(OrderStatus.PENDING);
        order.setServiceSession(session);
        MenuItem m1 = availableMenuItem(1L, "Pho", null);
        Ingredient ing = ingredient(1L, "Beef", "5.000");

        OrderItem item1 = OrderItem.builder().id(10L).order(order).menuItem(m1).quantity(2).unitPrice(m1.getPrice()).status(OrderItemStatus.PENDING).build();

        when(orderRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(order));
        User u1 = new User(); u1.setId(1L); u1.setUsername("service01");
        when(userRepository.findById(1L)).thenReturn(Optional.of(u1));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.findByOrderIdWithMenuItem(50L)).thenReturn(List.of(item1));
        StockMovement sm = StockMovement.builder().ingredient(ing).movementType(StockMovementType.ORDER_CONSUMPTION).quantityChange(new BigDecimal("-2.000")).orderItem(item1).build();
        when(stockMovementRepository.findByOrderItemId(10L)).thenReturn(List.of(sm));
        when(ingredientRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(ing));

        OrderResponse res = orderService.cancelOrder(50L, new CancelOrderRequest());

        assertThat(res.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(item1.getStatus()).isEqualTo(OrderItemStatus.CANCELLED);
        assertThat(ing.getCurrentStock()).isEqualByComparingTo("7.000");
        verify(orderEventPublisher).publishOrderStatusChanged(eq(order), eq(OrderStatus.PENDING), eq(OrderStatus.CANCELLED));
    }

    @Test
    @DisplayName("UTCID02 (TC-F030-02) - Non-PENDING order throws INVALID_ORDER_STATUS")
    void cancelOrder_NotPending_Throws() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        Order order = new Order();
        order.setId(50L);
        order.setStatus(OrderStatus.COOKING);
        order.setServiceSession(activeSession(100L, 10L));
        when(orderRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.cancelOrder(50L, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_ORDER_STATUS");
    }

    @Test
    @DisplayName("UTCID03 (TC-F030-03) - TABLE_ACCOUNT cancelling another table's order throws ForbiddenException")
    void cancelOrder_TableAccountWrongTable_ThrowsForbidden() {
        mockAuth(2L, UserRole.TABLE_ACCOUNT, 99L);
        Order order = new Order();
        order.setId(50L);
        order.setStatus(OrderStatus.PENDING);
        order.setServiceSession(activeSession(100L, 10L));
        when(orderRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.cancelOrder(50L, null))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F030-04) - Mixed PENDING and CANCELLED items restores stock only for PENDING")
    void cancelOrder_MixedPendingAndCancelled_RestoresOnlyPending() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        Order order = new Order();
        order.setId(50L);
        order.setStatus(OrderStatus.PENDING);
        order.setServiceSession(activeSession(100L, 10L));
        MenuItem m1 = availableMenuItem(1L, "Pho", null);
        Ingredient ing = ingredient(1L, "Beef", "5.000");

        OrderItem pending = OrderItem.builder().id(10L).order(order).menuItem(m1).quantity(1).unitPrice(m1.getPrice()).status(OrderItemStatus.PENDING).build();
        OrderItem cancelled = OrderItem.builder().id(11L).order(order).menuItem(m1).quantity(2).unitPrice(m1.getPrice()).status(OrderItemStatus.CANCELLED).build();

        when(orderRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(order));
        User u1 = new User(); u1.setId(1L); u1.setUsername("service01");
        when(userRepository.findById(1L)).thenReturn(Optional.of(u1));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.findByOrderIdWithMenuItem(50L)).thenReturn(List.of(pending, cancelled));
        StockMovement sm = StockMovement.builder().ingredient(ing).movementType(StockMovementType.ORDER_CONSUMPTION).quantityChange(new BigDecimal("-1.000")).orderItem(pending).build();
        when(stockMovementRepository.findByOrderItemId(10L)).thenReturn(List.of(sm));
        when(ingredientRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(ing));

        orderService.cancelOrder(50L, null);

        assertThat(ing.getCurrentStock()).isEqualByComparingTo("6.000");
    }

    @Test
    @DisplayName("UTCID05 (TC-F030-05) - PENDING order with COOKING item skips non-PENDING item")
    void cancelOrder_PendingOrderWithCookingItem_SkipsCookingItem() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        Order order = new Order();
        order.setId(50L);
        order.setStatus(OrderStatus.PENDING);
        order.setServiceSession(activeSession(100L, 10L));
        MenuItem m1 = availableMenuItem(1L, "Pho", null);
        OrderItem cooking = OrderItem.builder().id(11L).order(order).menuItem(m1).quantity(1).unitPrice(m1.getPrice()).status(OrderItemStatus.COOKING).build();

        when(orderRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(order));
        User u1 = new User(); u1.setId(1L); u1.setUsername("service01");
        when(userRepository.findById(1L)).thenReturn(Optional.of(u1));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.findByOrderIdWithMenuItem(50L)).thenReturn(List.of(cooking));

        orderService.cancelOrder(50L, null);

        assertThat(cooking.getStatus()).isEqualTo(OrderItemStatus.COOKING);
        verify(stockMovementRepository, never()).save(any());
    }

    // ==================== UT-F031: cancelOrderItem ====================

    @Test
    @DisplayName("UTCID01 (TC-F031-01) - Full cancel of last active item auto-cancels parent PENDING order")
    void cancelOrderItem_LastActiveItem_AutoCancelsParentOrder() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        Order order = new Order();
        order.setId(50L);
        order.setStatus(OrderStatus.PENDING);
        order.setServiceSession(activeSession(100L, 10L));
        MenuItem m1 = availableMenuItem(1L, "Pho", null);
        Ingredient ing = ingredient(1L, "Beef", "5.000");
        OrderItem item = OrderItem.builder().id(10L).order(order).menuItem(m1).quantity(1).unitPrice(m1.getPrice()).status(OrderItemStatus.PENDING).build();

        when(orderItemRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(item));
        when(userRepository.findById(1L)).thenReturn(Optional.empty());
        lenient().when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of(recipe(m1, ing, "1.000")));
        lenient().when(ingredientRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(ing));
        when(orderItemRepository.findByOrderId(50L)).thenReturn(List.of(item));

        OrderItemResponse res = orderService.cancelOrderItem(50L, 10L, null);

        assertThat(res.getStatus()).isEqualTo(OrderItemStatus.CANCELLED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        verify(orderEventPublisher).publishOrderStatusChanged(eq(order), eq(OrderStatus.PENDING), eq(OrderStatus.CANCELLED));
        verify(orderEventPublisher).publishOrderItemStatusChanged(eq(item), eq(OrderItemStatus.PENDING), eq(OrderItemStatus.CANCELLED));
    }

    @Test
    @DisplayName("UTCID02 (TC-F031-02) - Partial cancel splits item and restores proportional stock (HALF_UP scale 3)")
    void cancelOrderItem_PartialCancel_SplitsAndRestoresProportionalStock() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        Order order = new Order();
        order.setId(50L);
        order.setStatus(OrderStatus.PENDING);
        order.setServiceSession(activeSession(100L, 10L));
        MenuItem m1 = availableMenuItem(1L, "Pho", null);
        Ingredient ing = ingredient(1L, "Beef", "1.000");
        OrderItem item = OrderItem.builder().id(10L).order(order).menuItem(m1).quantity(3).unitPrice(m1.getPrice()).status(OrderItemStatus.PENDING).build();

        when(orderItemRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(item));
        when(userRepository.findById(1L)).thenReturn(Optional.empty());
        StockMovement sm = StockMovement.builder().ingredient(ing).movementType(StockMovementType.ORDER_CONSUMPTION).quantityChange(new BigDecimal("-3.000")).orderItem(item).build();
        when(stockMovementRepository.findByOrderItemId(10L)).thenReturn(List.of(sm));
        when(ingredientRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(ing));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));

        CancelOrderItemRequest req = new CancelOrderItemRequest();
        req.setQuantity(1);
        req.setReason("Customer changed mind");

        OrderItemResponse res = orderService.cancelOrderItem(50L, 10L, req);

        assertThat(item.getQuantity()).isEqualTo(2);
        assertThat(res.getQuantity()).isEqualTo(1);
        assertThat(res.getStatus()).isEqualTo(OrderItemStatus.CANCELLED);
        assertThat(ing.getCurrentStock()).isEqualByComparingTo("2.000");
    }

    @Test
    @DisplayName("UTCID03 (TC-F031-03) - Item not PENDING or wrong orderId throws")
    void cancelOrderItem_NotPendingOrWrongOrder_Throws() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        Order order = new Order(); order.setId(50L); order.setServiceSession(activeSession(100L, 10L));
        OrderItem cooking = OrderItem.builder().id(10L).order(order).status(OrderItemStatus.COOKING).build();
        when(orderItemRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(cooking));

        assertThatThrownBy(() -> orderService.cancelOrderItem(50L, 10L, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_ORDER_ITEM_STATUS");

        assertThatThrownBy(() -> orderService.cancelOrderItem(999L, 10L, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F031-04) - cancelQty <= 0 or > currentQty throws INVALID_CANCEL_QUANTITY")
    void cancelOrderItem_InvalidCancelQty_Throws() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        Order order = new Order(); order.setId(50L); order.setServiceSession(activeSession(100L, 10L));
        OrderItem item = OrderItem.builder().id(10L).order(order).quantity(2).status(OrderItemStatus.PENDING).build();
        when(orderItemRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(item));

        CancelOrderItemRequest zero = new CancelOrderItemRequest(); zero.setQuantity(0);
        assertThatThrownBy(() -> orderService.cancelOrderItem(50L, 10L, zero))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_CANCEL_QUANTITY");

        CancelOrderItemRequest over = new CancelOrderItemRequest(); over.setQuantity(3);
        assertThatThrownBy(() -> orderService.cancelOrderItem(50L, 10L, over))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_CANCEL_QUANTITY");
    }

    @Test
    @DisplayName("UTCID05 (TC-F031-05) - cancelOrderItem does not reject CLOSED session if item is PENDING")
    void cancelOrderItem_ClosedSession_StillAllowsPendingItemCancel() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession closed = activeSession(100L, 10L);
        closed.setStatus(ServiceSessionStatus.CLOSED);
        Order order = new Order(); order.setId(50L); order.setStatus(OrderStatus.PENDING); order.setServiceSession(closed);
        MenuItem m1 = availableMenuItem(1L, "Pho", null);
        Ingredient ing = ingredient(1L, "Beef", "5.000");
        OrderItem item = OrderItem.builder().id(10L).order(order).menuItem(m1).quantity(1).unitPrice(m1.getPrice()).status(OrderItemStatus.PENDING).build();

        when(orderItemRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(item));
        when(userRepository.findById(1L)).thenReturn(Optional.empty());
        lenient().when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of(recipe(m1, ing, "1.000")));
        lenient().when(ingredientRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(ing));
        when(orderItemRepository.findByOrderId(50L)).thenReturn(List.of(item));

        OrderItemResponse res = orderService.cancelOrderItem(50L, 10L, null);
        assertThat(res.getStatus()).isEqualTo(OrderItemStatus.CANCELLED);
    }

    // ==================== UT-F032: returnSessionDirectSaleItems ====================

    private ReturnOrderItemsRequest returnReq(Long itemId, int targetQty) {
        ReturnOrderItemsRequest.ItemReturnDto d = new ReturnOrderItemsRequest.ItemReturnDto();
        d.setOrderItemId(itemId);
        d.setReturnQuantity(targetQty);
        ReturnOrderItemsRequest req = new ReturnOrderItemsRequest();
        req.setItems(List.of(d));
        return req;
    }

    @Test
    @DisplayName("UTCID01 (TC-F032-01) - Return 2 of 5 direct-sale items increases stock by 2x BOM")
    void returnSessionDirectSaleItems_PositiveDelta_IncreasesStock() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession session = activeSession(100L, 10L);
        Order order = new Order(); order.setId(50L); order.setServiceSession(session);
        MenuItem drink = availableMenuItem(1L, "Coke", null);
        drink.setIsDirectSale(true);
        Ingredient can = ingredient(1L, "Coke Can", "10.000");
        OrderItem item = OrderItem.builder().id(10L).order(order).menuItem(drink).quantity(5).returnedQuantity(0).unitPrice(drink.getPrice()).status(OrderItemStatus.COMPLETED).build();

        when(serviceSessionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(session));
        when(billRepository.existsByServiceSessionId(100L)).thenReturn(false);
        when(orderItemRepository.findAllByIdInForUpdate(List.of(10L))).thenReturn(List.of(item));
        when(recipeItemRepository.findByMenuItemIdInWithIngredient(anySet())).thenReturn(List.of(recipe(drink, can, "1.000")));
        when(ingredientRepository.findAllByIdInForUpdate(List.of(1L))).thenReturn(List.of(can));
        when(userRepository.findById(1L)).thenReturn(Optional.empty());
        when(serviceSessionRepository.existsById(100L)).thenReturn(true);
        when(orderItemRepository.findDirectSaleItemsBySessionId(100L)).thenReturn(List.of(item));

        List<DirectSaleItemDto> res = orderService.returnSessionDirectSaleItems(100L, returnReq(10L, 2));

        assertThat(res).hasSize(1);
        assertThat(item.getReturnedQuantity()).isEqualTo(2);
        assertThat(can.getCurrentStock()).isEqualByComparingTo("12.000");
        verify(stockMovementRepository).saveAll(anyList());
    }

    @Test
    @DisplayName("UTCID02 (TC-F032-02) - Reduce returnedQuantity from 3 to 1 decreases stock by 2x BOM")
    void returnSessionDirectSaleItems_NegativeDelta_DecreasesStock() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession session = activeSession(100L, 10L);
        Order order = new Order(); order.setId(50L); order.setServiceSession(session);
        MenuItem drink = availableMenuItem(1L, "Coke", null);
        drink.setIsDirectSale(true);
        Ingredient can = ingredient(1L, "Coke Can", "10.000");
        OrderItem item = OrderItem.builder().id(10L).order(order).menuItem(drink).quantity(5).returnedQuantity(3).unitPrice(drink.getPrice()).status(OrderItemStatus.COMPLETED).build();

        when(serviceSessionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(session));
        when(billRepository.existsByServiceSessionId(100L)).thenReturn(false);
        when(orderItemRepository.findAllByIdInForUpdate(List.of(10L))).thenReturn(List.of(item));
        when(recipeItemRepository.findByMenuItemIdInWithIngredient(anySet())).thenReturn(List.of(recipe(drink, can, "1.000")));
        when(ingredientRepository.findAllByIdInForUpdate(List.of(1L))).thenReturn(List.of(can));
        when(userRepository.findById(1L)).thenReturn(Optional.empty());
        when(serviceSessionRepository.existsById(100L)).thenReturn(true);
        when(orderItemRepository.findDirectSaleItemsBySessionId(100L)).thenReturn(List.of(item));

        orderService.returnSessionDirectSaleItems(100L, returnReq(10L, 1));

        assertThat(item.getReturnedQuantity()).isEqualTo(1);
        assertThat(can.getCurrentStock()).isEqualByComparingTo("8.000");
    }

    @Test
    @DisplayName("UTCID03 (TC-F032-03) - Closed session, existing bill, non-COMPLETED, or non-direct-sale throws")
    void returnSessionDirectSaleItems_InvalidStates_Throw() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession closed = activeSession(100L, 10L);
        closed.setStatus(ServiceSessionStatus.CLOSED);
        when(serviceSessionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(closed));
        assertThatThrownBy(() -> orderService.returnSessionDirectSaleItems(100L, returnReq(10L, 1)))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "SESSION_NOT_ACTIVE");

        ServiceSession active = activeSession(100L, 10L);
        when(serviceSessionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(active));
        when(billRepository.existsByServiceSessionId(100L)).thenReturn(true);
        assertThatThrownBy(() -> orderService.returnSessionDirectSaleItems(100L, returnReq(10L, 1)))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "BILL_ALREADY_EXISTS");

        when(billRepository.existsByServiceSessionId(100L)).thenReturn(false);
        Order order = new Order(); order.setId(50L); order.setServiceSession(active);
        MenuItem nonDirect = availableMenuItem(1L, "Pho", null); nonDirect.setIsDirectSale(false);
        OrderItem cooking = OrderItem.builder().id(10L).order(order).menuItem(nonDirect).quantity(2).status(OrderItemStatus.COOKING).build();
        when(orderItemRepository.findAllByIdInForUpdate(List.of(10L))).thenReturn(List.of(cooking));
        assertThatThrownBy(() -> orderService.returnSessionDirectSaleItems(100L, returnReq(10L, 1)))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "ITEM_NOT_COMPLETED");

        OrderItem notDirect = OrderItem.builder().id(10L).order(order).menuItem(nonDirect).quantity(2).status(OrderItemStatus.COMPLETED).build();
        when(orderItemRepository.findAllByIdInForUpdate(List.of(10L))).thenReturn(List.of(notDirect));
        assertThatThrownBy(() -> orderService.returnSessionDirectSaleItems(100L, returnReq(10L, 1)))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "NOT_DIRECT_SALE");
    }

    @Test
    @DisplayName("UTCID04 (TC-F032-04) - targetReturn < 0 or > quantity throws INVALID_RETURN_QUANTITY")
    void returnSessionDirectSaleItems_OutOfBoundsTarget_Throws() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession active = activeSession(100L, 10L);
        Order order = new Order(); order.setId(50L); order.setServiceSession(active);
        MenuItem drink = availableMenuItem(1L, "Coke", null); drink.setIsDirectSale(true);
        OrderItem item = OrderItem.builder().id(10L).order(order).menuItem(drink).quantity(5).status(OrderItemStatus.COMPLETED).build();

        when(serviceSessionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(active));
        when(billRepository.existsByServiceSessionId(100L)).thenReturn(false);
        when(orderItemRepository.findAllByIdInForUpdate(List.of(10L))).thenReturn(List.of(item));

        assertThatThrownBy(() -> orderService.returnSessionDirectSaleItems(100L, returnReq(10L, -1)))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_RETURN_QUANTITY");

        assertThatThrownBy(() -> orderService.returnSessionDirectSaleItems(100L, returnReq(10L, 6)))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_RETURN_QUANTITY");
    }

    @Test
    @DisplayName("UTCID05 (TC-F032-05) - Zero delta skips ingredient locks")
    void returnSessionDirectSaleItems_ZeroDelta_SkipsIngredientLocks() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession active = activeSession(100L, 10L);
        Order order = new Order(); order.setId(50L); order.setServiceSession(active);
        MenuItem drink = availableMenuItem(1L, "Coke", null); drink.setIsDirectSale(true);
        OrderItem item = OrderItem.builder().id(10L).order(order).menuItem(drink).quantity(5).returnedQuantity(2).status(OrderItemStatus.COMPLETED).build();

        when(serviceSessionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(active));
        when(billRepository.existsByServiceSessionId(100L)).thenReturn(false);
        when(orderItemRepository.findAllByIdInForUpdate(List.of(10L))).thenReturn(List.of(item));
        when(serviceSessionRepository.existsById(100L)).thenReturn(true);
        when(orderItemRepository.findDirectSaleItemsBySessionId(100L)).thenReturn(List.of(item));

        orderService.returnSessionDirectSaleItems(100L, returnReq(10L, 2));

        verify(ingredientRepository, never()).findAllByIdInForUpdate(anyList());
        verify(stockMovementRepository, never()).save(any());
    }

    // ==================== UT-F050: completeOrderItem ====================

    @Test
    @DisplayName("UTCID01 (TC-F050-01) - SERVICE_STAFF completes READY item while sibling is COOKING")
    void completeOrderItem_SiblingStillCooking_OrderRemainsCooking() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        Order order = new Order(); order.setId(50L); order.setStatus(OrderStatus.COOKING); order.setServiceSession(activeSession(100L, 10L));
        MenuItem m1 = availableMenuItem(1L, "Pho", null);
        OrderItem item = OrderItem.builder().id(10L).order(order).menuItem(m1).quantity(1).unitPrice(m1.getPrice()).status(OrderItemStatus.READY).build();
        OrderItem sibling = OrderItem.builder().id(11L).order(order).menuItem(m1).quantity(1).unitPrice(m1.getPrice()).status(OrderItemStatus.COOKING).build();

        when(orderRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(item));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.findByOrderIdWithMenuItem(50L)).thenReturn(List.of(item, sibling));

        OrderItemResponse res = orderService.completeOrderItem(50L, 10L);

        assertThat(res.getStatus()).isEqualTo(OrderItemStatus.COMPLETED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.COOKING);
        verify(orderEventPublisher, never()).publishOrderStatusChanged(any(), any(), any());
    }

    @Test
    @DisplayName("UTCID02 (TC-F050-02) - Completing last active READY item auto-completes parent order")
    void completeOrderItem_LastActiveItem_CompletesParentOrder() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        Order order = new Order(); order.setId(50L); order.setStatus(OrderStatus.COOKING); order.setServiceSession(activeSession(100L, 10L));
        MenuItem m1 = availableMenuItem(1L, "Pho", null);
        OrderItem item = OrderItem.builder().id(10L).order(order).menuItem(m1).quantity(1).unitPrice(m1.getPrice()).status(OrderItemStatus.READY).build();
        OrderItem cancelled = OrderItem.builder().id(11L).order(order).menuItem(m1).quantity(1).unitPrice(m1.getPrice()).status(OrderItemStatus.CANCELLED).build();

        when(orderRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(item));
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.findByOrderIdWithMenuItem(50L)).thenReturn(List.of(item, cancelled));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderItemResponse res = orderService.completeOrderItem(50L, 10L);

        assertThat(res.getStatus()).isEqualTo(OrderItemStatus.COMPLETED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        verify(orderEventPublisher).publishOrderStatusChanged(eq(order), eq(OrderStatus.COOKING), eq(OrderStatus.COMPLETED));
    }

    @Test
    @DisplayName("UTCID03 (TC-F050-03) - KITCHEN_STAFF or TABLE_ACCOUNT cannot completeOrderItem")
    void completeOrderItem_UnauthorizedRole_ThrowsForbidden() {
        mockAuth(3L, UserRole.KITCHEN_STAFF, null);
        assertThatThrownBy(() -> orderService.completeOrderItem(50L, 10L)).isInstanceOf(ForbiddenException.class);

        mockAuth(4L, UserRole.TABLE_ACCOUNT, 10L);
        assertThatThrownBy(() -> orderService.completeOrderItem(50L, 10L)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F050-04) - Item not READY or wrong orderId throws")
    void completeOrderItem_NotReadyOrWrongOrder_Throws() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        Order order = new Order(); order.setId(50L); order.setServiceSession(activeSession(100L, 10L));
        OrderItem cooking = OrderItem.builder().id(10L).order(order).status(OrderItemStatus.COOKING).build();
        when(orderRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(cooking));

        assertThatThrownBy(() -> orderService.completeOrderItem(50L, 10L))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_ITEM_STATUS");

        assertThatThrownBy(() -> orderService.completeOrderItem(999L, 10L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private jakarta.validation.Validator dtoValidator() {
        return jakarta.validation.Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("UTCID08 (TC-F029-08) - CreateOrderRequest null sessionId and empty items fail @NotNull/@NotEmpty")
    void createOrder_MissingRequiredDtoFields_Violations() {
        CreateOrderRequest req = CreateOrderRequest.builder().sessionId(null).items(List.of()).build();
        assertThat(dtoValidator().validate(req)).extracting(cv -> cv.getPropertyPath().toString())
                .contains("sessionId", "items");
    }

    @Test
    @DisplayName("UTCID09 (TC-F029-09) - CreateOrderItemRequest quantity min-1 (0) fails and min (1) passes")
    void createOrder_ItemQuantityMinBoundary() {
        var v = dtoValidator();
        CreateOrderRequest req = CreateOrderRequest.builder()
                .sessionId(10L)
                .items(List.of(CreateOrderItemRequest.builder().menuItemId(1L).quantity(0).build()))
                .build();
        assertThat(v.validate(req)).hasSize(1);
        req.getItems().get(0).setQuantity(1);
        assertThat(v.validate(req)).isEmpty();
    }

    @Test
    @DisplayName("UTCID10 (TC-F029-10) - CreateOrderItemRequest negative quantity and null menuItemId fail")
    void createOrder_NegativeQtyAndNullMenuId_Fail() {
        CreateOrderRequest req = CreateOrderRequest.builder()
                .sessionId(10L)
                .items(List.of(CreateOrderItemRequest.builder().menuItemId(null).quantity(-1).build()))
                .build();
        assertThat(dtoValidator().validate(req)).hasSize(2);
    }

    @Test
    @DisplayName("UTCID11 (TC-F029-11) - CreateOrderItemRequest note max (255) passes and max+1 (256) fails")
    void createOrder_ItemNoteMaxBoundary() {
        var v = dtoValidator();
        CreateOrderRequest req = CreateOrderRequest.builder()
                .sessionId(10L)
                .items(List.of(CreateOrderItemRequest.builder().menuItemId(1L).quantity(1).note("N".repeat(255)).build()))
                .build();
        assertThat(v.validate(req)).isEmpty();
        req.getItems().get(0).setNote("N".repeat(256));
        assertThat(v.validate(req)).hasSize(1);
    }
}
