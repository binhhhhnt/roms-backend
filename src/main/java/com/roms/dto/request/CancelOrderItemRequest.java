package com.roms.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelOrderItemRequest {

    @Size(max = 500, message = "reason must not exceed 500 characters")
    private String reason;

    @Min(value = 1, message = "quantity must be at least 1")
    private Integer quantity;

    public CancelOrderItemRequest(String reason) {
        this.reason = reason;
    }
}
