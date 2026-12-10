package com.roms.entity;

import com.roms.enums.OrderItemStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "order_items")
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OrderItem {

    public OrderItem(Long id, Order order, MenuItem menuItem, Integer quantity, BigDecimal unitPrice,
            String note, OrderItemStatus status, String terminationReason, User terminatedBy,
            LocalDateTime terminatedAt, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.order = order;
        this.menuItem = menuItem;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.note = note;
        this.status = status != null ? status : OrderItemStatus.PENDING;
        this.terminationReason = terminationReason;
        this.terminatedBy = terminatedBy;
        this.terminatedAt = terminatedAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.taxRate = BigDecimal.valueOf(8.00);
        this.isVatInclusive = true;
        this.returnedQuantity = 0;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "menu_item_id", nullable = false)
    private MenuItem menuItem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "station_id", nullable = false, updatable = false)
    private KitchenStation station;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "split_from_item_id")
    private OrderItem splitFromItem;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "returned_quantity", nullable = false)
    @Builder.Default
    private Integer returnedQuantity = 0;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "returned_by")
    private User returnedBy;

    @Column(name = "return_reason", length = 255)
    private String returnReason;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "tax_rate", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal taxRate = BigDecimal.valueOf(8.00);

    @Column(name = "is_vat_inclusive", nullable = false)
    @Builder.Default
    private Boolean isVatInclusive = true;

    @Column(name = "note", length = 255)
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private OrderItemStatus status = OrderItemStatus.PENDING;

    @Column(name = "termination_reason", length = 255)
    private String terminationReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "terminated_by")
    private User terminatedBy;

    @Column(name = "terminated_at")
    private LocalDateTime terminatedAt;

    @Column(name = "cancel_request_status", length = 20)
    private String cancelRequestStatus;

    @Column(name = "cancel_request_quantity")
    private Integer cancelRequestQuantity;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
