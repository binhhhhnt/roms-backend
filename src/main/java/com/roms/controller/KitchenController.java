package com.roms.controller;

import com.roms.common.ApiResponse;
import com.roms.dto.request.RejectCancelRequest;
import com.roms.dto.request.PrintTargetRequest;
import com.roms.dto.request.UpdateOrderItemStatusRequest;
import com.roms.dto.response.KitchenCancelRequestResponse;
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
@RequestMapping("/api/kitchen")
@RequiredArgsConstructor
public class KitchenController {

    private final KitchenService kitchenService;

    @GetMapping("/orders")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'SERVICE_STAFF', 'CASHIER_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<List<KitchenOrderResponse>>> getOrders(
            @RequestParam(name = "status", required = false) OrderStatus status,
            @RequestParam(name = "stationIds", required = false) List<Long> stationIds) {
        List<KitchenOrderResponse> response = (stationIds == null || stationIds.isEmpty())
                ? kitchenService.getKitchenOrders(status)
                : kitchenService.getKitchenOrders(status, stationIds);
        return ResponseEntity.ok(ApiResponse.success("Kitchen orders retrieved successfully", response));
    }

    @GetMapping("/orders/{id}")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'SERVICE_STAFF', 'CASHIER_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<KitchenOrderResponse>> getOrderById(@PathVariable("id") Long id) {
        KitchenOrderResponse response = kitchenService.getKitchenOrderById(id);
        return ResponseEntity.ok(ApiResponse.success("Kitchen order retrieved successfully", response));
    }

    @PostMapping("/orders/{id}/cook-all")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<KitchenOrderResponse>> cookAll(
            @PathVariable("id") Long id,
            @RequestParam(name = "stationIds", required = false) List<Long> stationIds) {
        KitchenOrderResponse response = (stationIds == null || stationIds.isEmpty())
                ? kitchenService.cookAll(id)
                : kitchenService.cookAll(id, stationIds);
        return ResponseEntity.ok(ApiResponse.success("All pending items marked as cooking", response));
    }

    @PostMapping("/orders/{id}/ready-all")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<KitchenOrderResponse>> readyAll(
            @PathVariable("id") Long id,
            @RequestParam(name = "stationIds", required = false) List<Long> stationIds) {
        KitchenOrderResponse response = (stationIds == null || stationIds.isEmpty())
                ? kitchenService.readyAll(id)
                : kitchenService.readyAll(id, stationIds);
        return ResponseEntity.ok(ApiResponse.success("All cooking items marked as ready", response));
    }

    @PatchMapping("/orders/{id}/items/{itemId}/status")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'SERVICE_STAFF', 'CASHIER_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<OrderItemResponse>> updateOrderItemStatus(
            @PathVariable("id") Long id,
            @PathVariable("itemId") Long itemId,
            @Valid @RequestBody UpdateOrderItemStatusRequest request) {
        OrderItemResponse response = kitchenService.updateOrderItemStatus(id, itemId, request);
        return ResponseEntity.ok(ApiResponse.success("Order item status updated successfully", response));
    }

    @PostMapping("/orders/{id}/print-ready")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'SERVICE_STAFF', 'CASHIER_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<Void>> printReadyTicket(
            @PathVariable("id") Long id,
            @RequestParam(name = "stationIds", required = false) List<Long> stationIds,
            @RequestBody(required = false) PrintTargetRequest request) {
        String agentId = request != null ? request.getAgentId() : null;
        String printerName = request != null ? request.getPrinterName() : null;
        String paperSize = request != null ? request.getPaperSize() : null;
        kitchenService.printReadyTicket(id, stationIds, agentId, printerName, paperSize);
        return ResponseEntity.ok(ApiResponse.success("Ready ticket print job dispatched", null));
    }

    @PostMapping("/orders/{id}/print-order")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'SERVICE_STAFF', 'CASHIER_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<Void>> printOrderTicket(
            @PathVariable("id") Long id,
            @RequestParam(name = "stationIds", required = false) List<Long> stationIds,
            @RequestBody(required = false) PrintTargetRequest request) {
        String agentId = request != null ? request.getAgentId() : null;
        String printerName = request != null ? request.getPrinterName() : null;
        String paperSize = request != null ? request.getPaperSize() : null;
        kitchenService.printOrderTicket(id, stationIds, agentId, printerName, paperSize);
        return ResponseEntity.ok(ApiResponse.success("Order ticket print job dispatched", null));
    }

    @GetMapping("/cancel-requests")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<List<KitchenCancelRequestResponse>>> getPendingCancelRequests(
            @RequestParam(name = "stationIds", required = false) List<Long> stationIds) {
        return ResponseEntity.ok(ApiResponse.success(
                "Pending cancel requests retrieved successfully",
                kitchenService.getPendingCancelRequests(stationIds)));
    }

    @PatchMapping("/cancel-requests/{itemId}/approve")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<OrderItemResponse>> approveCancelRequest(
            @PathVariable("itemId") Long itemId) {
        return ResponseEntity.ok(ApiResponse.success(
                "Cancel request approved successfully",
                kitchenService.approveCancelRequest(itemId)));
    }

    @PatchMapping("/cancel-requests/{itemId}/reject")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<OrderItemResponse>> rejectCancelRequest(
            @PathVariable("itemId") Long itemId,
            @Valid @RequestBody(required = false) RejectCancelRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Cancel request rejected successfully",
                kitchenService.rejectCancelRequest(itemId, request != null ? request.getReason() : null)));
    }
}
