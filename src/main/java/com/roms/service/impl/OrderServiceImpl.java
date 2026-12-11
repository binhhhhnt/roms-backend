package com.roms.service.impl;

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
import com.roms.security.SecurityUtils;
import com.roms.security.UserPrincipal;
import com.roms.service.OrderService;
import com.roms.service.RestaurantSettingService;
import com.roms.service.MenuAvailabilityService;
import com.roms.websocket.OrderEventPublisher;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final MenuItemRepository menuItemRepository;
    private final RecipeItemRepository recipeItemRepository;
    private final IngredientRepository ingredientRepository;
    private final StockMovementRepository stockMovementRepository;
    private final ServiceSessionRepository serviceSessionRepository;
    private final BillRepository billRepository;
    private final UserRepository userRepository;
    private final RestaurantSettingService restaurantSettingService;
    private final OrderEventPublisher orderEventPublisher;
    private final MenuAvailabilityService menuAvailabilityService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.roms.service.PrinterService printerService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private KitchenStationRepository kitchenStationRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private RestaurantTableRepository restaurantTableRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private BillItemRepository billItemRepository;

    private boolean isTableAssignedToSession(Long tableId, ServiceSession session) {
        if (tableId == null || session == null) {
            return false;
        }
        if (session.getTable() != null && tableId.equals(session.getTable().getId())) {
            return true;
        }
        if (restaurantTableRepository != null) {
            return restaurantTableRepository.findWithAreaById(tableId)
                    .map(t -> t.getMergedIntoSession() != null
                            && t.getMergedIntoSession().getStatus() == ServiceSessionStatus.ACTIVE
                            && session.getId().equals(t.getMergedIntoSession().getId()))
                    .orElse(false);
        }
        return false;
    }

    @PersistenceContext
    private EntityManager entityManager;

    private void refreshEntity(Object entity) {
        if (entityManager != null) {
            try {
                entityManager.refresh(entity);
            } catch (Exception e) {
                log.debug("Entity refresh skipped: {}", e.getMessage());
            }
        }
    }

    @Override
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));

        UserRole role = currentUser.getRole();
        if (role != UserRole.TABLE_ACCOUNT && role != UserRole.SERVICE_STAFF
                && role != UserRole.CASHIER_STAFF && role != UserRole.OWNER) {
            throw new ForbiddenException("Role '" + role + "' is not permitted to create orders");
        }

        ServiceSession session = serviceSessionRepository.findById(request.getSessionId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "SERVICE_SESSION_NOT_FOUND",
                        "Service session not found with id: " + request.getSessionId()));

        if (session.getStatus() != ServiceSessionStatus.ACTIVE) {
            throw new BusinessRuleException("SESSION_NOT_ACTIVE", "Service session is not ACTIVE");
        }

        if (role == UserRole.TABLE_ACCOUNT) {
            Long userTableId = currentUser.getTableId();
            if (!isTableAssignedToSession(userTableId, session)) {
                throw new ForbiddenException("Table account cannot place orders for other tables");
            }
        }

        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new BusinessRuleException("EMPTY_ORDER_ITEMS", "Order must contain at least one item");
        }

        // 1. Validate all menu items are AVAILABLE and compute aggregate ingredient
        // requirements (batch-load recipes to avoid N+1)
        Set<Long> requestedMenuItemIds = request.getItems().stream()
                .map(CreateOrderItemRequest::getMenuItemId)
                .collect(Collectors.toSet());
        Map<Long, MenuItem> menuItemMap = menuItemRepository.findAllByIdInAndIsDeletedFalseWithStation(requestedMenuItemIds)
                .stream()
                .collect(Collectors.toMap(MenuItem::getId, m -> m));
        List<RecipeItem> allRecipes = recipeItemRepository.findByMenuItemIdInWithIngredient(requestedMenuItemIds);
        Map<Long, List<RecipeItem>> recipeMap = allRecipes.stream()
                .collect(Collectors.groupingBy(r -> r.getMenuItem().getId()));
        Map<Long, BigDecimal> aggregatedRequirements = new HashMap<>();

        for (CreateOrderItemRequest line : request.getItems()) {
            MenuItem menuItem = menuItemMap.computeIfAbsent(line.getMenuItemId(), id -> menuItemRepository.findByIdAndIsDeletedFalse(id)
                    .orElseThrow(() -> new ResourceNotFoundException("MENU_ITEM_NOT_FOUND", "Menu item not found with id: " + id)));

            if (menuItem.getStatus() != MenuItemStatus.AVAILABLE) {
                throw new BusinessRuleException("MENU_ITEM_UNAVAILABLE",
                        "Menu item '" + menuItem.getName() + "' is currently " + menuItem.getStatus(),
                        Map.of(
                                "menuItemId", menuItem.getId(),
                                "name", menuItem.getName(),
                                "status", menuItem.getStatus().name()));
            }

            List<RecipeItem> recipes = recipeMap.getOrDefault(menuItem.getId(), Collections.emptyList());

            if (recipes.isEmpty()) {
                throw new BusinessRuleException("NO_RECIPE",
                        "Món '" + menuItem.getName()
                                + "' chưa được thiết lập định lượng nguyên liệu (BOM) nên không thể đặt hàng",
                        Map.of(
                                "menuItemId", menuItem.getId(),
                                "name", menuItem.getName()));
            }

            for (RecipeItem recipe : recipes) {
                Long ingId = recipe.getIngredient().getId();
                BigDecimal perItem = recipe.getQuantityRequired();
                BigDecimal totalLine = perItem.multiply(BigDecimal.valueOf(line.getQuantity()));
                aggregatedRequirements.merge(ingId, totalLine, BigDecimal::add);
            }
        }

        // 2. Lock ingredients in consistent ascending ID order in a single batch query
        // Detach JOIN FETCHed ingredients first so findAllByIdInForUpdate reads fresh stock from DB without N refresh queries
        if (entityManager != null) {
            allRecipes.stream()
                    .map(RecipeItem::getIngredient)
                    .filter(Objects::nonNull)
                    .distinct()
                    .filter(entityManager::contains)
                    .forEach(entityManager::detach);
        }
        List<Long> sortedIngIds = aggregatedRequirements.keySet().stream().sorted().toList();
        Map<Long, Ingredient> lockedIngredients = new LinkedHashMap<>();
        if (!sortedIngIds.isEmpty()) {
            for (Ingredient ing : ingredientRepository.findAllByIdInForUpdate(sortedIngIds)) {
                lockedIngredients.put(ing.getId(), ing);
            }
            if (lockedIngredients.size() != sortedIngIds.size()) {
                Long missingId = sortedIngIds.stream()
                        .filter(id -> !lockedIngredients.containsKey(id))
                        .findFirst()
                        .orElse(null);
                throw new ResourceNotFoundException("Ingredient not found with id: " + missingId);
            }
        }

        // 3. Check sufficiency for each locked ingredient; reject entire order if any
        // is insufficient
        List<Long> insufficientIngIds = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> entry : aggregatedRequirements.entrySet()) {
            Long ingId = entry.getKey();
            BigDecimal required = entry.getValue();
            Ingredient ing = lockedIngredients.get(ingId);
            if (ing.getCurrentStock().compareTo(required) < 0) {
                insufficientIngIds.add(ingId);
            }
        }

        if (!insufficientIngIds.isEmpty()) {
            List<Map<String, Object>> affectedMenuItems = new ArrayList<>();
            List<Map<String, Object>> insufficientList = new ArrayList<>();

            for (CreateOrderItemRequest line : request.getItems()) {
                MenuItem item = menuItemMap.get(line.getMenuItemId());
                List<RecipeItem> recipes = recipeMap.get(item.getId());
                boolean usesInsufficient = recipes.stream()
                        .anyMatch(r -> insufficientIngIds.contains(r.getIngredient().getId()));

                if (usesInsufficient) {
                    Map<String, Object> itemDetail = new LinkedHashMap<>();
                    itemDetail.put("menuItemId", item.getId());
                    itemDetail.put("name", item.getName());
                    itemDetail.put("requestedQuantity", line.getQuantity());
                    affectedMenuItems.add(itemDetail);
                }
            }

            for (Long ingId : insufficientIngIds) {
                Ingredient ing = lockedIngredients.get(ingId);
                BigDecimal required = aggregatedRequirements.get(ingId);
                Map<String, Object> ingDetail = new LinkedHashMap<>();
                ingDetail.put("ingredientId", ing.getId());
                ingDetail.put("name", ing.getName());
                ingDetail.put("currentStock", ing.getCurrentStock());
                ingDetail.put("requiredStock", required);
                ingDetail.put("unit", ing.getUnit());
                insufficientList.add(ingDetail);
            }

            Map<String, Object> errorDetails = new LinkedHashMap<>();
            errorDetails.put("affectedMenuItems", affectedMenuItems);
            errorDetails.put("insufficientIngredients", insufficientList);

            throw new BusinessRuleException(
                    "INSUFFICIENT_STOCK",
                    "Insufficient stock for some items in your order. Please reduce quantity or remove affected items.",
                    errorDetails);
        }

        // 4. Persist Order
        User creator = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + currentUser.getId()));

        Order order = Order.builder()
                .serviceSession(session)
                .createdBy(creator)
                .status(OrderStatus.PENDING)
                .build();
        Order savedOrder = orderRepository.save(order);

        // 5. Persist OrderItems, deduct stock, and record negative ORDER_CONSUMPTION
        // movements
        boolean menuPriceIncludesVat = restaurantSettingService.isMenuPriceIncludesVat();
        KitchenStation defaultStation = (kitchenStationRepository != null)
                ? kitchenStationRepository.findByIsDefaultTrue()
                        .orElseThrow(() -> new BusinessRuleException(
                                "DEFAULT_STATION_NOT_FOUND",
                                "Default kitchen station is not configured"))
                : null;
        List<OrderItem> savedItems = new ArrayList<>();

        for (CreateOrderItemRequest line : request.getItems()) {
            MenuItem menuItem = menuItemMap.get(line.getMenuItemId());

            BigDecimal taxRate = (menuItem.getTaxCategory() != null && menuItem.getTaxCategory().getRate() != null)
                    ? menuItem.getTaxCategory().getRate()
                    : BigDecimal.valueOf(8.00);

            OrderItem item = OrderItem.builder()
                    .order(savedOrder)
                    .menuItem(menuItem)
                    .station(resolveStationForMenuItem(menuItem, defaultStation))
                    .quantity(line.getQuantity())
                    .unitPrice(menuItem.getPrice())
                    .taxRate(taxRate)
                    .isVatInclusive(menuPriceIncludesVat)
                    .note(line.getNote())
                    .status(OrderItemStatus.PENDING)
                    .build();
            OrderItem savedItem = orderItemRepository.save(item);
            savedItems.add(savedItem);

            List<RecipeItem> recipes = recipeMap.get(menuItem.getId());
            for (RecipeItem recipe : recipes) {
                Ingredient ing = lockedIngredients.get(recipe.getIngredient().getId());
                BigDecimal consumption = recipe.getQuantityRequired().multiply(BigDecimal.valueOf(line.getQuantity()));
                BigDecimal newBalance = ing.getCurrentStock().subtract(consumption);
                ing.setCurrentStock(newBalance);
                ingredientRepository.save(ing);

                String movementNote = com.roms.service.StockMovementService.buildNote(
                        "Đơn #" + savedOrder.getId() + " (" + menuItem.getName() + ")",
                        com.roms.service.StockMovementService.formatActor(
                                currentUser.getUsername(), currentUser.getFullName()));
                StockMovement movement = StockMovement.builder()
                        .ingredient(ing)
                        .movementType(StockMovementType.ORDER_CONSUMPTION)
                        .quantityChange(consumption.negate()) // Negative for consumption
                        .balanceAfter(newBalance)
                        .orderItem(savedItem)
                        .note(movementNote)
                        .build();
                stockMovementRepository.save(movement);
            }
        }

        // Auto-pause menu items that no longer have enough ingredient stock
        menuAvailabilityService.autoPauseMenuItemsWithInsufficientStock(lockedIngredients.keySet());

        // Broadcast STOMP events after commit
        orderEventPublisher.publishOrderCreated(savedOrder, savedItems.size());

        if (printerService != null && Boolean.TRUE.equals(restaurantSettingService.getSettings().getPrintKitchenOrderTicket())) {
            try {
                printerService.printKitchenOrderTicket(
                        savedOrder.getId(),
                        savedItems.stream().map(OrderItem::getId).toList());
            } catch (Exception e) {
                log.warn("Failed to trigger kitchen order ticket print for order {}: {}", savedOrder.getId(), e.getMessage());
            }
        }

        return mapToOrderResponse(savedOrder, savedItems);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));

        UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal().orElse(null);
        if (currentUser != null && currentUser.getRole() == UserRole.TABLE_ACCOUNT) {
            Long sessionTableId = order.getServiceSession().getTable() != null
                    ? order.getServiceSession().getTable().getId()
                    : null;
            if (!Objects.equals(currentUser.getTableId(), sessionTableId)) {
                throw new ForbiddenException("Cannot view order from other tables");
            }
        }

        List<OrderItem> items = orderItemRepository.findByOrderIdWithMenuItem(order.getId());
        return mapToOrderResponse(order, items);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getOrders(Long sessionId, OrderStatus status) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal().orElse(null);
        Long targetSessionId;

        if (currentUser != null && currentUser.getRole() == UserRole.TABLE_ACCOUNT) {
            if (sessionId != null) {
                final Long sid = sessionId;
                ServiceSession session = serviceSessionRepository.findById(sid)
                        .orElseThrow(
                                () -> new ResourceNotFoundException("Session not found with id: " + sid));
                if (!isTableAssignedToSession(currentUser.getTableId(), session)) {
                    throw new ForbiddenException("Cannot view orders from other tables");
                }
                targetSessionId = sessionId;
            } else {
                // If tablet does not supply sessionId, check current ACTIVE session (including merged)
                Long tableId = currentUser.getTableId();
                if (tableId == null) {
                    return Collections.emptyList();
                }
                Optional<ServiceSession> activeSession = serviceSessionRepository.findByTableIdAndStatus(
                        tableId, ServiceSessionStatus.ACTIVE);
                if (activeSession.isEmpty() && restaurantTableRepository != null) {
                    activeSession = restaurantTableRepository.findWithAreaById(tableId)
                            .map(RestaurantTable::getMergedIntoSession)
                            .filter(s -> s.getStatus() == ServiceSessionStatus.ACTIVE);
                }
                if (activeSession.isEmpty()) {
                    return Collections.emptyList();
                }
                targetSessionId = activeSession.get().getId();
            }
        } else {
            targetSessionId = sessionId;
        }

        List<Order> orders = orderRepository.findOrdersFiltered(targetSessionId, status);

        return orders.stream()
                .map(o -> {
                    List<OrderItem> items = orderItemRepository.findByOrderIdWithMenuItem(o.getId());
                    return mapToOrderResponse(o, items);
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public com.roms.common.PageResponse<OrderResponse> getOrdersPaged(
            OrderStatus status,
            String session,
            java.time.LocalDate fromDate,
            java.time.LocalDate toDate,
            org.springframework.data.domain.Pageable pageable) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new com.roms.exception.ValidationException(
                    "INVALID_DATE_RANGE",
                    "Ngày kết thúc không được trước ngày bắt đầu",
                    null
            );
        }

        java.util.Collection<OrderStatus> statuses = status != null
                ? java.util.List.of(status)
                : java.util.Arrays.asList(OrderStatus.values());
        Long orderIdFilter = null;
        if (session != null && !session.trim().isEmpty()) {
            String cleaned = session.trim();
            if (cleaned.startsWith("#")) {
                cleaned = cleaned.substring(1).trim();
            }
            if (cleaned.matches("\\d+")) {
                try {
                    long parsed = Long.parseLong(cleaned);
                    orderIdFilter = parsed > 0 ? parsed : -1L;
                } catch (NumberFormatException ex) {
                    orderIdFilter = -1L;
                }
            } else {
                orderIdFilter = -1L;
            }
        }
        java.time.LocalDateTime fromDateTime = fromDate != null
                ? fromDate.atStartOfDay()
                : java.time.LocalDateTime.of(1970, 1, 1, 0, 0);
        java.time.LocalDateTime toDateTime = toDate != null
                ? toDate.plusDays(1).atStartOfDay()
                : java.time.LocalDateTime.of(2999, 12, 31, 0, 0);

        org.springframework.data.domain.Page<Order> orderPage = orderRepository.findOrdersPaged(
                statuses,
                orderIdFilter,
                fromDateTime,
                toDateTime,
                pageable
        );

        return com.roms.common.PageResponse.from(orderPage, o -> {
            List<OrderItem> items = orderItemRepository.findByOrderIdWithMenuItem(o.getId());
            return mapToOrderResponse(o, items);
        });
    }

    @Override
    @Transactional
    public OrderResponse cancelOrder(Long id, CancelOrderRequest request) {
        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));
        refreshEntity(order);

        UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));

        UserRole role = currentUser.getRole();
        if (role != UserRole.TABLE_ACCOUNT && role != UserRole.SERVICE_STAFF
                && role != UserRole.CASHIER_STAFF && role != UserRole.OWNER) {
            throw new ForbiddenException("Role '" + role + "' is not permitted to cancel orders");
        }

        if (role == UserRole.TABLE_ACCOUNT) {
            Long sessionTableId = order.getServiceSession().getTable() != null
                    ? order.getServiceSession().getTable().getId()
                    : null;
            if (!Objects.equals(currentUser.getTableId(), sessionTableId)) {
                throw new ForbiddenException("Cannot cancel order from other tables");
            }
        }

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new BusinessRuleException("INVALID_ORDER_STATUS",
                    "Only PENDING orders can be cancelled. Current status: " + order.getStatus());
        }

        User canceller = userRepository.findById(currentUser.getId()).orElse(null);
        String reason = request != null ? request.getReason() : null;

        order.setStatus(OrderStatus.CANCELLED);
        order.setTerminationReason(reason);
        order.setTerminatedBy(canceller);
        order.setTerminatedAt(LocalDateTime.now());
        Order updatedOrder = orderRepository.save(order);

        List<OrderItem> items = orderItemRepository.findByOrderIdWithMenuItem(order.getId());
        for (OrderItem item : items) {
            if (item.getStatus() == OrderItemStatus.PENDING) {
                cancelAndRestoreItem(item, reason, canceller);
            }
        }

        // Broadcast STOMP event after commit
        orderEventPublisher.publishOrderStatusChanged(updatedOrder, OrderStatus.PENDING, OrderStatus.CANCELLED);

        return mapToOrderResponse(updatedOrder, items);
    }

    @Override
    @Transactional
    public OrderItemResponse cancelOrderItem(Long orderId, Long itemId, CancelOrderItemRequest request) {
        // Lock parent order first (Order -> OrderItem) to match KitchenServiceImpl and prevent lost updates
        Order parentOrder = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        refreshEntity(parentOrder);

        OrderItem item = orderItemRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Order item not found with id: " + itemId));
        refreshEntity(item);

        if (!item.getOrder().getId().equals(orderId)) {
            throw new ResourceNotFoundException("Order item #" + itemId + " does not belong to Order #" + orderId);
        }

        UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));

        UserRole role = currentUser.getRole();
        if (role != UserRole.TABLE_ACCOUNT && role != UserRole.SERVICE_STAFF
                && role != UserRole.CASHIER_STAFF && role != UserRole.OWNER) {
            throw new ForbiddenException("Role '" + role + "' is not permitted to cancel order items");
        }

        if (role == UserRole.TABLE_ACCOUNT) {
            Long sessionTableId = item.getOrder().getServiceSession().getTable() != null
                    ? item.getOrder().getServiceSession().getTable().getId()
                    : null;
            if (!Objects.equals(currentUser.getTableId(), sessionTableId)) {
                throw new ForbiddenException("Cannot cancel item from other tables");
            }
        }

        OrderItemStatus oldItemStatus = item.getStatus();
        if (oldItemStatus != OrderItemStatus.PENDING) {
            String msg = (oldItemStatus == OrderItemStatus.COOKING && role != UserRole.TABLE_ACCOUNT)
                    ? "Món đang chế biến, vui lòng gửi yêu cầu hủy xuống Bếp duyệt"
                    : "Only PENDING order items can be cancelled. Current status: " + oldItemStatus;
            throw new BusinessRuleException("INVALID_ORDER_ITEM_STATUS", msg);
        }

        int currentQty = (item.getQuantity() != null && item.getQuantity() > 0) ? item.getQuantity() : 1;
        int cancelQty = (request != null && request.getQuantity() != null)
                ? request.getQuantity()
                : currentQty;

        if (cancelQty < 1 || cancelQty > currentQty) {
            throw new BusinessRuleException("INVALID_CANCEL_QUANTITY",
                    "Cancel quantity must be between 1 and " + currentQty);
        }

        User canceller = userRepository.findById(currentUser.getId()).orElse(null);
        String reason = request != null ? request.getReason() : null;
        String cancellerInfo = (canceller != null)
                ? com.roms.service.StockMovementService.formatActor(canceller.getUsername(), canceller.getFullName())
                : com.roms.service.StockMovementService.formatActor(currentUser.getUsername(), currentUser.getFullName());

        return executeCancelAndRestore(parentOrder, item, cancelQty, reason, canceller, cancellerInfo, oldItemStatus);
    }

    @Override
    @Transactional
    public OrderItemResponse requestCancelCookingItem(Long orderId, Long itemId, CancelOrderItemRequest request) {
        Order parentOrder = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        refreshEntity(parentOrder);

        OrderItem item = orderItemRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Order item not found with id: " + itemId));
        refreshEntity(item);

        if (!item.getOrder().getId().equals(orderId)) {
            throw new ResourceNotFoundException("Order item #" + itemId + " does not belong to Order #" + orderId);
        }

        UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));

        UserRole role = currentUser.getRole();
        if (role != UserRole.SERVICE_STAFF && role != UserRole.CASHIER_STAFF && role != UserRole.OWNER) {
            throw new ForbiddenException("Role '" + role + "' is not permitted to request cooking item cancellation");
        }

        if (item.getStatus() != OrderItemStatus.COOKING) {
            throw new BusinessRuleException("INVALID_ORDER_ITEM_STATUS",
                    "Chỉ có thể gửi yêu cầu hủy khi món đang chế biến (COOKING). Trạng thái hiện tại: " + item.getStatus());
        }

        if ("PENDING".equals(item.getCancelRequestStatus())) {
            throw new BusinessRuleException("CANCEL_REQUEST_ALREADY_PENDING",
                    "Món này đang chờ Bếp duyệt yêu cầu hủy trước đó");
        }

        int currentQty = (item.getQuantity() != null && item.getQuantity() > 0) ? item.getQuantity() : 1;
        int cancelQty = (request != null && request.getQuantity() != null)
                ? request.getQuantity()
                : currentQty;
        if (cancelQty < 1 || cancelQty > currentQty) {
            throw new BusinessRuleException("INVALID_CANCEL_QUANTITY",
                    "Số lượng xin hủy phải từ 1 đến " + currentQty);
        }

        String rawReason = request != null ? request.getReason() : null;
        String reason = rawReason != null && !rawReason.trim().isEmpty() ? rawReason.trim() : null;
        if (reason == null) {
            throw new BusinessRuleException("CANCEL_REASON_REQUIRED",
                    "Vui lòng nhập lý do hủy món đang chế biến");
        }

        User requester = userRepository.findById(currentUser.getId()).orElse(null);
        item.setCancelRequestStatus("PENDING");
        item.setCancelRequestQuantity(cancelQty);
        item.setTerminationReason(reason);
        item.setTerminatedBy(requester);
        item.setTerminatedAt(LocalDateTime.now());
        OrderItem saved = orderItemRepository.save(item);

        orderEventPublisher.publishCancelRequestEvent("CANCEL_REQUEST_CREATED", saved, cancelQty, reason);
        return mapToOrderItemResponse(saved);
    }

    @Override
    @Transactional
    public OrderItemResponse approveCookingCancelItem(Long orderId, Long itemId, User approver) {
        Order parentOrder = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        refreshEntity(parentOrder);

        OrderItem item = orderItemRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Order item not found with id: " + itemId));
        refreshEntity(item);

        if (!"PENDING".equals(item.getCancelRequestStatus())) {
            throw new BusinessRuleException("CANCEL_REQUEST_NOT_PENDING",
                    "Yêu cầu hủy món này đã được xử lý trước đó");
        }
        if (item.getStatus() != OrderItemStatus.COOKING) {
            throw new BusinessRuleException("INVALID_ORDER_ITEM_STATUS",
                    "Món không còn ở trạng thái đang chế biến: " + item.getStatus());
        }

        int currentQty = (item.getQuantity() != null && item.getQuantity() > 0) ? item.getQuantity() : 1;
        int cancelQty = (item.getCancelRequestQuantity() != null && item.getCancelRequestQuantity() >= 1)
                ? Math.min(item.getCancelRequestQuantity(), currentQty)
                : currentQty;
        String reason = item.getTerminationReason();
        User canceller = item.getTerminatedBy() != null ? item.getTerminatedBy() : approver;
        String cancellerInfo = (canceller != null)
                ? com.roms.service.StockMovementService.formatActor(canceller.getUsername(), canceller.getFullName())
                : "Bếp duyệt hủy";

        item.setCancelRequestStatus(null);
        item.setCancelRequestQuantity(null);

        OrderItemResponse response = executeCancelAndRestore(
                parentOrder, item, cancelQty, reason, canceller, cancellerInfo, OrderItemStatus.COOKING);
        orderEventPublisher.publishCancelRequestEvent("CANCEL_REQUEST_APPROVED", item, cancelQty, reason);
        return response;
    }

    private OrderItemResponse executeCancelAndRestore(
            Order parentOrder,
            OrderItem item,
            int cancelQty,
            String reason,
            User canceller,
            String cancellerInfo,
            OrderItemStatus oldItemStatus) {
        int currentQty = (item.getQuantity() != null && item.getQuantity() > 0) ? item.getQuantity() : 1;

        if (cancelQty < currentQty) {
            String itemName = (item.getMenuItem() != null) ? item.getMenuItem().getName() : ("Item #" + item.getId());
            Long parentOrderId = (item.getOrder() != null) ? item.getOrder().getId() : null;
            String movementNote = com.roms.service.StockMovementService.buildNote(
                    "Hoàn kho - Hủy Đơn #" + parentOrderId + " (" + itemName + " x" + cancelQty + ")",
                    cancellerInfo);

            restoreStockForItem(item, cancelQty, currentQty, movementNote);

            item.setQuantity(currentQty - cancelQty);
            if (oldItemStatus == OrderItemStatus.COOKING) {
                item.setTerminationReason(null);
                item.setTerminatedBy(null);
                item.setTerminatedAt(null);
            }
            orderItemRepository.save(item);

            OrderItem cancelledSplitItem = OrderItem.builder()
                    .order(item.getOrder())
                    .menuItem(item.getMenuItem())
                    .station(item.getStation())
                    .quantity(cancelQty)
                    .unitPrice(item.getUnitPrice())
                    .taxRate(item.getTaxRate())
                    .isVatInclusive(item.getIsVatInclusive())
                    .note(item.getNote())
                    .status(OrderItemStatus.CANCELLED)
                    .terminationReason(reason)
                    .terminatedBy(canceller)
                    .terminatedAt(LocalDateTime.now())
                    .build();
            OrderItem savedCancelledItem = orderItemRepository.save(cancelledSplitItem);

            orderEventPublisher.publishOrderItemStatusChanged(
                    savedCancelledItem, oldItemStatus, OrderItemStatus.CANCELLED);

            return mapToOrderItemResponse(savedCancelledItem);
        }

        cancelAndRestoreItem(item, reason, canceller);

        // Check if all non-cancelled items in the parent order are resolved
        List<OrderItem> allItems = orderItemRepository.findByOrderId(parentOrder.getId());
        boolean allCancelled = allItems.stream().allMatch(i -> i.getStatus() == OrderItemStatus.CANCELLED);

        if (allCancelled && (parentOrder.getStatus() == OrderStatus.PENDING
                || parentOrder.getStatus() == OrderStatus.COOKING)) {
            OrderStatus oldOrderStatus = parentOrder.getStatus();
            parentOrder.setStatus(OrderStatus.CANCELLED);
            parentOrder.setTerminationReason("Tất cả món trong đơn đã bị hủy");
            parentOrder.setTerminatedBy(canceller);
            parentOrder.setTerminatedAt(LocalDateTime.now());
            orderRepository.save(parentOrder);
            orderEventPublisher.publishOrderStatusChanged(parentOrder, oldOrderStatus, OrderStatus.CANCELLED);
        } else if (!allCancelled) {
            boolean allRemainingCompleted = allItems.stream()
                    .filter(i -> i.getStatus() != OrderItemStatus.CANCELLED)
                    .allMatch(i -> i.getStatus() == OrderItemStatus.COMPLETED);
            if (allRemainingCompleted && parentOrder.getStatus() != OrderStatus.COMPLETED) {
                OrderStatus oldOrderStatus = parentOrder.getStatus();
                parentOrder.setStatus(OrderStatus.COMPLETED);
                orderRepository.save(parentOrder);
                orderEventPublisher.publishOrderStatusChanged(parentOrder, oldOrderStatus, OrderStatus.COMPLETED);
            }
        }

        // Broadcast STOMP item status change event
        orderEventPublisher.publishOrderItemStatusChanged(item, oldItemStatus, OrderItemStatus.CANCELLED);

        return mapToOrderItemResponse(item);
    }

    @Override
    @Transactional
    public OrderItemResponse completeOrderItem(Long orderId, Long itemId) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));

        UserRole role = currentUser.getRole();
        if (role != UserRole.SERVICE_STAFF && role != UserRole.CASHIER_STAFF && role != UserRole.OWNER) {
            throw new ForbiddenException("Role '" + role + "' cannot complete order items");
        }

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        refreshEntity(order);

        OrderItem item = orderItemRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Order item not found with id: " + itemId));
        refreshEntity(item);

        if (!item.getOrder().getId().equals(orderId)) {
            throw new ResourceNotFoundException("Order item #" + itemId + " does not belong to Order #" + orderId);
        }

        if (item.getStatus() != OrderItemStatus.READY) {
            throw new BusinessRuleException("INVALID_ITEM_STATUS",
                    "Only READY items can be marked as COMPLETED. Current status: " + item.getStatus());
        }

        item.setStatus(OrderItemStatus.COMPLETED);
        OrderItem savedItem = orderItemRepository.save(item);

        // Check if all non-cancelled items in parent order are COMPLETED
        List<OrderItem> allItems = orderItemRepository.findByOrderIdWithMenuItem(orderId);
        boolean allFinished = allItems.stream()
                .filter(i -> i.getStatus() != OrderItemStatus.CANCELLED)
                .allMatch(i -> i.getId().equals(itemId) || i.getStatus() == OrderItemStatus.COMPLETED);

        long activeCount = allItems.stream().filter(i -> i.getStatus() != OrderItemStatus.CANCELLED).count();
        if (allFinished && activeCount > 0 && order.getStatus() != OrderStatus.COMPLETED) {
            OrderStatus oldStatus = order.getStatus();
            order.setStatus(OrderStatus.COMPLETED);
            Order savedOrder = orderRepository.save(order);
            orderEventPublisher.publishOrderStatusChanged(savedOrder, oldStatus, OrderStatus.COMPLETED);
        }

        orderEventPublisher.publishOrderItemStatusChanged(savedItem, OrderItemStatus.READY, OrderItemStatus.COMPLETED);

        return mapToOrderItemResponse(savedItem);
    }

    /**
     * Restore stock and cancel item based on recorded ORDER_CONSUMPTION movements.
     */
    private void cancelAndRestoreItem(OrderItem item, String reason, User canceller) {
        int currentQty = (item.getQuantity() != null && item.getQuantity() > 0) ? item.getQuantity() : 1;
        String cancellerInfo = (canceller != null)
                ? com.roms.service.StockMovementService.formatActor(canceller.getUsername(), canceller.getFullName())
                : "Hệ thống";
        String itemName = (item.getMenuItem() != null) ? item.getMenuItem().getName() : ("Item #" + item.getId());
        Long parentOrderId = (item.getOrder() != null) ? item.getOrder().getId() : null;
        String movementNote = com.roms.service.StockMovementService.buildNote(
                "Hoàn kho - Hủy Đơn #" + parentOrderId + " (" + itemName + ")",
                cancellerInfo);

        restoreStockForItem(item, currentQty, currentQty, movementNote);

        item.setStatus(OrderItemStatus.CANCELLED);
        item.setTerminationReason(reason);
        item.setTerminatedBy(canceller);
        item.setTerminatedAt(LocalDateTime.now());
        orderItemRepository.save(item);
    }

    /**
     * Restore stock proportionally (or fully) based on remaining net
     * ORDER_CONSUMPTION movements.
     */
    private void restoreStockForItem(OrderItem item, int cancelQty, int currentQty, String movementNote) {
        List<StockMovement> originalMovements = stockMovementRepository.findByOrderItemId(item.getId());

        Map<Long, BigDecimal> netConsumedByIngId = new LinkedHashMap<>();
        for (StockMovement m : originalMovements) {
            if (m.getMovementType() == StockMovementType.ORDER_CONSUMPTION && m.getIngredient() != null) {
                Long ingId = m.getIngredient().getId();
                BigDecimal consumedDelta = m.getQuantityChange().negate();
                netConsumedByIngId.merge(ingId, consumedDelta, BigDecimal::add);
            }
        }

        List<Long> ingIdsToRestore = netConsumedByIngId.entrySet().stream()
                .filter(e -> e.getValue().compareTo(BigDecimal.ZERO) > 0)
                .map(Map.Entry::getKey)
                .sorted()
                .toList();

        if (ingIdsToRestore.isEmpty()) {
            return;
        }

        Map<Long, Ingredient> lockedIngredients = new LinkedHashMap<>();
        List<Ingredient> batchLocked = ingredientRepository.findAllByIdInForUpdate(ingIdsToRestore);
        if (batchLocked != null && batchLocked.size() == ingIdsToRestore.size()) {
            for (Ingredient ing : batchLocked) {
                refreshEntity(ing);
                lockedIngredients.put(ing.getId(), ing);
            }
        } else {
            for (Long ingId : ingIdsToRestore) {
                Ingredient ing = ingredientRepository.findByIdForUpdate(ingId)
                        .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found with id: " + ingId));
                refreshEntity(ing);
                lockedIngredients.put(ingId, ing);
            }
        }

        Long rootItemId = item.getSplitFromItem() != null ? item.getSplitFromItem().getId() : item.getId();
        int splitUncancelledQty = orderItemRepository.sumUncancelledSplitQuantity(rootItemId);
        int uncancelledPoolQty = currentQty + splitUncancelledQty;

        for (Long ingId : ingIdsToRestore) {
            BigDecimal netConsumed = netConsumedByIngId.get(ingId);
            BigDecimal toRestore = (cancelQty == uncancelledPoolQty)
                    ? netConsumed
                    : netConsumed.multiply(BigDecimal.valueOf(cancelQty))
                            .divide(BigDecimal.valueOf(uncancelledPoolQty), 3, java.math.RoundingMode.HALF_UP);

            if (toRestore.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            Ingredient ing = lockedIngredients.get(ingId);
            BigDecimal newBalance = ing.getCurrentStock().add(toRestore);
            ing.setCurrentStock(newBalance);
            ingredientRepository.save(ing);

            StockMovement compensating = StockMovement.builder()
                    .ingredient(ing)
                    .movementType(StockMovementType.ORDER_CONSUMPTION)
                    .quantityChange(toRestore) // Positive for restoration
                    .balanceAfter(newBalance)
                    .orderItem(item)
                    .note(movementNote)
                    .build();
            stockMovementRepository.save(compensating);
        }
    }

    private KitchenStation resolveStationForMenuItem(MenuItem menuItem, KitchenStation defaultStation) {
        if (menuItem.getStation() != null && Boolean.TRUE.equals(menuItem.getStation().getIsActive())) {
            return menuItem.getStation();
        }
        return defaultStation;
    }

    private OrderResponse mapToOrderResponse(Order order, List<OrderItem> items) {
        Long sessionId = order.getServiceSession() != null ? order.getServiceSession().getId() : null;
        Long tableId = (order.getServiceSession() != null && order.getServiceSession().getTable() != null)
                ? order.getServiceSession().getTable().getId()
                : null;
        String tableCode = (order.getServiceSession() != null && order.getServiceSession().getTable() != null)
                ? order.getServiceSession().getTable().getTableCode()
                : null;

        List<OrderItemResponse> itemResponses = (items != null)
                ? items.stream().map(this::mapToOrderItemResponse).toList()
                : Collections.emptyList();

        BigDecimal totalAmount = itemResponses.stream()
                .filter(i -> i.getStatus() != OrderItemStatus.CANCELLED)
                .map(OrderItemResponse::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String sessionCode = order.getServiceSession() != null ? order.getServiceSession().getSessionCode() : null;
        return OrderResponse.builder()
                .id(order.getId())
                .sessionId(sessionId)
                .sessionCode(sessionCode)
                .tableId(tableId)
                .tableCode(tableCode)
                .status(order.getStatus())
                .totalAmount(totalAmount)
                .createdById(order.getCreatedBy() != null ? order.getCreatedBy().getId() : null)
                .createdByName(order.getCreatedBy() != null ? order.getCreatedBy().getFullName() : null)
                .terminationReason("All items cancelled".equals(order.getTerminationReason())
                        ? "Tất cả món trong đơn đã bị hủy"
                        : order.getTerminationReason())
                .terminatedById(order.getTerminatedBy() != null ? order.getTerminatedBy().getId() : null)
                .terminatedAt(order.getTerminatedAt())
                .items(itemResponses)
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }

    private OrderItemResponse mapToOrderItemResponse(OrderItem item) {
        int returned = item.getReturnedQuantity() != null ? item.getReturnedQuantity() : 0;
        BigDecimal subtotal = (item.getUnitPrice() != null && item.getQuantity() != null)
                ? item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()))
                : BigDecimal.ZERO;

        return OrderItemResponse.builder()
                .id(item.getId())
                .menuItemId(item.getMenuItem() != null ? item.getMenuItem().getId() : null)
                .menuItemName(item.getMenuItem() != null ? item.getMenuItem().getName() : null)
                .quantity(item.getQuantity())
                .returnedQuantity(returned)
                .isDirectSale(item.getMenuItem() != null ? item.getMenuItem().getIsDirectSale() : false)
                .unitPrice(item.getUnitPrice())
                .subtotal(subtotal)
                .taxRate(item.getTaxRate())
                .isVatInclusive(item.getIsVatInclusive())
                .status(item.getStatus())
                .note(item.getNote())
                .terminationReason(item.getTerminationReason())
                .terminatedById(item.getTerminatedBy() != null ? item.getTerminatedBy().getId() : null)
                .terminatedAt(item.getTerminatedAt())
                .returnedById(item.getReturnedBy() != null ? item.getReturnedBy().getId() : null)
                .returnedByName(item.getReturnedBy() != null ? item.getReturnedBy().getFullName() : null)
                .returnReason(item.getReturnReason())
                .cancelRequestStatus(item.getCancelRequestStatus())
                .cancelRequestQuantity(item.getCancelRequestQuantity())
                .createdAt(item.getCreatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DirectSaleItemDto> getSessionDirectSaleItems(Long sessionId) {
        if (!serviceSessionRepository.existsById(sessionId)) {
            throw new ResourceNotFoundException("Service session not found with id: " + sessionId);
        }
        Map<Long, Integer> billedQtyMap = new HashMap<>();
        if (billItemRepository != null) {
            for (Object[] row : billItemRepository.sumBilledQuantitiesBySessionId(sessionId)) {
                billedQtyMap.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
            }
        }
        List<OrderItem> items = orderItemRepository.findReturnableCompletedItemsBySessionId(sessionId);
        return items.stream()
                .map(i -> mapToDirectSaleItemDto(i, billedQtyMap.getOrDefault(i.getId(), 0)))
                .toList();
    }

    @Override
    @Transactional
    public List<DirectSaleItemDto> returnSessionDirectSaleItems(Long sessionId, ReturnOrderItemsRequest request) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));

        UserRole role = currentUser.getRole();
        if (role != UserRole.SERVICE_STAFF && role != UserRole.CASHIER_STAFF && role != UserRole.OWNER) {
            throw new ForbiddenException("Only service staff or owner can process item returns");
        }

        ServiceSession session = serviceSessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Service session not found with id: " + sessionId));
        refreshEntity(session);

        if (session.getStatus() != ServiceSessionStatus.ACTIVE) {
            throw new BusinessRuleException("SESSION_NOT_ACTIVE", "Cannot return items for a closed service session");
        }

        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new BusinessRuleException("EMPTY_ITEMS", "No items provided for return");
        }

        Map<Long, Integer> billedQtyMap = new HashMap<>();
        if (billItemRepository != null) {
            for (Object[] row : billItemRepository.sumBilledQuantitiesBySessionId(sessionId)) {
                billedQtyMap.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
            }
        }

        // 1. Lock all target order items in ascending ID order
        List<Long> itemIds = request.getItems().stream()
                .map(ReturnOrderItemsRequest.ItemReturnDto::getOrderItemId)
                .distinct()
                .sorted()
                .toList();

        List<OrderItem> lockedItems = orderItemRepository.findAllByIdInForUpdate(itemIds);
        Map<Long, OrderItem> itemMap = lockedItems.stream()
                .collect(Collectors.toMap(OrderItem::getId, item -> item));

        if (itemMap.size() != itemIds.size()) {
            throw new ResourceNotFoundException("One or more order items not found");
        }

        // Map request target returned qty & reason by orderItemId
        Map<Long, Integer> targetReturnQtyByItemId = request.getItems().stream()
                .collect(Collectors.toMap(
                        ReturnOrderItemsRequest.ItemReturnDto::getOrderItemId,
                        ReturnOrderItemsRequest.ItemReturnDto::getReturnQuantity,
                        (existing, replacement) -> replacement));
        Map<Long, String> reasonByItemId = new HashMap<>();
        for (ReturnOrderItemsRequest.ItemReturnDto dto : request.getItems()) {
            String trimmed = dto.getReason() != null ? dto.getReason().trim() : "";
            reasonByItemId.put(dto.getOrderItemId(), trimmed);
        }

        // 2. Validate items & collect items whose returnedQuantity or reason actually changes
        Set<Long> directSaleMenuItemIds = new HashSet<>();
        List<Long> changedItemIds = new ArrayList<>();
        Map<Long, Integer> deltaByItemId = new LinkedHashMap<>();

        for (Long itemId : itemIds) {
            OrderItem item = itemMap.get(itemId);
            refreshEntity(item);

            if (item.getOrder() == null || item.getOrder().getServiceSession() == null
                    || !item.getOrder().getServiceSession().getId().equals(sessionId)) {
                throw new BusinessRuleException("INVALID_ORDER_ITEM",
                        "Order item #" + itemId + " does not belong to session #" + sessionId);
            }

            if (item.getStatus() != OrderItemStatus.COMPLETED) {
                throw new BusinessRuleException("ITEM_NOT_COMPLETED",
                        "Order item #" + itemId + " must be COMPLETED before returning (current: " + item.getStatus() + ")");
            }

            int currentReturned = item.getReturnedQuantity() != null ? item.getReturnedQuantity() : 0;
            int alreadyBilled = billedQtyMap.getOrDefault(itemId, 0);
            int maxReturnable = item.getQuantity() - alreadyBilled;
            int targetReturn = targetReturnQtyByItemId.get(itemId);
            if (targetReturn < 0 || targetReturn > maxReturnable) {
                throw new BusinessRuleException("INVALID_RETURN_QUANTITY",
                        "Target return quantity (" + targetReturn
                                + ") must be between 0 and unbilled quantity (" + maxReturnable + ") for item #" + itemId);
            }

            String reqReason = reasonByItemId.getOrDefault(itemId, "");
            String effectiveReason = !reqReason.isEmpty()
                    ? reqReason
                    : (item.getReturnReason() != null ? item.getReturnReason().trim() : "");

            int delta = targetReturn - currentReturned;
            if (delta != 0) {
                if (targetReturn > 0 && effectiveReason.isEmpty()) {
                    String itemName = item.getMenuItem() != null ? item.getMenuItem().getName() : ("#" + itemId);
                    throw new BusinessRuleException("RETURN_REASON_REQUIRED",
                            "Vui lòng nhập lý do trả lại cho món \"" + itemName + "\"");
                }
                reasonByItemId.put(itemId, targetReturn > 0 ? effectiveReason : "");
                changedItemIds.add(itemId);
                deltaByItemId.put(itemId, delta);
                if (item.getMenuItem() != null && Boolean.TRUE.equals(item.getMenuItem().getIsDirectSale())) {
                    directSaleMenuItemIds.add(item.getMenuItem().getId());
                }
            }
        }

        if (changedItemIds.isEmpty()) {
            return getSessionDirectSaleItems(sessionId);
        }

        // 3. Batch load recipes ONLY for direct-sale items (cooked items do NOT restore stock)
        Map<Long, List<RecipeItem>> recipesByMenuItem = Collections.emptyMap();
        if (!directSaleMenuItemIds.isEmpty()) {
            List<RecipeItem> allRecipes = recipeItemRepository.findByMenuItemIdInWithIngredient(directSaleMenuItemIds);
            recipesByMenuItem = allRecipes.stream()
                    .collect(Collectors.groupingBy(r -> r.getMenuItem().getId()));
        }

        // 4. Collect unique ingredient IDs in ascending order for batch pessimistic lock
        Map<Long, List<RecipeItem>> finalRecipesMap = recipesByMenuItem;
        List<Long> sortedIngIds = changedItemIds.stream()
                .filter(id -> itemMap.get(id).getMenuItem() != null
                        && Boolean.TRUE.equals(itemMap.get(id).getMenuItem().getIsDirectSale()))
                .flatMap(id -> finalRecipesMap.getOrDefault(itemMap.get(id).getMenuItem().getId(), Collections.emptyList()).stream())
                .map(RecipeItem::getIngredient)
                .filter(Objects::nonNull)
                .map(Ingredient::getId)
                .distinct()
                .sorted()
                .toList();

        // 5. DEADLOCK & N+1 PREVENTION: Batch lock all ingredients in ascending ID order in 1 query
        Map<Long, Ingredient> lockedIngredients = new LinkedHashMap<>();
        if (!sortedIngIds.isEmpty()) {
            List<Ingredient> ingList = ingredientRepository.findAllByIdInForUpdate(sortedIngIds);
            if (ingList.size() != sortedIngIds.size()) {
                throw new ResourceNotFoundException("One or more ingredients not found");
            }
            for (Ingredient ing : ingList) {
                refreshEntity(ing);
                lockedIngredients.put(ing.getId(), ing);
            }
        }

        // 6. Adjust ingredient stock and record StockMovement (ORDER_RETURN)
        User currentUserEntity = userRepository.findById(currentUser.getId()).orElse(null);
        String userSnapshot = com.roms.service.StockMovementService.formatActor(
                currentUser.getUsername(), currentUser.getFullName());

        List<OrderItem> itemsToSave = new ArrayList<>();
        List<StockMovement> movementsToSave = new ArrayList<>();

        for (Long itemId : changedItemIds) {
            OrderItem item = itemMap.get(itemId);
            int delta = deltaByItemId.get(itemId);
            int targetReturn = targetReturnQtyByItemId.get(itemId);
            String finalReason = reasonByItemId.getOrDefault(itemId, "");

            item.setReturnedQuantity(targetReturn);
            item.setReturnedBy(targetReturn > 0 ? currentUserEntity : null);
            item.setReturnReason(targetReturn > 0 && !finalReason.isEmpty() ? finalReason : null);
            itemsToSave.add(item);

            boolean isDirectSale = item.getMenuItem() != null && Boolean.TRUE.equals(item.getMenuItem().getIsDirectSale());
            if (!isDirectSale) {
                continue;
            }

            List<RecipeItem> recipes = recipesByMenuItem.getOrDefault(item.getMenuItem().getId(),
                    Collections.emptyList());
            for (RecipeItem recipe : recipes) {
                if (recipe.getIngredient() == null)
                    continue;
                Long ingId = recipe.getIngredient().getId();
                Ingredient ing = lockedIngredients.get(ingId);

                BigDecimal stockDelta = recipe.getQuantityRequired().multiply(BigDecimal.valueOf(delta));
                BigDecimal newBalance = ing.getCurrentStock().add(stockDelta);
                ing.setCurrentStock(newBalance);

                String note = delta > 0
                        ? com.roms.service.StockMovementService.buildNote(
                                "Trả đồ Đơn #" + item.getOrder().getId() + " (" + item.getMenuItem().getName() + " x" + delta + ")",
                                userSnapshot)
                        : com.roms.service.StockMovementService.buildNote(
                                "Điều chỉnh giảm trả đồ Đơn #" + item.getOrder().getId() + " (" + item.getMenuItem().getName() + " -" + Math.abs(delta) + ")",
                                userSnapshot);

                movementsToSave.add(StockMovement.builder()
                        .ingredient(ing)
                        .movementType(StockMovementType.ORDER_RETURN)
                        .quantityChange(stockDelta)
                        .balanceAfter(newBalance)
                        .orderItem(item)
                        .note(note)
                        .build());
            }
        }

        orderItemRepository.saveAll(itemsToSave);
        if (!lockedIngredients.isEmpty()) {
            ingredientRepository.saveAll(lockedIngredients.values());
        }
        if (!movementsToSave.isEmpty()) {
            stockMovementRepository.saveAll(movementsToSave);
        }

        for (OrderItem savedItem : itemsToSave) {
            // Publish item change event to session and kitchen topics
            orderEventPublisher.publishOrderItemStatusChanged(savedItem, savedItem.getStatus(), savedItem.getStatus());
        }

        log.info("Returned direct sale items for session id={} by user={}", sessionId, userSnapshot);

        return getSessionDirectSaleItems(sessionId);
    }

    private DirectSaleItemDto mapToDirectSaleItemDto(OrderItem item, int alreadyBilledQuantity) {
        int ordered = item.getQuantity() != null ? item.getQuantity() : 0;
        int returned = item.getReturnedQuantity() != null ? item.getReturnedQuantity() : 0;
        int used = Math.max(0, ordered - returned);
        BigDecimal subtotal = (item.getUnitPrice() != null)
                ? item.getUnitPrice().multiply(BigDecimal.valueOf(used))
                : BigDecimal.ZERO;

        return DirectSaleItemDto.builder()
                .orderItemId(item.getId())
                .orderId(item.getOrder() != null ? item.getOrder().getId() : null)
                .menuItemId(item.getMenuItem() != null ? item.getMenuItem().getId() : null)
                .menuItemName(item.getMenuItem() != null ? item.getMenuItem().getName() : null)
                .orderedQuantity(ordered)
                .returnedQuantity(returned)
                .usedQuantity(used)
                .alreadyBilledQuantity(alreadyBilledQuantity)
                .isDirectSale(item.getMenuItem() != null && Boolean.TRUE.equals(item.getMenuItem().getIsDirectSale()))
                .returnReason(item.getReturnReason())
                .returnedByName(item.getReturnedBy() != null ? item.getReturnedBy().getFullName() : null)
                .unitPrice(item.getUnitPrice())
                .subtotal(subtotal)
                .status(item.getStatus())
                .orderCreatedAt(item.getOrder() != null ? item.getOrder().getCreatedAt() : null)
                .build();
    }
}
