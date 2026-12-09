package com.roms.dto.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReadyDishesEvent {

    private Long orderId;
    private Long sessionId;
    private Long tableId;
    private String tableCode;
    private Long orderItemId;
    private String menuItemName;
    private Long stationId;
    private String stationName;
    private Integer quantity;
    private String note;
    private String status;
    private LocalDateTime readyAt;
}

