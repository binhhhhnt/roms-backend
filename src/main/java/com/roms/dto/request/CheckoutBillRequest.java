package com.roms.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutBillRequest {

    private String promotionCode;

    @Valid
    private List<SplitBillItemDto> items;

    @NotEmpty(message = "At least one payment method is required")
    @Valid
    private List<PaymentItemDto> payments;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SplitBillItemDto {
        @NotNull(message = "Order item ID is required")
        private Long orderItemId;

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        private Integer quantity;
    }
}

