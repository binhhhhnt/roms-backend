package com.roms.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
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
public class CompleteProductionBatchRequest {

    @DecimalMin(value = "0.001", message = "Actual yield must be > 0")
    private BigDecimal actualYield;

    @Size(max = 500, message = "Note must not exceed 500 characters")
    private String note;

    @Valid
    private List<BatchInputRequest> inputs;
}
