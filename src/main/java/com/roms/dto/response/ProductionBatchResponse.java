package com.roms.dto.response;

import com.roms.enums.ProductionBatchStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductionBatchResponse {

    private Long id;
    private String batchCode;
    private Long preparationId;
    private String preparationName;
    private String preparationUnit;
    private ProductionBatchStatus status;
    private BigDecimal expectedYield;
    private BigDecimal actualYield;
    private String note;
    private Long createdById;
    private String createdByName;
    private Long completedById;
    private String completedByName;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
    private LocalDateTime updatedAt;
    private List<BatchInputDto> inputs;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BatchInputDto {
        private Long id;
        private Long ingredientId;
        private String ingredientName;
        private String unit;
        private BigDecimal actualQuantity;
    }
}
