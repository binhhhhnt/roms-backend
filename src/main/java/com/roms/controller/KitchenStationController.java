package com.roms.controller;

import com.roms.common.ApiResponse;
import com.roms.dto.request.AssignStationMenuItemsRequest;
import com.roms.dto.request.KitchenStationRequest;
import com.roms.dto.response.KitchenStationResponse;
import com.roms.dto.response.StationMenuCategoryNode;
import com.roms.service.KitchenStationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class KitchenStationController {

    private final KitchenStationService stationService;

    @GetMapping("/api/kitchen/stations")
    @PreAuthorize("hasAnyRole('KITCHEN_STAFF', 'SERVICE_STAFF', 'CASHIER_STAFF', 'OWNER')")
    public ResponseEntity<ApiResponse<List<KitchenStationResponse>>> getActiveStations() {
        return ResponseEntity.ok(ApiResponse.success(
                "Active kitchen stations retrieved successfully",
                stationService.getActiveStations()
        ));
    }

    @GetMapping("/api/owner/kitchen-stations")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<List<KitchenStationResponse>>> getAllStationsForOwner() {
        return ResponseEntity.ok(ApiResponse.success(
                "Kitchen stations retrieved successfully",
                stationService.getAllStationsForOwner()
        ));
    }

    @PostMapping("/api/owner/kitchen-stations")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<KitchenStationResponse>> createStation(
            @Valid @RequestBody KitchenStationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        "Kitchen station created successfully",
                        stationService.createStation(request)
                ));
    }

    @PutMapping("/api/owner/kitchen-stations/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<KitchenStationResponse>> updateStation(
            @PathVariable("id") Long id,
            @Valid @RequestBody KitchenStationRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Kitchen station updated successfully",
                stationService.updateStation(id, request)
        ));
    }

    @DeleteMapping("/api/owner/kitchen-stations/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<Void>> deleteStation(@PathVariable("id") Long id) {
        stationService.deleteStation(id);
        return ResponseEntity.ok(ApiResponse.success("Kitchen station deactivated successfully", null));
    }

    @GetMapping("/api/owner/kitchen-stations/menu-tree")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<List<StationMenuCategoryNode>>> getMenuAssignmentTree() {
        return ResponseEntity.ok(ApiResponse.success(
                "Menu assignment tree retrieved successfully",
                stationService.getMenuAssignmentTree()
        ));
    }

    @PutMapping("/api/owner/kitchen-stations/{id}/menu-items")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<Void>> assignMenuItems(
            @PathVariable("id") Long id,
            @RequestBody(required = false) AssignStationMenuItemsRequest request) {
        stationService.assignMenuItems(id, request != null ? request.getMenuItemIds() : List.of());
        return ResponseEntity.ok(ApiResponse.success("Menu items assigned to kitchen station successfully", null));
    }
}
