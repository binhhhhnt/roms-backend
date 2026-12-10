package com.roms.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KitchenCancelRequestResponse {
    private Long orderItemId;
    private Long orderId;
    private Long tableId;
    private String tableCode;
    private Long menuItemId;
    private String menuItemName;
    private Long stationId;
    private String stationName;
    private Integer currentQuantity;
    private Integer cancelRequestQuantity;
    private String reason;
    private String requestedByName;
    private LocalDateTime requestedAt;
}
