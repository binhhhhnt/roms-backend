package com.roms.service;

import com.roms.common.PageResponse;
import com.roms.dto.request.CancelOrderItemRequest;
import com.roms.dto.request.CancelOrderRequest;
import com.roms.dto.request.CreateOrderRequest;
import com.roms.dto.response.OrderItemResponse;
import com.roms.dto.response.OrderResponse;
import com.roms.enums.OrderStatus;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;

public interface OrderService {

    /**
     * Create a new Order with atomic stock deduction and negative ORDER_CONSUMPTION movement recording.
     * Rejects with 409 Conflict if any ingredient stock is insufficient or menu item is unavailable.
     * Records snapshot tax_rate and is_vat_inclusive on order items.
     * Emits STOMP event after successful commit.
     *
     * @param request create order request containing session ID and item lines
     * @return created order response
     */
    OrderResponse createOrder(CreateOrderRequest request);

    /**
     * Retrieve order details by ID.
     * Enforces table isolation if requested by a TABLE_ACCOUNT.
     *
     * @param id order ID
     * @return order details
     */
    OrderResponse getOrderById(Long id);

    /**
     * Retrieve orders with optional filters by session ID and status.
     *
     * @param sessionId optional session ID filter
     * @param status optional order status filter
     * @return list of orders
     */
    List<OrderResponse> getOrders(Long sessionId, OrderStatus status);

    /**
     * Retrieve paged orders with optional filters by status, session code/ID, and date range.
     */
    PageResponse<OrderResponse> getOrdersPaged(
            OrderStatus status,
            String session,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable);

    /**
     * Cancel an entire Order when in PENDING status.
     * Allowed by SERVICE_STAFF, OWNER, or matching TABLE_ACCOUNT.
     * Restores deducted ingredient quantities from recorded consumption movements
     * and appends compensating positive movements. Rejects with 409 Conflict if not PENDING.
     *
     * @param id order ID
     * @param request cancellation request containing reason
     * @return updated order response
     */
    OrderResponse cancelOrder(Long id, CancelOrderRequest request);

    /**
     * Cancel an individual OrderItem when in PENDING status.
     * Allowed by SERVICE_STAFF, OWNER, or matching TABLE_ACCOUNT.
     * Restores deducted ingredient quantities and appends compensating movements.
     * Rejects with 409 Conflict if not PENDING.
     *
     * @param orderId order ID
     * @param itemId order item ID
     * @param request cancellation request containing reason
     * @return updated order item response
     */
    OrderItemResponse cancelOrderItem(Long orderId, Long itemId, CancelOrderItemRequest request);

    OrderItemResponse requestCancelCookingItem(Long orderId, Long itemId, CancelOrderItemRequest request);

    OrderItemResponse approveCookingCancelItem(Long orderId, Long itemId, com.roms.entity.User approver);

    /**
     * Waitstaff delivery confirmation: mark a READY item as COMPLETED.
     * Auto-completes parent order when all non-cancelled items reach COMPLETED.
     *
     * @param orderId order ID
     * @param itemId order item ID
     * @return updated order item response
     */
    OrderItemResponse completeOrderItem(Long orderId, Long itemId);

    /**
     * Get all direct-sale items (e.g. beer, wine, bottled drinks) of a service session
     * for table inventory check.
     *
     * @param sessionId service session ID
     * @return list of direct sale items
     */
    List<com.roms.dto.response.DirectSaleItemDto> getSessionDirectSaleItems(Long sessionId);

    /**
     * Return unused intact direct-sale items to warehouse inventory.
     * Restores stock, records ORDER_RETURN stock movements, updates returned_quantity and returned_by.
     *
     * @param sessionId service session ID
     * @param request return items request
     * @return updated list of direct sale items
     */
    List<com.roms.dto.response.DirectSaleItemDto> returnSessionDirectSaleItems(Long sessionId, com.roms.dto.request.ReturnOrderItemsRequest request);
}
