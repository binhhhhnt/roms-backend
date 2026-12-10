package com.roms.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UpdateTableLayoutRequest {

    @NotNull(message = "Area ID is required")
    private Long areaId;

    @NotNull(message = "Items list is required")
    @Valid
    private List<TableLayoutItemRequest> items;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TableLayoutItemRequest {

        @NotNull(message = "Table ID is required")
        private Long tableId;

        @Min(value = 0, message = "gridRow must be >= 0")
        private Integer gridRow;

        @Min(value = 0, message = "gridCol must be >= 0")
        @Max(value = 7, message = "gridCol must be <= 7")
        private Integer gridCol;
    }
}
