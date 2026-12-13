package com.roms.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateProductionBatchRequest {

    @NotNull(message = "Preparation ID must not be null")
    private Long preparationId;

    @NotNull(message = "Target yield must not be null")
    @DecimalMin(value = "0.001", message = "Target yield must be > 0")
    private BigDecimal targetYield;

    @Size(max = 1000, message = "Note must not exceed 1000 characters")
    private String note;
}
