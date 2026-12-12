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
public class UpdatePurchaseItemRequest {

    @NotNull(message = "Quantity must not be null")
    @DecimalMin(value = "0", message = "Quantity must be >= 0")
    private BigDecimal quantity;

    @NotNull(message = "Subtotal must not be null")
    @DecimalMin(value = "0", message = "Subtotal must be >= 0")
    private BigDecimal subtotal;

    @Size(max = 1000, message = "Reason must not exceed 1000 characters")
    private String reason;
}
