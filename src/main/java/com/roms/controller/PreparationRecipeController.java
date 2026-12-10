package com.roms.controller;

import com.roms.common.ApiResponse;
import com.roms.dto.request.UpdatePreparationRecipeRequest;
import com.roms.dto.response.PreparationRecipeResponse;
import com.roms.service.PreparationRecipeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/preparations/{preparationId}/recipe")
@RequiredArgsConstructor
public class PreparationRecipeController {

    private final PreparationRecipeService preparationRecipeService;

    @GetMapping
    @PreAuthorize("hasAnyRole('OWNER', 'KITCHEN_STAFF', 'INVENTORY_STAFF')")
    public ResponseEntity<ApiResponse<PreparationRecipeResponse>> getRecipe(@PathVariable Long preparationId) {
        return ResponseEntity.ok(ApiResponse.success(preparationRecipeService.getRecipe(preparationId)));
    }

    @PutMapping
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<PreparationRecipeResponse>> replaceRecipe(
            @PathVariable Long preparationId,
            @Valid @RequestBody UpdatePreparationRecipeRequest request) {
        var response = preparationRecipeService.replaceRecipe(preparationId, request);
        return ResponseEntity.ok(ApiResponse.success("Cập nhật công thức bán thành phẩm thành công", response));
    }
}
