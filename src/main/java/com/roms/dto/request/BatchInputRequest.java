package com.roms.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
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
public class BatchInputRequest {

    @NotNull(message = "Ingredient ID must not be null")
    private Long ingredientId;

    @NotNull(message = "Actual quantity must not be null")
    @DecimalMin(value = "0.001", message = "Actual quantity must be > 0")
    private BigDecimal actualQuantity;
}
