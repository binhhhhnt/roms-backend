package com.roms.unit;

import com.roms.dto.request.UpdateMenuStatusRequest;
import com.roms.dto.response.MenuItemSellabilityResponse;
import com.roms.dto.response.MenuItemStatusResponse;
import com.roms.entity.Ingredient;
import com.roms.entity.MenuItem;
import com.roms.entity.RecipeItem;
import com.roms.enums.MenuItemStatus;
import com.roms.enums.UserRole;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ForbiddenException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.repository.MenuItemRepository;
import com.roms.repository.RecipeItemRepository;
import com.roms.security.UserPrincipal;
import com.roms.service.MenuContextCacheService;
import com.roms.service.impl.MenuAvailabilityServiceImpl;
import com.roms.websocket.StompEventPublisher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MenuAvailabilityServiceImplUnitTest {

    @Mock private MenuItemRepository menuItemRepository;
    @Mock private RecipeItemRepository recipeItemRepository;
    @Mock private MenuContextCacheService menuContextCacheService;
    @Mock private StompEventPublisher stompEventPublisher;

    private MenuAvailabilityServiceImpl availabilityService;

    @BeforeEach
    void setUp() {
        availabilityService = new MenuAvailabilityServiceImpl(
                menuItemRepository, recipeItemRepository, menuContextCacheService, stompEventPublisher
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private void mockAuth(UserRole role) {
        UserPrincipal p = UserPrincipal.builder().id(1L).username("u1").role(role).active(true).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities())
        );
    }

    private MenuItem sampleItem(Long id, MenuItemStatus status) {
        MenuItem item = new MenuItem();
        item.setId(id); item.setName("Pho Bo"); item.setStatus(status); item.setIsDeleted(false);
        return item;
    }

    private RecipeItem recipe(Long ingId, String name, BigDecimal stock, BigDecimal req, boolean active) {
        Ingredient ing = new Ingredient();
        ing.setId(ingId); ing.setName(name); ing.setUnit("kg"); ing.setCurrentStock(stock); ing.setIsActive(active);
        RecipeItem ri = new RecipeItem();
        ri.setIngredient(ing); ri.setQuantityRequired(req);
        return ri;
    }

    @Test
    @DisplayName("UTCID01 (TC-F021-01) - OWNER sets AVAILABLE with valid BOM and stock")
    void updateMenuStatus_OwnerValid_UpdatesAndInvalidates() {
        mockAuth(UserRole.OWNER);
        MenuItem item = sampleItem(1L, MenuItemStatus.DISCONTINUED);
        when(menuItemRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(item));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L))
                .thenReturn(List.of(recipe(1L, "Beef", BigDecimal.TEN, BigDecimal.ONE, true)));
        when(menuItemRepository.save(any(MenuItem.class))).thenAnswer(inv -> inv.getArgument(0));

        MenuItemStatusResponse res = availabilityService.updateMenuStatus(1L, new UpdateMenuStatusRequest(MenuItemStatus.AVAILABLE));

        assertThat(res.getStatus()).isEqualTo(MenuItemStatus.AVAILABLE);
        verify(menuContextCacheService).invalidateMenuContext();
        verify(stompEventPublisher).publishAfterCommit(anyString(), any());
    }

    @Test
    @DisplayName("UTCID02 (TC-F021-02) - KITCHEN_STAFF setting DISCONTINUED throws ForbiddenException")
    void updateMenuStatus_KitchenDiscontinued_ThrowsForbidden() {
        mockAuth(UserRole.KITCHEN_STAFF);
        assertThatThrownBy(() -> availabilityService.updateMenuStatus(1L, new UpdateMenuStatusRequest(MenuItemStatus.DISCONTINUED)))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("UTCID03 (TC-F021-03) - Setting AVAILABLE with empty BOM throws NO_RECIPE")
    void updateMenuStatus_NoRecipe_Throws() {
        mockAuth(UserRole.OWNER);
        MenuItem item = sampleItem(1L, MenuItemStatus.DISCONTINUED);
        when(menuItemRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(item));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of());

        assertThatThrownBy(() -> availabilityService.updateMenuStatus(1L, new UpdateMenuStatusRequest(MenuItemStatus.AVAILABLE)))
                .isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("NO_RECIPE");
    }

    @Test
    @DisplayName("UTCID04 (TC-F021-04) - Boundary: 0.001 short throws INSUFFICIENT_STOCK")
    void updateMenuStatus_StockShort_Throws() {
        mockAuth(UserRole.OWNER);
        MenuItem item = sampleItem(1L, MenuItemStatus.TEMPORARILY_UNAVAILABLE);
        when(menuItemRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(item));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L))
                .thenReturn(List.of(recipe(1L, "Beef", new BigDecimal("0.999"), BigDecimal.ONE, true)));

        assertThatThrownBy(() -> availabilityService.updateMenuStatus(1L, new UpdateMenuStatusRequest(MenuItemStatus.AVAILABLE)))
                .isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("INSUFFICIENT_STOCK");
    }

    @Test
    @DisplayName("UTCID05 (TC-F021-05) - Inactive TX synchronization calls invalidateMenuContext immediately")
    void updateMenuStatus_NoTxSync_InvalidatesDirectly() {
        mockAuth(UserRole.OWNER);
        MenuItem item = sampleItem(1L, MenuItemStatus.AVAILABLE);
        when(menuItemRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(item));
        when(menuItemRepository.save(any(MenuItem.class))).thenAnswer(inv -> inv.getArgument(0));

        availabilityService.updateMenuStatus(1L, new UpdateMenuStatusRequest(MenuItemStatus.TEMPORARILY_UNAVAILABLE));

        verify(menuContextCacheService).invalidateMenuContext();
    }

    @Test
    @DisplayName("UTCID01 (TC-F022-01) - AVAILABLE item with 2 stocked ingredients computes min maxPossibleQuantity")
    void checkSellability_Valid_ComputesMaxPossible() {
        MenuItem item = sampleItem(1L, MenuItemStatus.AVAILABLE);
        when(menuItemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of(
                recipe(1L, "Beef", BigDecimal.TEN, BigDecimal.valueOf(2), true),
                recipe(2L, "Noodle", BigDecimal.valueOf(9), BigDecimal.valueOf(3), true)
        ));

        MenuItemSellabilityResponse res = availabilityService.checkSellability(1L, 2);

        assertThat(res.isSellable()).isTrue();
        assertThat(res.getMaxPossibleQuantity()).isEqualTo(3);
    }

    @Test
    @DisplayName("UTCID02 (TC-F022-02) - Requested quantity exceeds maxPossible returns sellable=false with shortage")
    void checkSellability_InsufficientForQty_ReturnsFalse() {
        MenuItem item = sampleItem(1L, MenuItemStatus.AVAILABLE);
        when(menuItemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of(
                recipe(1L, "Beef", BigDecimal.valueOf(2), BigDecimal.valueOf(2), true)
        ));

        MenuItemSellabilityResponse res = availabilityService.checkSellability(1L, 3);

        assertThat(res.isSellable()).isFalse();
        assertThat(res.getMaxPossibleQuantity()).isEqualTo(1);
    }

    @Test
    @DisplayName("UTCID03 (TC-F022-03) - Missing menu item throws ResourceNotFoundException")
    void checkSellability_NotFound_Throws() {
        when(menuItemRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> availabilityService.checkSellability(99L, 1)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F022-04) - Boundary: quantity=0 normalized to 1")
    void checkSellability_NonPositiveQty_NormalizesTo1() {
        MenuItem item = sampleItem(1L, MenuItemStatus.AVAILABLE);
        when(menuItemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of());

        MenuItemSellabilityResponse res = availabilityService.checkSellability(1L, 0);
        assertThat(res.getRequestedQuantity()).isEqualTo(1);
    }

    @Test
    @DisplayName("UTCID05 (TC-F022-05) - Inactive ingredient yields sellable=false and maxPossible=0")
    void checkSellability_InactiveIngredient_Returns0() {
        MenuItem item = sampleItem(1L, MenuItemStatus.AVAILABLE);
        when(menuItemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of(
                recipe(1L, "Beef", BigDecimal.valueOf(100), BigDecimal.ONE, false)
        ));

        MenuItemSellabilityResponse res = availabilityService.checkSellability(1L, 1);

        assertThat(res.isSellable()).isFalse();
        assertThat(res.getMaxPossibleQuantity()).isZero();
    }

    @Test
    @DisplayName("UTCID06 (TC-F022-06) - Recipe with quantityRequired <= 0 yields maxPossible=0 (NEED CONFIRMATION)")
    void checkSellability_ZeroQtyRequired_YieldsMax0() {
        MenuItem item = sampleItem(1L, MenuItemStatus.AVAILABLE);
        when(menuItemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of(
                recipe(1L, "Spice", BigDecimal.TEN, BigDecimal.ZERO, true)
        ));

        MenuItemSellabilityResponse res = availabilityService.checkSellability(1L, 1);
        assertThat(res.getMaxPossibleQuantity()).isZero();
    }

    @Test
    @DisplayName("UTCID01 (TC-F023-01) - Auto-pauses only insufficient AVAILABLE items and notifies")
    void autoPause_MixedStock_PausesOnlyInsufficient() {
        MenuItem item1 = sampleItem(1L, MenuItemStatus.AVAILABLE);
        MenuItem item2 = sampleItem(2L, MenuItemStatus.AVAILABLE);
        when(recipeItemRepository.findMenuItemIdsByIngredientIdInAndMenuItemStatus(List.of(10L), MenuItemStatus.AVAILABLE))
                .thenReturn(List.of(1L, 2L));
        when(menuItemRepository.findById(1L)).thenReturn(Optional.of(item1));
        when(menuItemRepository.findById(2L)).thenReturn(Optional.of(item2));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of(
                recipe(10L, "Beef", BigDecimal.ZERO, BigDecimal.ONE, true)));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(2L)).thenReturn(List.of(
                recipe(10L, "Beef", BigDecimal.TEN, BigDecimal.ONE, true)));
        lenient().when(menuItemRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(item1));

        availabilityService.autoPauseMenuItemsWithInsufficientStock(List.of(10L));

        assertThat(item1.getStatus()).isEqualTo(MenuItemStatus.TEMPORARILY_UNAVAILABLE);
        assertThat(item2.getStatus()).isEqualTo(MenuItemStatus.AVAILABLE);
        verify(stompEventPublisher).publishAfterCommit(anyString(), any());
    }

    @Test
    @DisplayName("UTCID02 (TC-F023-02) - All affected items still sufficient skips save, cache, and STOMP")
    void autoPause_AllSufficient_NoSideEffects() {
        MenuItem item1 = sampleItem(1L, MenuItemStatus.AVAILABLE);
        when(recipeItemRepository.findMenuItemIdsByIngredientIdInAndMenuItemStatus(List.of(10L), MenuItemStatus.AVAILABLE))
                .thenReturn(List.of(1L));
        when(menuItemRepository.findById(1L)).thenReturn(Optional.of(item1));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of(
                recipe(10L, "Beef", BigDecimal.TEN, BigDecimal.ONE, true)));

        availabilityService.autoPauseMenuItemsWithInsufficientStock(List.of(10L));

        verify(menuItemRepository, never()).save(any());
        verifyNoInteractions(menuContextCacheService, stompEventPublisher);
    }

    @Test
    @DisplayName("UTCID03 (TC-F023-03) - Empty ingredientIds returns immediately")
    void autoPause_EmptyIds_NoOp() {
        availabilityService.autoPauseMenuItemsWithInsufficientStock(List.of());
        verifyNoInteractions(recipeItemRepository, menuItemRepository);
    }
}
