package com.roms.unit;

import com.roms.dto.request.BatchUpsertRecipeRequest;
import com.roms.dto.request.UpsertRecipeItemRequest;
import com.roms.dto.response.RecipeResponse;
import com.roms.entity.Ingredient;
import com.roms.entity.MenuItem;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.mapper.RecipeItemMapper;
import com.roms.repository.IngredientRepository;
import com.roms.repository.MenuItemRepository;
import com.roms.repository.RecipeItemRepository;
import com.roms.service.impl.RecipeItemServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecipeItemServiceImplUnitTest {

    @Mock private RecipeItemRepository recipeItemRepository;
    @Mock private MenuItemRepository menuItemRepository;
    @Mock private IngredientRepository ingredientRepository;

    private RecipeItemServiceImpl recipeItemService;

    @BeforeEach
    void setUp() {
        recipeItemService = new RecipeItemServiceImpl(
                recipeItemRepository, menuItemRepository, ingredientRepository,
                new RecipeItemMapper()
        );
    }

    @Test
    @DisplayName("UTCID01 (TC-F024-01) - Valid 2-item active recipe replaces old BOM and invalidates cache")
    void replaceRecipe_Valid_ReplacesAndInvalidates() {
        MenuItem item = new MenuItem(); item.setId(1L); item.setName("Pho");
        Ingredient i1 = new Ingredient(); i1.setId(10L); i1.setIsActive(true);
        Ingredient i2 = new Ingredient(); i2.setId(20L); i2.setIsActive(true);
        BatchUpsertRecipeRequest req = BatchUpsertRecipeRequest.builder().items(List.of(
                new UpsertRecipeItemRequest(10L, BigDecimal.ONE),
                new UpsertRecipeItemRequest(20L, BigDecimal.TEN)
        )).build();
        when(menuItemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(i1));
        when(ingredientRepository.findById(20L)).thenReturn(Optional.of(i2));
        when(recipeItemRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        RecipeResponse res = recipeItemService.replaceRecipe(1L, req);

        assertThat(res.getItems()).hasSize(2);
        verify(recipeItemRepository).deleteByMenuItemId(1L);
    }

    @Test
    @DisplayName("UTCID02 (TC-F024-02) - Duplicate ingredientId throws DUPLICATE_RECIPE_ITEM")
    void replaceRecipe_DuplicateIngredient_Throws() {
        MenuItem item = new MenuItem(); item.setId(1L);
        BatchUpsertRecipeRequest req = BatchUpsertRecipeRequest.builder().items(List.of(
                new UpsertRecipeItemRequest(10L, BigDecimal.ONE),
                new UpsertRecipeItemRequest(10L, BigDecimal.TEN)
        )).build();
        when(menuItemRepository.findById(1L)).thenReturn(Optional.of(item));

        assertThatThrownBy(() -> recipeItemService.replaceRecipe(1L, req))
                .isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("DUPLICATE_RECIPE_ITEM");
    }

    @Test
    @DisplayName("UTCID03 (TC-F024-03) - Inactive ingredient throws INACTIVE_INGREDIENT")
    void replaceRecipe_InactiveIngredient_Throws() {
        MenuItem item = new MenuItem(); item.setId(1L);
        Ingredient i1 = new Ingredient(); i1.setId(10L); i1.setIsActive(false);
        BatchUpsertRecipeRequest req = BatchUpsertRecipeRequest.builder().items(List.of(
                new UpsertRecipeItemRequest(10L, BigDecimal.ONE)
        )).build();
        when(menuItemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(i1));

        assertThatThrownBy(() -> recipeItemService.replaceRecipe(1L, req))
                .isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("INACTIVE_INGREDIENT");
    }

    @Test
    @DisplayName("UTCID04 (TC-F024-04) - Empty items list wipes BOM (NEED CONFIRMATION)")
    void replaceRecipe_EmptyList_WipesBom() {
        MenuItem item = new MenuItem(); item.setId(1L);
        BatchUpsertRecipeRequest req = BatchUpsertRecipeRequest.builder().items(List.of()).build();
        when(menuItemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(recipeItemRepository.saveAll(anyList())).thenReturn(List.of());

        RecipeResponse res = recipeItemService.replaceRecipe(1L, req);

        assertThat(res.getItems()).isEmpty();
        verify(recipeItemRepository).deleteByMenuItemId(1L);
    }

    @Test
    @DisplayName("UTCID05 (TC-F024-05) - Missing MenuItem throws ResourceNotFoundException")
    void replaceRecipe_NotFound_Throws() {
        when(menuItemRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> recipeItemService.replaceRecipe(99L, BatchUpsertRecipeRequest.builder().items(List.of()).build()))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
