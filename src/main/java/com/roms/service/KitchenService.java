package com.roms.service;

import com.roms.dto.request.UpdateOrderItemStatusRequest;
import com.roms.dto.response.KitchenOrderResponse;
import com.roms.dto.response.OrderItemResponse;
import com.roms.enums.OrderStatus;

import java.util.List;

public interface KitchenService {

    /**
     * Retrieve orders for kitchen workflow in FIFO order, optionally filtered by status (e.g. PENDING, COOKING).
     *
     * @param status optional order status filter
     * @return list of kitchen orders in FIFO order
     */
    List<KitchenOrderResponse> getKitchenOrders(OrderStatus status);

    default List<KitchenOrderResponse> getKitchenOrders(OrderStatus status, List<Long> stationIds) {
        return getKitchenOrders(status);
    }

    /**
     * Retrieve a specific kitchen order by ID.
     *
     * @param id order ID
     * @return kitchen order details
     */
    KitchenOrderResponse getKitchenOrderById(Long id);

    /**
     * Batch action: "Nấu tất cả".
     * Advances parent order to COOKING (if PENDING) and transitions all PENDING items to COOKING.
     *
     * @param id order ID
     * @return updated kitchen order response
     */
    KitchenOrderResponse cookAll(Long id);

    default KitchenOrderResponse cookAll(Long id, List<Long> stationIds) {
        return cookAll(id);
    }

    /**
     * Batch action: "Ra tất cả".
     * Transitions all COOKING items to READY, and notifies service staff.
     *
     * @param id order ID
     * @return updated kitchen order response
     */
    KitchenOrderResponse readyAll(Long id);

    default KitchenOrderResponse readyAll(Long id, List<Long> stationIds) {
        return readyAll(id);
    }

    /**
     * Update an individual OrderItem status (PENDING -> COOKING -> READY -> COMPLETED).
     * Automatically completes parent order when all non-cancelled items are COMPLETED.
     *
     * @param orderId parent order ID
     * @param itemId order item ID
     * @param request status update request
     * @return updated order item response
     */
    OrderItemResponse updateOrderItemStatus(Long orderId, Long itemId, UpdateOrderItemStatusRequest request);

    void printReadyTicket(Long orderId);

    default void printReadyTicket(Long orderId, List<Long> stationIds) {
        printReadyTicket(orderId);
    }

    default void printReadyTicket(Long orderId, List<Long> stationIds, String printerName, String paperSize) {
        printReadyTicket(orderId, stationIds);
    }

    default void printReadyTicket(Long orderId, List<Long> stationIds, String agentId, String printerName, String paperSize) {
        printReadyTicket(orderId, stationIds, printerName, paperSize);
    }

    void printOrderTicket(Long orderId);

    default void printOrderTicket(Long orderId, List<Long> stationIds) {
        printOrderTicket(orderId);
    }

    default void printOrderTicket(Long orderId, List<Long> stationIds, String printerName, String paperSize) {
        printOrderTicket(orderId, stationIds);
    }

    default void printOrderTicket(Long orderId, List<Long> stationIds, String agentId, String printerName, String paperSize) {
        printOrderTicket(orderId, stationIds, printerName, paperSize);
    }

    default List<com.roms.dto.response.KitchenCancelRequestResponse> getPendingCancelRequests(List<Long> stationIds) {
        return java.util.Collections.emptyList();
    }

    default OrderItemResponse approveCancelRequest(Long itemId) {
        throw new UnsupportedOperationException("Not implemented");
    }

    default OrderItemResponse rejectCancelRequest(Long itemId, String reason) {
        throw new UnsupportedOperationException("Not implemented");
    }
}
