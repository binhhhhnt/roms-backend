package com.roms.dto.request;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProformaPrintRequest {
    private String promotionCode;
    private BigDecimal discountAmount;
    private BigDecimal surchargeAmount;
    @Size(max = 255, message = "Surcharge note must not exceed 255 characters")
    private String surchargeNote;
    private String agentId;
    private String printerName;
    private String paperSize;
}
