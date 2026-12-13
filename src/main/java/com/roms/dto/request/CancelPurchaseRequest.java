package com.roms.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelPurchaseRequest {

    @NotBlank(message = "Cancel reason cannot be blank")
    @Size(max = 1000, message = "Cancel reason cannot exceed 1000 characters")
    private String cancelReason;
}
