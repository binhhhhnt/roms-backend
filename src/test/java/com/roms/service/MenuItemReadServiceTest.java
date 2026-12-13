package com.roms.service;

import com.roms.entity.*;
import com.roms.enums.*;
import com.roms.dto.response.MenuItemSellabilityResponse;
import com.roms.exception.*;
import com.roms.mapper.*;
import com.roms.repository.*;
import com.roms.security.UserPrincipal;
import com.roms.service.impl.*;
import org.junit.jupiter.api.*;
import org.springframework.data.domain.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class MenuItemReadServiceTest {
    private MenuItemRepository menus;
    private MenuItemImageRepository images;
    private RecipeItemRepository recipes;
    private MenuAvailabilityService availability;
    private MenuItemService service;
    private final Pageable page = PageRequest.of(0, 20, Sort.by("name").and(Sort.by("id")));
    @BeforeEach void setUp() {
        menus = mock(MenuItemRepository.class); images = mock(MenuItemImageRepository.class);
        recipes = mock(RecipeItemRepository.class);
        when(recipes.existsByMenuItemId(anyLong())).thenReturn(true);
        availability = mock(MenuAvailabilityService.class);
        service = new MenuItemServiceImpl(menus, mock(CategoryRepository.class), new MenuItemMapper(),
                mock(MenuContextInvalidator.class), images, new MenuItemImageMapper(), new CategoryMapper(), availability, mock(TaxCategoryRepository.class), recipes);
        authenticate(UserRole.TABLE_ACCOUNT);
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    private void authenticate(UserRole role) {
        var user = UserPrincipal.builder().id(1L).username("reader").role(role).active(true).tableId(1L).build();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }
    private MenuItem item(Long id, boolean activeCategory, MenuItemStatus status) {
        return MenuItem.builder().id(id).category(Category.builder().id(3L).name("Main").isActive(activeCategory).displayOrder(1).build())
                .name("Soup").price(new BigDecimal("50000.00")).isFeatured(true).status(status).build();
    }
    private MenuItemSellabilityResponse sellability(boolean sellable, int quantity) {
        return MenuItemSellabilityResponse.builder().menuItemId(8L).sellable(sellable).requestedQuantity(quantity)
                .reason(sellable ? null : "Insufficient stock").maxPossibleQuantity(sellable ? 10 : 0).build();
    }
    @Test void tabletListUsesDatabaseVisibilityBeforePaginationAndBatchImages() {
        var item = item(8L, true, MenuItemStatus.AVAILABLE);
        var insertionOrder = PageRequest.of(0, 20, Sort.by("id"));
        when(menus.findCatalog(3L, EnumSet.of(MenuItemStatus.AVAILABLE, MenuItemStatus.TEMPORARILY_UNAVAILABLE), null, true, true, insertionOrder)).thenReturn(new PageImpl<>(List.of(item), insertionOrder, 1));
        var first = MenuItemImage.builder().id(11L).menuItem(item).displayOrder(0).imageUrl("https://example.com/1").build();
        var second = MenuItemImage.builder().id(12L).menuItem(item).displayOrder(1).imageUrl("https://example.com/2").build();
        when(images.findCatalogImages(List.of(8L))).thenReturn(List.of(first, second));
        when(availability.checkSellabilityBatch(List.of(item), 2)).thenReturn(Map.of(8L, sellability(false, 2)));
        var result = service.getMenuItems(3L, null, 2, PageRequest.of(0, 20));
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).singleElement().satisfies(response -> {
            assertThat(response.getCategory().getName()).isEqualTo("Main");
            assertThat(response.getImages()).extracting(value -> value.getId()).containsExactly(11L, 12L);
            assertThat(response.getAvailability().isSellable()).isFalse();
            assertThat(response.getAvailability().getRequestedQuantity()).isEqualTo(2);
            assertThat(response.getPrice()).isEqualByComparingTo("50000.00");
        });
        verify(images, times(1)).findCatalogImages(any());
    }
    @Test void ownerDefaultOrderPutsLaterItemsAfterExistingItemsAcrossPages() {
        authenticate(UserRole.OWNER);
        var expected = PageRequest.of(2, 20, Sort.by("id"));
        when(menus.findCatalog(null, EnumSet.allOf(MenuItemStatus.class), null, false, false, expected))
                .thenReturn(new PageImpl<>(List.of(), expected, 40));
        service.getMenuItems(null, null, 1, PageRequest.of(2, 20));
        verify(menus).findCatalog(null, EnumSet.allOf(MenuItemStatus.class), null, false, false, expected);
    }
    @Test void ownerAndInventoryKeepDiscontinuedAndInactiveCategoryAccess() {
        when(menus.findCatalogById(8L)).thenReturn(Optional.of(item(8L, false, MenuItemStatus.DISCONTINUED)));
        when(images.findCatalogImages(any())).thenReturn(List.of());
        when(availability.checkSellability(8L, 1)).thenReturn(sellability(false, 1));
        for (UserRole role : List.of(UserRole.OWNER, UserRole.INVENTORY_STAFF)) {
            authenticate(role);
            assertThat(service.getMenuItem(8L, 1).getStatus()).isEqualTo(MenuItemStatus.DISCONTINUED);
        }
    }
    @Test void tabletHiddenAndMissingItemsReturnSame404WithoutAvailabilityOrImageLookup() {
        when(menus.findCatalogById(8L)).thenReturn(Optional.of(item(8L, false, MenuItemStatus.AVAILABLE)));
        assertThatThrownBy(() -> service.getMenuItem(8L, 1)).isInstanceOf(ResourceNotFoundException.class).hasMessage("Menu item not found");
        when(menus.findCatalogById(8L)).thenReturn(Optional.of(item(8L, true, MenuItemStatus.DISCONTINUED)));
        assertThatThrownBy(() -> service.getMenuItem(8L, 1)).isInstanceOf(ResourceNotFoundException.class).hasMessage("Menu item not found");
        when(menus.findCatalogById(8L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getMenuItem(8L, 1)).isInstanceOf(ResourceNotFoundException.class).hasMessage("Menu item not found");
        verifyNoInteractions(images, availability);
    }
    @Test void staffSeeTemporaryUnavailableAndAvailabilityIsRecheckedEveryRead() {
        authenticate(UserRole.SERVICE_STAFF);
        when(menus.findCatalogById(8L)).thenReturn(Optional.of(item(8L, true, MenuItemStatus.TEMPORARILY_UNAVAILABLE)));
        when(images.findCatalogImages(any())).thenReturn(List.of());
        when(availability.checkSellability(8L, 1)).thenReturn(sellability(false, 1));
        assertThat(service.getMenuItem(8L, 1).getAvailability().isSellable()).isFalse();
        when(menus.findCatalogById(8L)).thenReturn(Optional.of(item(8L, true, MenuItemStatus.AVAILABLE)));
        when(availability.checkSellability(8L, 1)).thenReturn(sellability(true, 1));
        assertThat(service.getMenuItem(8L, 1).getAvailability().isSellable()).isTrue();
        verify(availability, times(2)).checkSellability(8L, 1);
    }
    @Test void staffListCapsSizeAndAppendsStableIdSort() {
        authenticate(UserRole.OWNER);
        var normalized = PageRequest.of(2, 100, Sort.by(Sort.Order.desc("price"), Sort.Order.asc("id")));
        when(menus.findCatalog(null, EnumSet.allOf(MenuItemStatus.class), null, false, false, normalized)).thenReturn(new PageImpl<>(List.of(), normalized, 0));
        var result = service.getMenuItems(null, null, 1, PageRequest.of(2, 500, Sort.by(Sort.Order.desc("price"))));
        assertThat(result.getSize()).isEqualTo(100);
        assertThat(result.getPage()).isEqualTo(2);
        verifyNoInteractions(images, availability);
    }
    @Test void anonymousAndInvalidInputsNeverQuery() {
        assertThatThrownBy(() -> service.getMenuItems(0L, null, 1, page)).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.getMenuItem(0L, 1)).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.getMenuItem(8L, 0)).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.getMenuItems(null, null, 1, PageRequest.of(0, 20, Sort.by("category.passwordHash"))))
                .isInstanceOf(ValidationException.class);
        SecurityContextHolder.clearContext();
        assertThatThrownBy(() -> service.getMenuItem(8L, 1)).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.getMenuItems(null, null, 1, page)).isInstanceOf(UnauthorizedException.class);
        verifyNoInteractions(menus, images, availability);
    }
    @Test void groupsImagesPerMenuAndUsesEmptyArrayForNoImages() {
        var first = item(8L, true, MenuItemStatus.AVAILABLE); var second = item(9L, true, MenuItemStatus.AVAILABLE);
        when(menus.findCatalog(null, EnumSet.of(MenuItemStatus.AVAILABLE, MenuItemStatus.TEMPORARILY_UNAVAILABLE), null, true, true, page)).thenReturn(new PageImpl<>(List.of(first, second), page, 2));
        when(images.findCatalogImages(List.of(8L, 9L))).thenReturn(List.of(MenuItemImage.builder().id(12L).menuItem(second).imageUrl("https://example.com/2").displayOrder(0).build()));
        when(availability.checkSellabilityBatch(List.of(first, second), 1))
                .thenReturn(Map.of(8L, sellability(true, 1), 9L, sellability(true, 1)));
        var result = service.getMenuItems(null, null, 1, page);
        assertThat(result.getContent().get(0).getImages()).isEmpty();
        assertThat(result.getContent().get(1).getImages()).singleElement().satisfies(image -> assertThat(image.getMenuItemId()).isEqualTo(9L));
    }

    @Test void integratesActualBe008LogicAndReflectsChangedIngredientStock() {
        var recipeRepository = mock(RecipeItemRepository.class);
        when(recipeRepository.existsByMenuItemId(anyLong())).thenReturn(true);
        var liveAvailability = new MenuAvailabilityServiceImpl(menus, recipeRepository, mock(MenuContextCacheService.class), mock(com.roms.websocket.StompEventPublisher.class));
        var liveService = new MenuItemServiceImpl(menus, mock(CategoryRepository.class), new MenuItemMapper(),
                mock(MenuContextInvalidator.class), images, new MenuItemImageMapper(), new CategoryMapper(), liveAvailability, mock(TaxCategoryRepository.class), recipeRepository);
        var menu = item(8L, true, MenuItemStatus.AVAILABLE);
        var ingredient = Ingredient.builder().id(5L).name("Ingredient").unit("kg").isActive(true).currentStock(new BigDecimal("10")).build();
        var recipe = RecipeItem.builder().menuItem(menu).ingredient(ingredient).quantityRequired(new BigDecimal("2")).build();
        when(menus.findCatalogById(8L)).thenReturn(Optional.of(menu));
        when(menus.findById(8L)).thenReturn(Optional.of(menu));
        when(images.findCatalogImages(List.of(8L))).thenReturn(List.of());
        when(recipeRepository.findByMenuItemIdWithIngredient(8L)).thenReturn(List.of(recipe));
        var firstRead = liveService.getMenuItem(8L, 3);
        assertThat(firstRead.getAvailability().isSellable()).isTrue();
        assertThat(firstRead.getAvailability().getMaxPossibleQuantity()).isEqualTo(5);
        ingredient.setCurrentStock(new BigDecimal("4"));
        var secondRead = liveService.getMenuItem(8L, 3);
        assertThat(secondRead.getAvailability().isSellable()).isFalse();
        assertThat(secondRead.getAvailability().getRequestedQuantity()).isEqualTo(3);
        assertThat(secondRead.getAvailability().getMaxPossibleQuantity()).isEqualTo(2);
        verify(recipeRepository, times(2)).findByMenuItemIdWithIngredient(8L);
    }

    @Test void everyRolePassesOnlyItsVisibleStatusesToDatabaseBeforePaging() {
        for (UserRole role : UserRole.values()) {
            authenticate(role);
            boolean requireBom = (role == UserRole.TABLE_ACCOUNT || role == UserRole.SERVICE_STAFF || role == UserRole.CASHIER_STAFF || role == UserRole.KITCHEN_STAFF);
            Set<MenuItemStatus> expected = switch (role) {
                case OWNER, INVENTORY_STAFF -> EnumSet.allOf(MenuItemStatus.class);
                case SERVICE_STAFF, CASHIER_STAFF, KITCHEN_STAFF, TABLE_ACCOUNT -> EnumSet.of(MenuItemStatus.AVAILABLE, MenuItemStatus.TEMPORARILY_UNAVAILABLE);
            };
            when(menus.findCatalog(3L, expected, null, role == UserRole.TABLE_ACCOUNT, requireBom, page))
                    .thenReturn(new PageImpl<>(List.of(), page, 0));
            service.getMenuItems(3L, null, 1, page);
            verify(menus).findCatalog(3L, expected, null, role == UserRole.TABLE_ACCOUNT, requireBom, page);
            clearInvocations(menus);
        }
        verifyNoInteractions(images, availability);
    }

    @Test void allowedExplicitStatusCombinesWithCategoryAndPagingForEveryRole() {
        var requestedPage = PageRequest.of(2, 5, Sort.by("name").and(Sort.by("id")));
        for (UserRole role : UserRole.values()) {
            authenticate(role);
            boolean requireBom = (role == UserRole.TABLE_ACCOUNT || role == UserRole.SERVICE_STAFF || role == UserRole.CASHIER_STAFF || role == UserRole.KITCHEN_STAFF);
            for (MenuItemStatus status : MenuItemStatus.values()) {
                boolean permitted = role == UserRole.OWNER || role == UserRole.INVENTORY_STAFF
                        || (status == MenuItemStatus.AVAILABLE)
                        || (status == MenuItemStatus.TEMPORARILY_UNAVAILABLE);
                if (!permitted) continue;
                when(menus.findCatalog(3L, EnumSet.of(status), null, role == UserRole.TABLE_ACCOUNT, requireBom, requestedPage))
                        .thenReturn(new PageImpl<>(List.of(), requestedPage, 0));
                service.getMenuItems(3L, status, 2, requestedPage);
                verify(menus).findCatalog(3L, EnumSet.of(status), null, role == UserRole.TABLE_ACCOUNT, requireBom, requestedPage);
                clearInvocations(menus);
            }
        }
    }

    @Test void explicitStatusCannotBypassRoleAndDoesNotQueryDatabase() {
        for (UserRole role : List.of(UserRole.SERVICE_STAFF, UserRole.KITCHEN_STAFF, UserRole.TABLE_ACCOUNT)) {
            authenticate(role);
            assertThatThrownBy(() -> service.getMenuItems(3L, MenuItemStatus.DISCONTINUED, 1, page))
                    .isInstanceOf(ForbiddenException.class);
        }
        verifyNoInteractions(menus, images, availability);
    }

    @Test void restrictedDetailsCannotBypassListVisibility() {
        for (UserRole role : List.of(UserRole.KITCHEN_STAFF, UserRole.SERVICE_STAFF, UserRole.TABLE_ACCOUNT)) {
            authenticate(role);
            when(menus.findCatalogById(8L)).thenReturn(Optional.of(item(8L, true, MenuItemStatus.DISCONTINUED)));
            assertThatThrownBy(() -> service.getMenuItem(8L, 1)).isInstanceOf(ResourceNotFoundException.class);
        }
        verifyNoInteractions(images, availability);
    }

    @Test void itemsWithoutBomAreBlockedForOrderRoles() {
        when(menus.findCatalogById(8L)).thenReturn(Optional.of(item(8L, true, MenuItemStatus.AVAILABLE)));
        when(recipes.existsByMenuItemId(8L)).thenReturn(false);
        for (UserRole role : List.of(UserRole.TABLE_ACCOUNT, UserRole.SERVICE_STAFF, UserRole.CASHIER_STAFF, UserRole.KITCHEN_STAFF)) {
            authenticate(role);
            assertThatThrownBy(() -> service.getMenuItem(8L, 1)).isInstanceOf(ResourceNotFoundException.class)
                    .hasMessage("Menu item not found");
        }
        // But OWNER can still see it
        authenticate(UserRole.OWNER);
        when(images.findCatalogImages(List.of(8L))).thenReturn(List.of());
        when(availability.checkSellability(8L, 1)).thenReturn(sellability(false, 1));
        assertThat(service.getMenuItem(8L, 1).getId()).isEqualTo(8L);
    }
}
