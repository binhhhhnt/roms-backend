package com.roms.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "purchase_items")
@Getter
@Setter
@Builder
public class PurchaseItem {

    public PurchaseItem() {
    }

    public PurchaseItem(Long id, Purchase purchase, Ingredient ingredient, BigDecimal quantity,
                        BigDecimal subtotal, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this(id, purchase, ingredient, quantity, subtotal, null, createdAt, updatedAt);
    }

    public PurchaseItem(Long id, Purchase purchase, Ingredient ingredient, BigDecimal quantity,
                        BigDecimal subtotal, String adjustmentReason,
                        LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.purchase = purchase;
        this.ingredient = ingredient;
        this.quantity = quantity;
        this.subtotal = subtotal;
        this.adjustmentReason = adjustmentReason;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_id", nullable = false)
    private Purchase purchase;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ingredient_id", nullable = false)
    private Ingredient ingredient;

    @Column(name = "quantity", nullable = false, precision = 12, scale = 3)
    private BigDecimal quantity;

    @Column(name = "subtotal", nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "adjustment_reason", columnDefinition = "TEXT")
    private String adjustmentReason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
