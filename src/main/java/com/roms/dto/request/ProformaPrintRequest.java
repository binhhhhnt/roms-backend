package com.roms.dto.request;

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
    private String surchargeNote;
    private String printerName;
    private String paperSize;
}
