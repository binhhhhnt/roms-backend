package com.roms.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateProductionBatchRequest {

    @NotNull(message = "Preparation ID must not be null")
    private Long preparationId;

    @DecimalMin(value = "0.001", message = "Scale factor must be > 0")
    private BigDecimal scaleFactor;

    @DecimalMin(value = "0.001", message = "Expected yield must be > 0")
    private BigDecimal expectedYield;

    @Size(max = 500, message = "Note must not exceed 500 characters")
    private String note;

    @Valid
    private List<BatchInputRequest> inputs;
}
