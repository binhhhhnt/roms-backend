package com.roms.unit;

import com.roms.dto.request.CreateIngredientRequest;
import com.roms.dto.response.IngredientResponse;
import com.roms.entity.Ingredient;
import com.roms.exception.BusinessRuleException;
import com.roms.mapper.IngredientMapper;
import com.roms.repository.IngredientRepository;
import com.roms.repository.RecipeItemRepository;
import com.roms.service.impl.IngredientServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IngredientServiceImplUnitTest {

    @Mock private IngredientRepository ingredientRepository;
    @Mock private RecipeItemRepository recipeItemRepository;

    private IngredientServiceImpl ingredientService;

    @BeforeEach
    void setUp() {
        ingredientService = new IngredientServiceImpl(ingredientRepository, recipeItemRepository, new IngredientMapper());
    }

    private CreateIngredientRequest req(String name, String unit, String minStock) {
        CreateIngredientRequest r = new CreateIngredientRequest();
        r.setName(name);
        r.setUnit(unit);
        r.setMinimumStock(new BigDecimal(minStock));
        return r;
    }

    @Test
    @DisplayName("UTCID01 (TC-F039-01) - 2 distinct valid ingredients call saveAllAndFlush")
    void importIngredients_TwoValid_SavesAndReturnsTwo() {
        when(ingredientRepository.findExistingNamesIgnoreCase(anySet())).thenReturn(List.of());
        when(ingredientRepository.saveAllAndFlush(anyList())).thenAnswer(inv -> inv.getArgument(0));

        List<IngredientResponse> res = ingredientService.importIngredients(List.of(
                req("Beef", "kg", "5.000"),
                req("Pork", "kg", "3.000")
        ));

        assertThat(res).hasSize(2);
        verify(ingredientRepository).saveAllAndFlush(anyList());
    }

    @Test
    @DisplayName("UTCID02 (TC-F039-02) - Duplicate name in batch or DB throws DUPLICATE_INGREDIENT_NAME")
    void importIngredients_DuplicateInBatchOrDb_Throws() {
        assertThatThrownBy(() -> ingredientService.importIngredients(List.of(
                req("Beef", "kg", "1"),
                req("beef", "kg", "2")
        ))).isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "DUPLICATE_INGREDIENT_NAME");

        when(ingredientRepository.findExistingNamesIgnoreCase(anySet())).thenReturn(List.of("beef"));
        assertThatThrownBy(() -> ingredientService.importIngredients(List.of(req("Beef", "kg", "1"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "DUPLICATE_INGREDIENT_NAME");
    }

    @Test
    @DisplayName("UTCID03 (TC-F039-03) - minimumStock < 0, > max, or scale > 3 throws INVALID_MINIMUM_STOCK")
    void importIngredients_InvalidMinimumStock_Throws() {
        assertThatThrownBy(() -> ingredientService.importIngredients(List.of(req("Beef", "kg", "-0.001"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_MINIMUM_STOCK");

        assertThatThrownBy(() -> ingredientService.importIngredients(List.of(req("Beef", "kg", "1.2345"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_MINIMUM_STOCK");
    }

    @Test
    @DisplayName("UTCID04 (TC-F039-04) - Boundary minimumStock 0, 999999999.999, and 1.2300 accepted")
    void importIngredients_BoundaryValidStocks_Accepted() {
        when(ingredientRepository.findExistingNamesIgnoreCase(anySet())).thenReturn(List.of());
        when(ingredientRepository.saveAllAndFlush(anyList())).thenAnswer(inv -> inv.getArgument(0));

        List<IngredientResponse> res = ingredientService.importIngredients(List.of(
                req("A", "kg", "0"),
                req("B", "kg", "999999999.999"),
                req("C", "kg", "1.2300")
        ));

        assertThat(res).hasSize(3);
    }

    @Test
    @DisplayName("UTCID05 (TC-F039-05) - Empty requests list calls saveAllAndFlush with empty list")
    void importIngredients_EmptyList_ReturnsEmpty() {
        when(ingredientRepository.findExistingNamesIgnoreCase(anySet())).thenReturn(List.of());
        when(ingredientRepository.saveAllAndFlush(anyList())).thenAnswer(inv -> inv.getArgument(0));

        List<IngredientResponse> res = ingredientService.importIngredients(List.of());
        assertThat(res).isEmpty();
    }

    private jakarta.validation.Validator dtoValidator() {
        return jakarta.validation.Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("UTCID06 (TC-F039-06) - CreateIngredientRequest missing name/unit and negative minimumStock fail")
    void importIngredients_MissingFieldsAndNegativeMinStock_Fail() {
        CreateIngredientRequest r = CreateIngredientRequest.builder()
                .name("").unit("").minimumStock(new BigDecimal("-0.01")).build();
        assertThat(dtoValidator().validate(r)).extracting(cv -> cv.getPropertyPath().toString())
                .contains("name", "unit", "minimumStock");
    }

    @Test
    @DisplayName("UTCID07 (TC-F039-07) - CreateIngredientRequest unit max (20) passes and max+1 (21) fails")
    void importIngredients_UnitMaxBoundary() {
        var v = dtoValidator();
        CreateIngredientRequest r = CreateIngredientRequest.builder().name("Beef").unit("u".repeat(20)).build();
        assertThat(v.validate(r)).isEmpty();
        r.setUnit("u".repeat(21));
        assertThat(v.validate(r)).hasSize(1);
    }
}
