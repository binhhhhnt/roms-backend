package com.roms.entity;

import com.roms.enums.StockMovementType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "stock_movements")
@Getter
@Setter
@Builder
public class StockMovement {

    public StockMovement() {
    }

    public StockMovement(Long id, Ingredient ingredient, StockMovementType movementType,
                         BigDecimal quantityChange, BigDecimal balanceAfter, PurchaseItem purchaseItem,
                         OrderItem orderItem, InventoryCheckItem inventoryCheckItem, String note,
                         LocalDateTime occurredAt) {
        this(id, ingredient, movementType, quantityChange, balanceAfter, purchaseItem,
                orderItem, inventoryCheckItem, null, note, occurredAt);
    }

    public StockMovement(Long id, Ingredient ingredient, StockMovementType movementType,
                         BigDecimal quantityChange, BigDecimal balanceAfter, PurchaseItem purchaseItem,
                         OrderItem orderItem, InventoryCheckItem inventoryCheckItem,
                         ProductionBatch productionBatch, String note, LocalDateTime occurredAt) {
        this.id = id;
        this.ingredient = ingredient;
        this.movementType = movementType;
        this.quantityChange = quantityChange;
        this.balanceAfter = balanceAfter;
        this.purchaseItem = purchaseItem;
        this.orderItem = orderItem;
        this.inventoryCheckItem = inventoryCheckItem;
        this.productionBatch = productionBatch;
        this.note = note;
        this.occurredAt = occurredAt;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ingredient_id", nullable = false)
    private Ingredient ingredient;

    @Enumerated(EnumType.STRING)
    @Column(name = "movement_type", nullable = false, length = 30)
    private StockMovementType movementType;

    @Column(name = "quantity_change", nullable = false, precision = 12, scale = 3)
    private BigDecimal quantityChange;

    @Column(name = "balance_after", nullable = false, precision = 12, scale = 3)
    private BigDecimal balanceAfter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_item_id")
    private PurchaseItem purchaseItem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_item_id")
    private OrderItem orderItem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inventory_check_item_id")
    private InventoryCheckItem inventoryCheckItem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "production_batch_id")
    private ProductionBatch productionBatch;

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;

    @CreationTimestamp
    @Column(name = "occurred_at", nullable = false, updatable = false)
    private LocalDateTime occurredAt;
}
