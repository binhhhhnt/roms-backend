package com.roms.entity;

import com.roms.enums.IngredientType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "ingredients")
@Getter
@Setter
@Builder
@lombok.NoArgsConstructor
public class Ingredient {

    public Ingredient(Long id, String name, String unit, BigDecimal currentStock,
                      BigDecimal minimumStock, Boolean isActive, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this(id, name, unit, IngredientType.RAW, null, currentStock, minimumStock, isActive, createdAt, updatedAt);
    }

    public Ingredient(Long id, String name, String unit, IngredientType ingredientType, BigDecimal expectedYield,
                      BigDecimal currentStock, BigDecimal minimumStock, Boolean isActive,
                      LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.name = name;
        this.unit = unit;
        this.ingredientType = ingredientType != null ? ingredientType : IngredientType.RAW;
        this.expectedYield = expectedYield;
        this.currentStock = currentStock != null ? currentStock : BigDecimal.ZERO;
        this.minimumStock = minimumStock;
        this.isActive = isActive != null ? isActive : true;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "unit", nullable = false, length = 20)
    private String unit;

    @Enumerated(EnumType.STRING)
    @Column(name = "ingredient_type", nullable = false, length = 20)
    @Builder.Default
    private IngredientType ingredientType = IngredientType.RAW;

    @Column(name = "expected_yield", precision = 12, scale = 3)
    private BigDecimal expectedYield;

    @Column(name = "current_stock", nullable = false, precision = 12, scale = 3)
    @Builder.Default
    private BigDecimal currentStock = BigDecimal.ZERO;

    @Column(name = "minimum_stock", precision = 12, scale = 3)
    private BigDecimal minimumStock;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
