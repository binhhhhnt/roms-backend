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
public class PreparationRecipeItemRequest {

    @NotNull(message = "Input ingredient ID must not be null")
    private Long inputIngredientId;

    @NotNull(message = "Quantity required must not be null")
    @DecimalMin(value = "0.001", message = "Quantity required must be > 0")
    private BigDecimal quantityRequired;
}
