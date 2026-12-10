package com.roms.dto.request;

import com.roms.enums.OrderItemStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateOrderItemStatusRequest {

    @NotNull(message = "status is required")
    private OrderItemStatus status;

    @Min(value = 1, message = "quantity must be at least 1")
    private Integer quantity;

    public UpdateOrderItemStatusRequest(OrderItemStatus status) {
        this.status = status;
    }
}
