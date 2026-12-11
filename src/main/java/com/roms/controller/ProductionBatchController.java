package com.roms.controller;

import com.roms.common.ApiResponse;
import com.roms.common.PageResponse;
import com.roms.dto.request.CompleteProductionBatchRequest;
import com.roms.dto.request.CreateProductionBatchRequest;
import com.roms.dto.request.UpdateProductionBatchRequest;
import com.roms.dto.response.ProductionBatchResponse;
import com.roms.enums.ProductionBatchStatus;
import com.roms.service.ProductionBatchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/production-batches")
@RequiredArgsConstructor
public class ProductionBatchController {

    private final ProductionBatchService productionBatchService;

    @GetMapping
    @PreAuthorize("hasAnyRole('OWNER', 'KITCHEN_STAFF', 'INVENTORY_STAFF')")
    public ResponseEntity<ApiResponse<PageResponse<ProductionBatchResponse>>> getBatches(
            @RequestParam(required = false) ProductionBatchStatus status,
            @RequestParam(required = false) Long preparationId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        var page = productionBatchService.getBatches(status, preparationId, pageable);
        return ResponseEntity.ok(ApiResponse.success(PageResponse.from(page)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER', 'KITCHEN_STAFF', 'INVENTORY_STAFF')")
    public ResponseEntity<ApiResponse<ProductionBatchResponse>> getBatchById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(productionBatchService.getBatchById(id)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER', 'KITCHEN_STAFF')")
    public ResponseEntity<ApiResponse<ProductionBatchResponse>> createBatch(
            @Valid @RequestBody CreateProductionBatchRequest request) {
        var response = productionBatchService.createBatch(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Tạo phiếu chế biến thành công", response));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER', 'KITCHEN_STAFF')")
    public ResponseEntity<ApiResponse<ProductionBatchResponse>> updateBatch(
            @PathVariable Long id,
            @Valid @RequestBody UpdateProductionBatchRequest request) {
        var response = productionBatchService.updateBatch(id, request);
        return ResponseEntity.ok(ApiResponse.success("Cập nhật phiếu chế biến thành công", response));
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAnyRole('OWNER', 'KITCHEN_STAFF')")
    public ResponseEntity<ApiResponse<ProductionBatchResponse>> completeBatch(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CompleteProductionBatchRequest request) {
        var response = productionBatchService.completeBatch(id, request);
        return ResponseEntity.ok(ApiResponse.success("Hoàn thành phiếu chế biến thành công", response));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('OWNER', 'KITCHEN_STAFF')")
    public ResponseEntity<ApiResponse<ProductionBatchResponse>> cancelBatch(@PathVariable Long id) {
        var response = productionBatchService.cancelBatch(id);
        return ResponseEntity.ok(ApiResponse.success("Đã hủy phiếu chế biến", response));
    }
}
