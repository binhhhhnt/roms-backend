package com.roms.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelReturnAuditSummaryResponse {
    private BigDecimal totalCancelledAmount;
    private long totalCancelledQty;
    private BigDecimal totalReturnedAmount;
    private long totalReturnedQty;
    private BigDecimal cookedReturnedAmount;
    private long cookedReturnedQty;
    private BigDecimal directReturnedAmount;
    private long directReturnedQty;
    private double cancelReturnRatePercent;
    private String topReason;
    private long topReasonCount;
}
