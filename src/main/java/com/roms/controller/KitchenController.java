package com.roms.controller;

import com.roms.common.ApiResponse;
import com.roms.dto.request.UpdateOrderItemStatusRequest;
import com.roms.dto.response.KitchenOrderResponse;
import com.roms.dto.response.OrderItemResponse;
import com.roms.enums.OrderStatus;
import com.roms.service.KitchenService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/kitchen/orders")
@RequiredArgsConstructor
public class KitchenController {

    private final KitchenService kitchenService;

    @GetMapping
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'SERVICE_STAFF', 'CASHIER_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<List<KitchenOrderResponse>>> getOrders(
            @RequestParam(name = "status", required = false) OrderStatus status,
            @RequestParam(name = "stationIds", required = false) List<Long> stationIds) {
        List<KitchenOrderResponse> response = (stationIds == null || stationIds.isEmpty())
                ? kitchenService.getKitchenOrders(status)
                : kitchenService.getKitchenOrders(status, stationIds);
        return ResponseEntity.ok(ApiResponse.success("Kitchen orders retrieved successfully", response));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'SERVICE_STAFF', 'CASHIER_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<KitchenOrderResponse>> getOrderById(@PathVariable("id") Long id) {
        KitchenOrderResponse response = kitchenService.getKitchenOrderById(id);
        return ResponseEntity.ok(ApiResponse.success("Kitchen order retrieved successfully", response));
    }

    @PostMapping("/{id}/accept")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<KitchenOrderResponse>> acceptOrder(@PathVariable("id") Long id) {
        KitchenOrderResponse response = kitchenService.acceptOrder(id);
        return ResponseEntity.ok(ApiResponse.success("Order accepted by kitchen", response));
    }

    @PostMapping("/{id}/cook-all")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<KitchenOrderResponse>> cookAll(
            @PathVariable("id") Long id,
            @RequestParam(name = "stationIds", required = false) List<Long> stationIds) {
        KitchenOrderResponse response = (stationIds == null || stationIds.isEmpty())
                ? kitchenService.cookAll(id)
                : kitchenService.cookAll(id, stationIds);
        return ResponseEntity.ok(ApiResponse.success("All pending items marked as cooking", response));
    }

    @PostMapping("/{id}/ready-all")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<KitchenOrderResponse>> readyAll(
            @PathVariable("id") Long id,
            @RequestParam(name = "stationIds", required = false) List<Long> stationIds) {
        KitchenOrderResponse response = (stationIds == null || stationIds.isEmpty())
                ? kitchenService.readyAll(id)
                : kitchenService.readyAll(id, stationIds);
        return ResponseEntity.ok(ApiResponse.success("All cooking items marked as ready", response));
    }

    @PatchMapping("/{id}/items/{itemId}/status")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'SERVICE_STAFF', 'CASHIER_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<OrderItemResponse>> updateOrderItemStatus(
            @PathVariable("id") Long id,
            @PathVariable("itemId") Long itemId,
            @Valid @RequestBody UpdateOrderItemStatusRequest request) {
        OrderItemResponse response = kitchenService.updateOrderItemStatus(id, itemId, request);
        return ResponseEntity.ok(ApiResponse.success("Order item status updated successfully", response));
    }

    @PostMapping("/{id}/print-ready")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'SERVICE_STAFF', 'CASHIER_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<Void>> printReadyTicket(
            @PathVariable("id") Long id,
            @RequestParam(name = "stationIds", required = false) List<Long> stationIds) {
        if (stationIds == null || stationIds.isEmpty()) {
            kitchenService.printReadyTicket(id);
        } else {
            kitchenService.printReadyTicket(id, stationIds);
        }
        return ResponseEntity.ok(ApiResponse.success("Ready ticket print job dispatched", null));
    }

    @PostMapping("/{id}/print-order")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'SERVICE_STAFF', 'CASHIER_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<Void>> printOrderTicket(
            @PathVariable("id") Long id,
            @RequestParam(name = "stationIds", required = false) List<Long> stationIds) {
        if (stationIds == null || stationIds.isEmpty()) {
            kitchenService.printOrderTicket(id);
        } else {
            kitchenService.printOrderTicket(id, stationIds);
        }
        return ResponseEntity.ok(ApiResponse.success("Order ticket print job dispatched", null));
    }
}
