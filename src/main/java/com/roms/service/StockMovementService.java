package com.roms.service;

import com.roms.dto.response.StockMovementResponse;
import com.roms.entity.Ingredient;
import com.roms.entity.InventoryCheckItem;
import com.roms.entity.OrderItem;
import com.roms.entity.ProductionBatch;
import com.roms.entity.PurchaseItem;
import com.roms.entity.StockMovement;
import com.roms.enums.StockMovementType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;

public interface StockMovementService {

    StockMovement recordInventoryAdjustment(Ingredient ingredient, BigDecimal quantityChange,
                                            InventoryCheckItem checkItem, String note);

    StockMovement recordPurchase(Ingredient ingredient, BigDecimal quantityChange,
                                 PurchaseItem purchaseItem, String note);

    StockMovement recordOrderConsumption(Ingredient ingredient, BigDecimal quantityChange,
                                         OrderItem orderItem, String note);

    StockMovement recordProductionConsumption(Ingredient ingredient, BigDecimal quantityChange,
                                              ProductionBatch productionBatch, String note);

    StockMovement recordProductionOutput(Ingredient ingredient, BigDecimal quantityChange,
                                         ProductionBatch productionBatch, String note);

    Page<StockMovementResponse> getMovements(Long ingredientId, StockMovementType movementType, Pageable pageable);

    static String formatActor(String username, String fullName) {
        if (username == null || username.isBlank()) {
            return "Hệ thống";
        }
        String cleanUsername = username.trim();
        if (fullName != null && !fullName.isBlank()) {
            return cleanUsername + " (" + fullName.trim() + ")";
        }
        return cleanUsername;
    }

    static String buildNote(String prefix, String actor) {
        String safePrefix = prefix != null ? prefix.trim() : "";
        String safeActor = (actor != null && !actor.isBlank()) ? actor.trim() : "Hệ thống";
        if (safePrefix.isEmpty()) {
            return "Bởi: " + safeActor;
        }
        return safePrefix + " • Bởi: " + safeActor;
    }
}
