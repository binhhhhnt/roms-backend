package com.roms.dto.request;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RejectCancelRequest {

    @Size(max = 255, message = "reason must not exceed 255 characters")
    private String reason;
}
