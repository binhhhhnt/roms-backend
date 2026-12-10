package com.roms.service;

import com.roms.dto.request.UpdateMenuStatusRequest;
import com.roms.dto.response.MenuItemSellabilityResponse;
import com.roms.dto.response.MenuItemStatusResponse;
import com.roms.entity.MenuItem;

import java.util.Collection;
import java.util.Map;

public interface MenuAvailabilityService {

    /**
     * Update the status of a menu item (AVAILABLE, TEMPORARILY_UNAVAILABLE, DISCONTINUED).
     * OWNER can set any status.
     * KITCHEN_STAFF can only set AVAILABLE or TEMPORARILY_UNAVAILABLE (DISCONTINUED yields 403 Forbidden).
     * Automatically invalidates Redis Gemini menu context cache after transaction commit.
     *
     * @param id menu item ID
     * @param request update request containing target status
     * @return updated menu item status response
     */
    MenuItemStatusResponse updateMenuStatus(Long id, UpdateMenuStatusRequest request);

    /**
     * Check live sellability of a menu item based on its status and recipe ingredients' current stock in PostgreSQL.
     * Does NOT mutate database. Does NOT cache availability.
     *
     * @param id menu item ID
     * @param quantity requested quantity (must be >= 1)
     * @return sellability details
     */
    MenuItemSellabilityResponse checkSellability(Long id, Integer quantity);

    /**
     * Batch check live sellability for a collection of already-loaded menu items with a uniform quantity.
     * Avoids N+1 recipe/ingredient queries.
     */
    Map<Long, MenuItemSellabilityResponse> checkSellabilityBatch(Collection<MenuItem> items, int quantity);

    /**
     * Batch check live sellability for a collection of already-loaded menu items with per-item quantities.
     * Avoids N+1 recipe/ingredient queries.
     */
    Map<Long, MenuItemSellabilityResponse> checkSellabilityBatch(Collection<MenuItem> items, Map<Long, Integer> quantitiesByMenuItemId);

    /**
     * Tự động quét và chuyển trạng thái các món ăn đang AVAILABLE sang TEMPORARILY_UNAVAILABLE
     * nếu các nguyên liệu bị ảnh hưởng không còn đủ để chế biến tối thiểu 1 suất.
     *
     * @param ingredientIds Danh sách ID nguyên liệu vừa bị giảm tồn kho
     */
    void autoPauseMenuItemsWithInsufficientStock(java.util.Collection<Long> ingredientIds);
}
