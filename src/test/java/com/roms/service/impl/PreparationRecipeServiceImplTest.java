package com.roms.service.impl;

import com.roms.dto.request.PreparationRecipeItemRequest;
import com.roms.dto.request.UpdatePreparationRecipeRequest;
import com.roms.dto.response.PreparationRecipeResponse;
import com.roms.entity.Ingredient;
import com.roms.entity.PreparationRecipeItem;
import com.roms.enums.IngredientType;
import com.roms.exception.BusinessRuleException;
import com.roms.repository.IngredientRepository;
import com.roms.repository.PreparationRecipeItemRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PreparationRecipeServiceImplTest {

    @Mock
    private IngredientRepository ingredientRepository;

    @Mock
    private PreparationRecipeItemRepository preparationRecipeItemRepository;

    @InjectMocks
    private PreparationRecipeServiceImpl service;

    @Test
    void replaceRecipe_happyPath_savesAndReturnsResponse() {
        Ingredient prep = Ingredient.builder()
                .id(10L).name("Cơm trắng").unit("suất")
                .ingredientType(IngredientType.PREPARATION)
                .expectedYield(new BigDecimal("30.000"))
                .isActive(true)
                .build();
        Ingredient rice = Ingredient.builder()
                .id(1L).name("Gạo ST25").unit("kg")
                .ingredientType(IngredientType.RAW)
                .isActive(true)
                .build();

        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(prep));
        when(ingredientRepository.findAllById(any())).thenReturn(List.of(rice));
        when(preparationRecipeItemRepository.saveAll(any())).thenAnswer(inv -> {
            List<PreparationRecipeItem> items = inv.getArgument(0);
            items.get(0).setId(100L);
            return items;
        });

        var request = UpdatePreparationRecipeRequest.builder()
                .items(List.of(PreparationRecipeItemRequest.builder()
                        .inputIngredientId(1L)
                        .quantityRequired(new BigDecimal("5.000"))
                        .build()))
                .build();

        PreparationRecipeResponse response = service.replaceRecipe(10L, request);

        assertEquals(10L, response.getPreparationId());
        assertEquals(1, response.getItems().size());
        assertEquals(1L, response.getItems().get(0).getInputIngredientId());
        assertEquals(new BigDecimal("5.000"), response.getItems().get(0).getQuantityRequired());
        verify(preparationRecipeItemRepository).deleteByPreparationId(10L);
        verify(preparationRecipeItemRepository).flush();
    }

    @Test
    void replaceRecipe_selfReference_throwsCyclicError() {
        Ingredient prep = Ingredient.builder()
                .id(10L).name("Cơm trắng").unit("suất")
                .ingredientType(IngredientType.PREPARATION)
                .isActive(true)
                .build();
        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(prep));

        var request = UpdatePreparationRecipeRequest.builder()
                .items(List.of(PreparationRecipeItemRequest.builder()
                        .inputIngredientId(10L)
                        .quantityRequired(BigDecimal.ONE)
                        .build()))
                .build();

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.replaceRecipe(10L, request));
        assertEquals("CYCLIC_PREPARATION_RECIPE", ex.getCode());
    }

    @Test
    void replaceRecipe_indirectCycle_throwsCyclicError() {
        Ingredient prepA = Ingredient.builder()
                .id(10L).name("Nước sốt A").unit("lít")
                .ingredientType(IngredientType.PREPARATION).isActive(true).build();
        Ingredient prepB = Ingredient.builder()
                .id(20L).name("Nước dùng B").unit("lít")
                .ingredientType(IngredientType.PREPARATION).isActive(true).build();

        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(prepA));
        when(ingredientRepository.findAllById(any())).thenReturn(List.of(prepB));
        // Existing edge: prepB (20) -> prepA (10)
        when(preparationRecipeItemRepository.findAllPreparationEdges())
                .thenReturn(List.<Object[]>of(new Object[]{20L, 10L}));

        var request = UpdatePreparationRecipeRequest.builder()
                .items(List.of(PreparationRecipeItemRequest.builder()
                        .inputIngredientId(20L)
                        .quantityRequired(new BigDecimal("2.000"))
                        .build()))
                .build();

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.replaceRecipe(10L, request));
        assertEquals("CYCLIC_PREPARATION_RECIPE", ex.getCode());
        verify(preparationRecipeItemRepository, never()).saveAll(any());
    }

    @Test
    void replaceRecipe_targetIsRaw_throwsNotAPreparation() {
        Ingredient raw = Ingredient.builder()
                .id(1L).name("Gạo").unit("kg")
                .ingredientType(IngredientType.RAW).isActive(true).build();
        when(ingredientRepository.findById(1L)).thenReturn(Optional.of(raw));

        var request = UpdatePreparationRecipeRequest.builder()
                .items(List.of(PreparationRecipeItemRequest.builder()
                        .inputIngredientId(2L)
                        .quantityRequired(BigDecimal.ONE)
                        .build()))
                .build();

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.replaceRecipe(1L, request));
        assertEquals("NOT_A_PREPARATION", ex.getCode());
    }
}
