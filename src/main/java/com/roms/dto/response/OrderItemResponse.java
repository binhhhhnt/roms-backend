package com.roms.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.roms.enums.MenuItemStatus;
import com.roms.enums.OrderItemStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderItemResponse {

    private Long id;
    private Long menuItemId;
    private String menuItemName;
    private MenuItemStatus menuItemStatus;
    private Long stationId;
    private String stationName;
    private Integer quantity;
    private Integer returnedQuantity;
    private BigDecimal unitPrice;
    private BigDecimal subtotal;

    @JsonProperty("is_direct_sale")
    private Boolean isDirectSale;

    @JsonProperty("tax_rate")
    private BigDecimal taxRate;

    @JsonProperty("is_vat_inclusive")
    private Boolean isVatInclusive;

    private OrderItemStatus status;
    private String note;
    private String terminationReason;
    private Long terminatedById;
    private LocalDateTime terminatedAt;
    private Long returnedById;
    private String returnedByName;
    private String returnReason;
    private String cancelRequestStatus;
    private Integer cancelRequestQuantity;
    private LocalDateTime createdAt;
}
