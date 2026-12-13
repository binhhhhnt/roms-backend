package com.roms.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "purchases")
@Getter
@Setter
@lombok.NoArgsConstructor
public class Purchase {

    public Purchase(Long id, LocalDate purchaseDate, BigDecimal totalAmount, User createdBy,
                    String note, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this(id, purchaseDate, totalAmount, createdBy, note, null, null, null, createdAt, updatedAt);
    }

    @Builder
    public Purchase(Long id, LocalDate purchaseDate, BigDecimal totalAmount, User createdBy,
                    String note, LocalDateTime cancelledAt, User cancelledBy, String cancelReason,
                    LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.purchaseDate = purchaseDate;
        this.totalAmount = totalAmount != null ? totalAmount : BigDecimal.ZERO;
        this.createdBy = createdBy;
        this.note = note;
        this.cancelledAt = cancelledAt;
        this.cancelledBy = cancelledBy;
        this.cancelReason = cancelReason;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "purchase_date", nullable = false)
    private LocalDate purchaseDate;

    @Column(name = "total_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelled_by")
    private User cancelledBy;

    @Column(name = "cancel_reason", columnDefinition = "TEXT")
    private String cancelReason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
