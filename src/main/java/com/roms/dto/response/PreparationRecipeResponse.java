package com.roms.dto.response;

import com.roms.enums.IngredientType;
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
public class PreparationRecipeResponse {

    private Long preparationId;
    private String preparationName;
    private String unit;
    private BigDecimal expectedYield;
    private List<PreparationRecipeItemDto> items;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PreparationRecipeItemDto {
        private Long id;
        private Long inputIngredientId;
        private String inputIngredientName;
        private String inputIngredientUnit;
        private IngredientType inputIngredientType;
        private BigDecimal quantityRequired;
    }
}
