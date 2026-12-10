package com.roms.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelReturnAuditItemResponse {
    private Long orderItemId;
    private Long orderId;
    private Long sessionId;
    private String sessionCode;
    private String tableName;
    private String menuItemName;
    private Boolean isDirectSale;
    /**
     * CANCELLED | RETURN_COOKED | RETURN_DIRECT
     */
    private String eventType;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal lossAmount;
    private String reason;
    private String actorName;
    private LocalDateTime occurredAt;
}
