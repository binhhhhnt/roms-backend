package com.roms.service.impl;

import com.roms.dto.request.CreateIngredientRequest;
import com.roms.dto.response.IngredientResponse;
import com.roms.entity.Ingredient;
import com.roms.enums.IngredientType;
import com.roms.exception.BusinessRuleException;
import com.roms.mapper.IngredientMapper;
import com.roms.repository.IngredientRepository;
import com.roms.repository.RecipeItemRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IngredientServiceImportGuardTest {

    @Mock
    private IngredientRepository ingredientRepository;

    @Mock
    private RecipeItemRepository recipeItemRepository;

    @Spy
    private IngredientMapper ingredientMapper = new IngredientMapper();

    @InjectMocks
    private IngredientServiceImpl ingredientService;

    @Test
    void importIngredients_rawOnly_succeeds() {
        when(ingredientRepository.findExistingNamesIgnoreCase(anySet())).thenReturn(List.of());
        when(ingredientRepository.saveAllAndFlush(anyList())).thenAnswer(inv -> {
            List<Ingredient> list = inv.getArgument(0);
            list.get(0).setId(1L);
            return list;
        });

        CreateIngredientRequest req = CreateIngredientRequest.builder()
                .name("Gạo ST25")
                .unit("kg")
                .minimumStock(new BigDecimal("5.000"))
                .build();

        List<IngredientResponse> result = ingredientService.importIngredients(List.of(req));

        assertEquals(1, result.size());
        assertEquals(IngredientType.RAW, result.get(0).getIngredientType());
    }

    @Test
    void importIngredients_withPreparationType_throwsException() {
        CreateIngredientRequest req = CreateIngredientRequest.builder()
                .name("Cơm trắng")
                .unit("suất")
                .ingredientType(IngredientType.PREPARATION)
                .expectedYield(new BigDecimal("30"))
                .build();

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> ingredientService.importIngredients(List.of(req)));
        assertEquals("PREPARATION_EXCEL_IMPORT_NOT_SUPPORTED", ex.getCode());
        verify(ingredientRepository, never()).saveAllAndFlush(anyList());
    }

    @Test
    void importIngredients_withExpectedYieldOnly_throwsException() {
        CreateIngredientRequest req = CreateIngredientRequest.builder()
                .name("Cơm trắng")
                .unit("suất")
                .expectedYield(new BigDecimal("30"))
                .build();

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> ingredientService.importIngredients(List.of(req)));
        assertEquals("PREPARATION_EXCEL_IMPORT_NOT_SUPPORTED", ex.getCode());
        verify(ingredientRepository, never()).saveAllAndFlush(anyList());
    }
}
