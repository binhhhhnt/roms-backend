package com.roms.mapper;

import com.roms.dto.request.MenuItemWriteRequest;
import com.roms.dto.response.MenuItemResponse;
import com.roms.dto.response.MenuItemReadResponse;
import com.roms.dto.response.CategoryResponse;
import com.roms.dto.response.MenuItemImageResponse;
import com.roms.dto.response.MenuItemSellabilityResponse;
import java.math.BigDecimal;
import java.util.List;
import com.roms.entity.KitchenStation;
import com.roms.entity.MenuItem;
import org.springframework.stereotype.Component;

@Component
public class MenuItemMapper {
    public MenuItemReadResponse toReadResponse(MenuItem item, CategoryResponse category,
            List<MenuItemImageResponse> images, MenuItemSellabilityResponse sellability) {
        return toReadResponse(item, category, images, sellability, null);
    }

    public MenuItemReadResponse toReadResponse(MenuItem item, CategoryResponse category,
            List<MenuItemImageResponse> images, MenuItemSellabilityResponse sellability,
            KitchenStation defaultStation) {
        Long taxCatId = item.getTaxCategory() != null ? item.getTaxCategory().getId() : null;
        BigDecimal taxRate = item.getTaxCategory() != null ? item.getTaxCategory().getRate() : null;
        KitchenStation directStation = item.getStation();
        KitchenStation effectiveStation = resolveEffectiveStation(item, defaultStation);

        return MenuItemReadResponse.builder().id(item.getId()).category(category)
                .name(item.getName()).description(item.getDescription()).price(item.getPrice())
                .isFeatured(item.getIsFeatured()).isDirectSale(item.getIsDirectSale()).status(item.getStatus()).images(images)
                .taxCategoryId(taxCatId)
                .taxRate(taxRate)
                .stationId(directStation != null ? directStation.getId() : null)
                .stationName(directStation != null ? directStation.getName() : null)
                .effectiveStationId(effectiveStation != null ? effectiveStation.getId() : null)
                .effectiveStationName(effectiveStation != null ? effectiveStation.getName() : null)
                .availability(MenuItemReadResponse.Availability.builder()
                        .sellable(sellability.isSellable()).reason(sellability.getReason())
                        .requestedQuantity(sellability.getRequestedQuantity())
                        .maxPossibleQuantity(sellability.getMaxPossibleQuantity()).build())
                .build();
    }

    public KitchenStation resolveEffectiveStation(MenuItem item, KitchenStation defaultStation) {
        if (item.getStation() != null && Boolean.TRUE.equals(item.getStation().getIsActive())) {
            return item.getStation();
        }
        return defaultStation;
    }

    public void updateEntity(MenuItemWriteRequest request, MenuItem item) {
        item.setName(request.getName().trim());
        item.setDescription(request.getDescription());
        item.setPrice(request.getPrice());
        item.setIsFeatured(request.getIsFeatured());
        if (request.getIsDirectSale() != null) {
            item.setIsDirectSale(request.getIsDirectSale());
        }
        if (request.getStatus() != null) {
            item.setStatus(request.getStatus());
        }
    }

    public MenuItemResponse toResponse(MenuItem item) {
        Long taxCatId = item.getTaxCategory() != null ? item.getTaxCategory().getId() : null;
        BigDecimal taxRate = item.getTaxCategory() != null ? item.getTaxCategory().getRate() : null;

        return MenuItemResponse.builder().id(item.getId()).categoryId(item.getCategory().getId())
                .name(item.getName()).description(item.getDescription()).price(item.getPrice())
                .isFeatured(item.getIsFeatured()).isDirectSale(item.getIsDirectSale()).status(item.getStatus())
                .taxCategoryId(taxCatId).taxRate(taxRate)
                .stationId(item.getStation() != null ? item.getStation().getId() : null)
                .stationName(item.getStation() != null ? item.getStation().getName() : null)
                .build();
    }
}
