package com.roms.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KitchenStationRequest {

    @NotBlank(message = "Station name is required")
    @Size(max = 100, message = "Station name must not exceed 100 characters")
    private String name;

    @NotBlank(message = "Station code is required")
    @Size(max = 50, message = "Station code must not exceed 50 characters")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Station code may only contain letters, numbers, underscores, and hyphens")
    private String code;

    @Size(max = 255, message = "Printer name must not exceed 255 characters")
    private String printerName;

    private Boolean isActive;

    private Long version;
}
