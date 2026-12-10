package com.roms.controller;

import com.roms.common.ApiResponse;
import com.roms.dto.request.CheckoutBillRequest;
import com.roms.dto.request.PrintTargetRequest;
import com.roms.dto.request.ProformaPrintRequest;
import com.roms.dto.response.BillPreviewResponse;
import com.roms.dto.response.BillResponse;
import com.roms.service.BillService;
import com.roms.service.PrinterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/bills")
@RequiredArgsConstructor
public class BillController {

    private final BillService billService;
    private final PrinterService printerService;

    @GetMapping("/sessions/{sessionId}/preview")
    @PreAuthorize("hasAnyRole('OWNER', 'SERVICE_STAFF', 'CASHIER_STAFF')")
    public ResponseEntity<ApiResponse<BillPreviewResponse>> getBillPreview(@PathVariable Long sessionId) {
        BillPreviewResponse response = billService.getBillPreview(sessionId);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin tạm tính hóa đơn thành công", response));
    }

    @PostMapping("/sessions/{sessionId}/checkout")
    @PreAuthorize("hasAnyRole('OWNER', 'SERVICE_STAFF', 'CASHIER_STAFF')")
    public ResponseEntity<ApiResponse<BillResponse>> checkout(
            @PathVariable Long sessionId,
            @Valid @RequestBody CheckoutBillRequest request) {
        BillResponse response = billService.checkout(sessionId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Thanh toán và tạo hóa đơn thành công", response));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER', 'SERVICE_STAFF', 'CASHIER_STAFF')")
    public ResponseEntity<ApiResponse<BillResponse>> getBillById(@PathVariable Long id) {
        BillResponse response = billService.getBillById(id);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin hóa đơn thành công", response));
    }

    @GetMapping("/sessions/{sessionId}")
    @PreAuthorize("hasAnyRole('OWNER', 'SERVICE_STAFF', 'CASHIER_STAFF')")
    public ResponseEntity<ApiResponse<BillResponse>> getBillBySessionId(@PathVariable Long sessionId) {
        BillResponse response = billService.getBillBySessionId(sessionId);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin hóa đơn theo phiên thành công", response));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('OWNER', 'CASHIER_STAFF', 'SERVICE_STAFF')")
    public ResponseEntity<ApiResponse<Page<BillResponse>>> getBills(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @PageableDefault(size = 20) Pageable pageable) {
        Page<BillResponse> response = billService.getBills(search, fromDate, toDate, pageable);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách hóa đơn thành công", response));
    }

    @PostMapping("/{id}/print")
    @PreAuthorize("hasAnyRole('OWNER', 'SERVICE_STAFF', 'CASHIER_STAFF')")
    public ResponseEntity<ApiResponse<Void>> printBill(
            @PathVariable Long id,
            @RequestBody(required = false) PrintTargetRequest request) {
        printerService.printBill(
                id,
                request != null ? request.getPrinterName() : null,
                request != null ? request.getPaperSize() : null);
        return ResponseEntity.ok(ApiResponse.success("Yêu cầu in hóa đơn đã được gửi tới máy in", null));
    }

    @PostMapping("/sessions/{sessionId}/print-proforma")
    @PreAuthorize("hasAnyRole('OWNER', 'SERVICE_STAFF', 'CASHIER_STAFF')")
    public ResponseEntity<ApiResponse<Void>> printProforma(
            @PathVariable Long sessionId,
            @RequestBody(required = false) ProformaPrintRequest request) {
        printerService.printProforma(sessionId, request);
        return ResponseEntity.ok(ApiResponse.success("Yêu cầu in phiếu tạm tính đã được gửi tới máy in", null));
    }
}
