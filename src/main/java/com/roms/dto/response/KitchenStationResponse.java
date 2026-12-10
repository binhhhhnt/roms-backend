package com.roms.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class KitchenStationResponse {
    private Long id;
    private String name;
    private String code;
    private String printerName;
    private Boolean isDefault;
    private Boolean isActive;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
