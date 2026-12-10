package com.roms.service.impl;

import com.roms.dto.event.OrderItemStatusChangedEvent;
import com.roms.dto.event.OrderStatusChangedEvent;
import com.roms.dto.request.UpdateOrderItemStatusRequest;
import com.roms.dto.response.KitchenOrderResponse;
import com.roms.dto.response.OrderItemResponse;
import com.roms.entity.Order;
import com.roms.entity.OrderItem;
import com.roms.enums.OrderItemStatus;
import com.roms.enums.OrderStatus;
import com.roms.enums.UserRole;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ForbiddenException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.repository.OrderItemRepository;
import com.roms.repository.OrderRepository;
import com.roms.security.SecurityUtils;
import com.roms.security.UserPrincipal;
import com.roms.service.KitchenService;
import com.roms.websocket.OrderEventPublisher;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class KitchenServiceImpl implements KitchenService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderEventPublisher orderEventPublisher;
    private final com.roms.service.PrinterService printerService;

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
    @Transactional(readOnly = true)
    public List<KitchenOrderResponse> getKitchenOrders(OrderStatus status) {
        return getKitchenOrders(status, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<KitchenOrderResponse> getKitchenOrders(OrderStatus status, List<Long> stationIds) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));

        UserRole role = currentUser.getRole();
        if (role != UserRole.KITCHEN_STAFF && role != UserRole.OWNER
                && role != UserRole.SERVICE_STAFF && role != UserRole.CASHIER_STAFF) {
            throw new ForbiddenException("Role '" + role + "' cannot view kitchen orders");
        }

        List<Long> normalizedStationIds = normalizeStationIds(stationIds);
        List<Order> orders = normalizedStationIds == null
                ? orderRepository.findKitchenOrdersFifo(status)
                : orderRepository.findKitchenOrdersFifoByStationIds(status, normalizedStationIds);

        if (orders.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> orderIds = orders.stream().map(Order::getId).toList();
        List<OrderItem> batchItems = normalizedStationIds == null
                ? orderItemRepository.findActiveByOrderIdInWithMenuItemAndStation(orderIds)
                : orderItemRepository.findActiveByOrderIdInAndStationIdInWithMenuItemAndStation(orderIds, normalizedStationIds);

        if (batchItems.isEmpty() && normalizedStationIds == null) {
            return orders.stream()
                    .map(this::mapToKitchenOrderResponse)
                    .collect(Collectors.toList());
        }

        Map<Long, List<OrderItem>> itemsByOrderId = batchItems.stream()
                .collect(Collectors.groupingBy(oi -> oi.getOrder().getId()));

        return orders.stream()
                .map(order -> mapToKitchenOrderResponse(order, itemsByOrderId.getOrDefault(order.getId(), Collections.emptyList())))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public KitchenOrderResponse getKitchenOrderById(Long id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found with id: " + id));

        return mapToKitchenOrderResponse(order);
    }

    @Override
    @Transactional
    public KitchenOrderResponse acceptOrder(Long id) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));

        UserRole role = currentUser.getRole();
        if (role != UserRole.KITCHEN_STAFF && role != UserRole.OWNER) {
            throw new ForbiddenException("Only KITCHEN_STAFF or OWNER can accept orders");
        }

        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found with id: " + id));
        refreshEntity(order);

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new BusinessRuleException("INVALID_ORDER_STATUS",
                    "Only PENDING orders can be accepted into COOKING state. Current status: " + order.getStatus());
        }

        order.setStatus(OrderStatus.COOKING);
        Order updatedOrder = orderRepository.save(order);

        orderEventPublisher.publishOrderStatusChanged(updatedOrder, OrderStatus.PENDING, OrderStatus.COOKING);

        return mapToKitchenOrderResponse(updatedOrder);
    }

    @Override
    @Transactional
    public KitchenOrderResponse cookAll(Long id) {
        return cookAll(id, null);
    }

    @Override
    @Transactional
    public KitchenOrderResponse cookAll(Long id, List<Long> stationIds) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));

        UserRole role = currentUser.getRole();
        if (role != UserRole.KITCHEN_STAFF && role != UserRole.OWNER) {
            throw new ForbiddenException("Only KITCHEN_STAFF or OWNER can start cooking order");
        }

        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found with id: " + id));
        refreshEntity(order);

        boolean orderStatusChanged = false;
        OrderStatus oldOrderStatus = order.getStatus();
        if (order.getStatus() == OrderStatus.PENDING) {
            order.setStatus(OrderStatus.COOKING);
            order = orderRepository.save(order);
            orderStatusChanged = true;
        }

        List<Long> normalizedStationIds = normalizeStationIds(stationIds);
        List<OrderItem> items = loadOrderItemsForUpdate(id, normalizedStationIds);
        for (OrderItem item : items) {
            if (item.getStatus() == OrderItemStatus.PENDING) {
                item.setStatus(OrderItemStatus.COOKING);
                OrderItem savedItem = orderItemRepository.save(item);
                orderEventPublisher.publishOrderItemStatusChanged(savedItem, OrderItemStatus.PENDING, OrderItemStatus.COOKING);
            }
        }

        if (orderStatusChanged) {
            orderEventPublisher.publishOrderStatusChanged(order, oldOrderStatus, OrderStatus.COOKING);
        }

        return mapToKitchenOrderResponse(order, items);
    }

    @Override
    @Transactional
    public KitchenOrderResponse readyAll(Long id) {
        return readyAll(id, null);
    }

    @Override
    @Transactional
    public KitchenOrderResponse readyAll(Long id, List<Long> stationIds) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));

        UserRole role = currentUser.getRole();
        if (role != UserRole.KITCHEN_STAFF && role != UserRole.OWNER) {
            throw new ForbiddenException("Only KITCHEN_STAFF or OWNER can mark all items ready");
        }

        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found with id: " + id));
        refreshEntity(order);

        List<Long> normalizedStationIds = normalizeStationIds(stationIds);
        List<OrderItem> items = loadOrderItemsForUpdate(id, normalizedStationIds);
        List<Long> readiedItemIds = new java.util.ArrayList<>();
        for (OrderItem item : items) {
            if (item.getStatus() == OrderItemStatus.COOKING) {
                item.setStatus(OrderItemStatus.READY);
                OrderItem savedItem = orderItemRepository.save(item);
                orderEventPublisher.publishOrderItemStatusChanged(savedItem, OrderItemStatus.COOKING, OrderItemStatus.READY);
                orderEventPublisher.publishDishReady(savedItem);
                readiedItemIds.add(savedItem.getId());
            }
        }
        if (!readiedItemIds.isEmpty()) {
            try {
                printerService.printKitchenReadyTicket(order.getId(), readiedItemIds);
            } catch (Exception e) {
                log.warn("Failed to trigger kitchen ready ticket print for order {}: {}", order.getId(), e.getMessage());
            }
        }

        return mapToKitchenOrderResponse(order, items);
    }

    @Override
    @Transactional
    public OrderItemResponse updateOrderItemStatus(Long orderId, Long itemId, UpdateOrderItemStatusRequest request) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));

        UserRole role = currentUser.getRole();
        if (role != UserRole.KITCHEN_STAFF && role != UserRole.OWNER
                && role != UserRole.SERVICE_STAFF && role != UserRole.CASHIER_STAFF) {
            throw new ForbiddenException("Role '" + role + "' cannot update order item status");
        }

        // Lock parent order first to prevent deadlock
        orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found with id: " + orderId));

        OrderItem item = orderItemRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_ITEM_NOT_FOUND", "Order item not found with id: " + itemId));
        refreshEntity(item);

        if (!item.getOrder().getId().equals(orderId)) {
            throw new ResourceNotFoundException("ORDER_ITEM_NOT_FOUND", "Order item #" + itemId + " does not belong to Order #" + orderId);
        }

        OrderItemStatus currentStatus = item.getStatus();
        OrderItemStatus targetStatus = request.getStatus();

        // Validate state transitions & role permissions
        validateItemTransition(role, currentStatus, targetStatus);

        item.setStatus(targetStatus);
        OrderItem savedItem = orderItemRepository.save(item);

        Order parentOrder = item.getOrder();

        // Publish STOMP event for item status transition
        orderEventPublisher.publishOrderItemStatusChanged(savedItem, currentStatus, targetStatus);

        // If dish reached READY, emit alert to waitstaff topic and trigger ticket print
        if (targetStatus == OrderItemStatus.READY) {
            orderEventPublisher.publishDishReady(savedItem);
            try {
                printerService.printKitchenReadyTicket(parentOrder.getId(), List.of(savedItem.getId()));
            } catch (Exception e) {
                log.warn("Failed to trigger kitchen ready ticket print for item {}: {}", savedItem.getId(), e.getMessage());
            }
        }

        // If item transitioned to COOKING while parent order is PENDING, advance parent to COOKING
        if (targetStatus == OrderItemStatus.COOKING && parentOrder.getStatus() == OrderStatus.PENDING) {
            parentOrder.setStatus(OrderStatus.COOKING);
            orderRepository.save(parentOrder);
            orderEventPublisher.publishOrderStatusChanged(parentOrder, OrderStatus.PENDING, OrderStatus.COOKING);
        }

        // Evaluate parent order completion: all non-cancelled items must be COMPLETED and count > 0
        List<OrderItem> allItems = orderItemRepository.findByOrderId(parentOrder.getId());
        List<OrderItem> nonCancelledItems = allItems.stream()
                .filter(i -> i.getStatus() != OrderItemStatus.CANCELLED)
                .toList();

        if (!nonCancelledItems.isEmpty() && nonCancelledItems.stream().allMatch(i -> i.getStatus() == OrderItemStatus.COMPLETED)) {
            if (parentOrder.getStatus() != OrderStatus.COMPLETED) {
                OrderStatus oldOrderStatus = parentOrder.getStatus();
                parentOrder.setStatus(OrderStatus.COMPLETED);
                orderRepository.save(parentOrder);
                orderEventPublisher.publishOrderStatusChanged(parentOrder, oldOrderStatus, OrderStatus.COMPLETED);
            }
        }

        return mapToOrderItemResponse(savedItem);
    }

    @Override
    @Transactional(readOnly = true)
    public void printReadyTicket(Long orderId) {
        printReadyTicket(orderId, null);
    }

    @Override
    @Transactional(readOnly = true)
    public void printReadyTicket(Long orderId, List<Long> stationIds) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));
        UserRole role = currentUser.getRole();
        if (role != UserRole.KITCHEN_STAFF && role != UserRole.SERVICE_STAFF
                && role != UserRole.CASHIER_STAFF && role != UserRole.OWNER) {
            throw new ForbiddenException("Role '" + role + "' cannot print ready ticket");
        }
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found with id: " + orderId));
        Set<Long> stationFilter = toStationSet(stationIds);
        List<Long> readyIds = orderItemRepository.findByOrderIdWithMenuItem(order.getId()).stream()
                .filter(i -> i.getStatus() == OrderItemStatus.READY)
                .filter(i -> stationFilter == null || (i.getStation() != null && stationFilter.contains(i.getStation().getId())))
                .map(OrderItem::getId)
                .toList();
        if (!readyIds.isEmpty()) {
            printerService.printKitchenReadyTicket(order.getId(), readyIds);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void printOrderTicket(Long orderId) {
        printOrderTicket(orderId, null);
    }

    @Override
    @Transactional(readOnly = true)
    public void printOrderTicket(Long orderId, List<Long> stationIds) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));
        UserRole role = currentUser.getRole();
        if (role != UserRole.KITCHEN_STAFF && role != UserRole.SERVICE_STAFF
                && role != UserRole.CASHIER_STAFF && role != UserRole.OWNER) {
            throw new ForbiddenException("Role '" + role + "' cannot print order ticket");
        }
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found with id: " + orderId));
        Set<Long> stationFilter = toStationSet(stationIds);
        List<Long> itemIds = orderItemRepository.findByOrderIdWithMenuItem(order.getId()).stream()
                .filter(i -> i.getStatus() == OrderItemStatus.PENDING || i.getStatus() == OrderItemStatus.COOKING)
                .filter(i -> stationFilter == null || (i.getStation() != null && stationFilter.contains(i.getStation().getId())))
                .map(OrderItem::getId)
                .toList();
        if (!itemIds.isEmpty()) {
            printerService.printKitchenOrderTicket(order.getId(), itemIds);
        }
    }

    private void validateItemTransition(UserRole role, OrderItemStatus current, OrderItemStatus target) {
        if (current == OrderItemStatus.PENDING && target == OrderItemStatus.COOKING) {
            if (role != UserRole.KITCHEN_STAFF && role != UserRole.OWNER) {
                throw new ForbiddenException("Only KITCHEN_STAFF or OWNER can start cooking an item");
            }
            return;
        }

        if (current == OrderItemStatus.COOKING && target == OrderItemStatus.READY) {
            if (role != UserRole.KITCHEN_STAFF && role != UserRole.OWNER) {
                throw new ForbiddenException("Only KITCHEN_STAFF or OWNER can mark an item READY");
            }
            return;
        }

        if (current == OrderItemStatus.READY && target == OrderItemStatus.COMPLETED) {
            if (role != UserRole.SERVICE_STAFF && role != UserRole.CASHIER_STAFF && role != UserRole.OWNER) {
                throw new ForbiddenException("Only SERVICE_STAFF, CASHIER_STAFF, or OWNER can mark an item COMPLETED");
            }
            return;
        }

        throw new BusinessRuleException("INVALID_ORDER_ITEM_TRANSITION",
                "Invalid status transition from " + current + " to " + target);
    }

    private List<Long> normalizeStationIds(List<Long> stationIds) {
        if (stationIds == null || stationIds.isEmpty()) {
            return null;
        }
        List<Long> distinct = stationIds.stream().filter(id -> id != null && id > 0).distinct().toList();
        return distinct.isEmpty() ? null : distinct;
    }

    private Set<Long> toStationSet(List<Long> stationIds) {
        List<Long> normalized = normalizeStationIds(stationIds);
        return normalized == null ? null : Set.copyOf(normalized);
    }

    private List<OrderItem> loadOrderItemsForUpdate(Long orderId, List<Long> normalizedStationIds) {
        if (normalizedStationIds != null) {
            return orderItemRepository.findByOrderIdAndStationIdInForUpdateWithMenuItemAndStation(orderId, normalizedStationIds);
        }
        List<OrderItem> locked = orderItemRepository.findByOrderIdForUpdateWithMenuItemAndStation(orderId);
        if (locked.isEmpty()) {
            return orderItemRepository.findByOrderIdWithMenuItem(orderId);
        }
        return locked;
    }

    private KitchenOrderResponse mapToKitchenOrderResponse(Order order) {
        List<OrderItem> items = orderItemRepository.findByOrderIdWithMenuItem(order.getId());
        return mapToKitchenOrderResponse(order, items);
    }

    private KitchenOrderResponse mapToKitchenOrderResponse(Order order, List<OrderItem> items) {
        List<OrderItemResponse> itemResponses = items.stream()
                .filter(i -> i.getStatus() != OrderItemStatus.CANCELLED)
                .map(this::mapToOrderItemResponse)
                .toList();

        Long sessionId = order.getServiceSession() != null ? order.getServiceSession().getId() : null;
        Long tableId = (order.getServiceSession() != null && order.getServiceSession().getTable() != null)
                ? order.getServiceSession().getTable().getId() : null;
        String tableCode = (order.getServiceSession() != null && order.getServiceSession().getTable() != null)
                ? order.getServiceSession().getTable().getTableCode() : null;

        return KitchenOrderResponse.builder()
                .id(order.getId())
                .sessionId(sessionId)
                .tableId(tableId)
                .tableCode(tableCode)
                .status(order.getStatus())
                .items(itemResponses)
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }

    private OrderItemResponse mapToOrderItemResponse(OrderItem item) {
        BigDecimal subtotal = (item.getUnitPrice() != null && item.getQuantity() != null)
                ? item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()))
                : BigDecimal.ZERO;

        return OrderItemResponse.builder()
                .id(item.getId())
                .menuItemId(item.getMenuItem() != null ? item.getMenuItem().getId() : null)
                .menuItemName(item.getMenuItem() != null ? item.getMenuItem().getName() : null)
                .stationId(item.getStation() != null ? item.getStation().getId() : null)
                .stationName(item.getStation() != null ? item.getStation().getName() : null)
                .quantity(item.getQuantity())
                .unitPrice(item.getUnitPrice())
                .subtotal(subtotal)
                .taxRate(item.getTaxRate())
                .isVatInclusive(item.getIsVatInclusive())
                .status(item.getStatus())
                .note(item.getNote())
                .terminationReason(item.getTerminationReason())
                .terminatedById(item.getTerminatedBy() != null ? item.getTerminatedBy().getId() : null)
                .terminatedAt(item.getTerminatedAt())
                .createdAt(item.getCreatedAt())
                .build();
    }
}
