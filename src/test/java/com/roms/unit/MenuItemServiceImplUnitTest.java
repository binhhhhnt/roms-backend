package com.roms.unit;

import com.roms.common.PageResponse;
import com.roms.dto.request.MenuItemWriteRequest;
import com.roms.dto.response.MenuItemReadResponse;
import com.roms.dto.response.MenuItemResponse;
import com.roms.dto.response.MenuItemSellabilityResponse;
import com.roms.entity.Category;
import com.roms.entity.MenuItem;
import com.roms.entity.TaxCategory;
import com.roms.enums.MenuItemStatus;
import com.roms.enums.UserRole;
import com.roms.exception.ForbiddenException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.exception.ValidationException;
import com.roms.mapper.CategoryMapper;
import com.roms.mapper.MenuItemImageMapper;
import com.roms.mapper.MenuItemMapper;
import com.roms.repository.CategoryRepository;
import com.roms.repository.MenuItemImageRepository;
import com.roms.repository.MenuItemRepository;
import com.roms.repository.RecipeItemRepository;
import com.roms.repository.TaxCategoryRepository;
import com.roms.security.UserPrincipal;
import com.roms.service.MenuAvailabilityService;
import com.roms.service.impl.MenuContextInvalidator;
import com.roms.service.impl.MenuItemServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MenuItemServiceImplUnitTest {

    @Mock private MenuItemRepository menuItemRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private MenuContextInvalidator menuContextInvalidator;
    @Mock private MenuItemImageRepository menuItemImageRepository;
    @Mock private MenuAvailabilityService menuAvailabilityService;
    @Mock private TaxCategoryRepository taxCategoryRepository;
    @Mock private RecipeItemRepository recipeItemRepository;

    private MenuItemServiceImpl menuItemService;

    @BeforeEach
    void setUp() {
        menuItemService = new MenuItemServiceImpl(
                menuItemRepository, categoryRepository, new MenuItemMapper(), menuContextInvalidator,
                menuItemImageRepository, new MenuItemImageMapper(), new CategoryMapper(),
                menuAvailabilityService, taxCategoryRepository, recipeItemRepository
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void mockAuth(UserRole role) {
        UserPrincipal p = UserPrincipal.builder()
                .id(1L).username("u1").role(role).active(true).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities())
        );
    }

    private MenuItem sampleItem(Long id, MenuItemStatus status) {
        Category c = new Category(); c.setId(10L); c.setName("Main");
        MenuItem item = new MenuItem();
        item.setId(id); item.setName("Pho Bo"); item.setPrice(BigDecimal.valueOf(50000));
        item.setStatus(status); item.setCategory(c); item.setIsDeleted(false);
        return item;
    }

    @Test
    @DisplayName("UTCID01 (TC-F020-01) - OWNER lists all items with forOrder=false")
    void getMenuItems_Owner_QueriesAllStatuses() {
        mockAuth(UserRole.OWNER);
        MenuItem item = sampleItem(1L, MenuItemStatus.AVAILABLE);
        when(menuItemRepository.findCatalog(isNull(), anySet(), isNull(), eq(false), eq(false), any()))
                .thenReturn(new PageImpl<>(List.of(item)));
        when(menuItemImageRepository.findCatalogImages(List.of(1L))).thenReturn(List.of());
        when(menuAvailabilityService.checkSellability(1L, 1)).thenReturn(
                MenuItemSellabilityResponse.builder().sellable(true).maxPossibleQuantity(5).build());

        PageResponse<MenuItemReadResponse> res = menuItemService.getMenuItems(null, null, 1, false, PageRequest.of(0, 20));

        assertThat(res.getContent()).hasSize(1);
        assertThat(res.getContent().get(0).getAvailability().isSellable()).isTrue();
    }

    @Test
    @DisplayName("UTCID02 (TC-F020-02) - TABLE_ACCOUNT enforces activeCategoryOnly=true and requireBom=true")
    void getMenuItems_TableAccount_RestrictsCatalog() {
        mockAuth(UserRole.TABLE_ACCOUNT);
        when(menuItemRepository.findCatalog(isNull(),
                eq(Set.of(MenuItemStatus.AVAILABLE, MenuItemStatus.TEMPORARILY_UNAVAILABLE)),
                isNull(), eq(true), eq(true), any())).thenReturn(Page.empty());

        PageResponse<MenuItemReadResponse> res = menuItemService.getMenuItems(null, null, 1, false, PageRequest.of(0, 20));

        assertThat(res.getContent()).isEmpty();
    }

    @Test
    @DisplayName("UTCID03 (TC-F020-03) - Non-owner requesting DISCONTINUED status throws ForbiddenException")
    void getMenuItems_StaffRequestsDiscontinued_ThrowsForbidden() {
        mockAuth(UserRole.SERVICE_STAFF);
        assertThatThrownBy(() -> menuItemService.getMenuItems(null, MenuItemStatus.DISCONTINUED, 1, false, PageRequest.of(0, 20)))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F020-04) - Boundary: quantity=0 throws ValidationException; pageSize=101 clamped to 100")
    void getMenuItems_Boundaries_ValidateAndClamp() {
        mockAuth(UserRole.OWNER);
        assertThatThrownBy(() -> menuItemService.getMenuItems(null, null, 0, false, PageRequest.of(0, 20)))
                .isInstanceOf(ValidationException.class);

        when(menuItemRepository.findCatalog(isNull(), anySet(), isNull(), eq(false), eq(false), any())).thenReturn(Page.empty());
        menuItemService.getMenuItems(null, null, 1, false, PageRequest.of(0, 101));
        verify(menuItemRepository).findCatalog(isNull(), anySet(), isNull(), eq(false), eq(false),
                argThat(p -> p.getPageSize() == 100));
    }

    @Test
    @DisplayName("UTCID05 (TC-F020-05) - Empty page skips batch image query")
    void getMenuItems_EmptyPage_SkipsImageQuery() {
        mockAuth(UserRole.OWNER);
        when(menuItemRepository.findCatalog(any(), anySet(), isNull(), anyBoolean(), anyBoolean(), any())).thenReturn(Page.empty());

        menuItemService.getMenuItems(null, null, 1, false, PageRequest.of(0, 20));

        verifyNoInteractions(menuItemImageRepository);
    }

    @Test
    @DisplayName("UTCID01 (TC-F047-01) - OWNER creates MenuItem with explicit taxCategoryId and status DISCONTINUED")
    void createMenuItem_OwnerExplicitTax_SavesDiscontinued() {
        mockAuth(UserRole.OWNER);
        Category cat = new Category(); cat.setId(10L);
        TaxCategory tax = new TaxCategory(); tax.setId(2L); tax.setRate(BigDecimal.TEN);
        MenuItemWriteRequest req = new MenuItemWriteRequest();
        req.setCategoryId(10L); req.setTaxCategoryId(2L); req.setName("Bun Bo"); req.setPrice(BigDecimal.valueOf(45000));

        when(categoryRepository.findByIdAndIsDeletedFalse(10L)).thenReturn(Optional.of(cat));
        when(taxCategoryRepository.findById(2L)).thenReturn(Optional.of(tax));
        when(menuItemRepository.save(any(MenuItem.class))).thenAnswer(inv -> inv.getArgument(0));

        MenuItemResponse res = menuItemService.createMenuItem(req);

        assertThat(res.getStatus()).isEqualTo(MenuItemStatus.DISCONTINUED);
        assertThat(res.getTaxCategoryId()).isEqualTo(2L);
        verify(menuContextInvalidator).afterCommit();
    }

    @Test
    @DisplayName("UTCID02 (TC-F047-02) - Omitted taxCategoryId falls back to 8.00 rate")
    void createMenuItem_NullTax_FallsBackTo8() {
        mockAuth(UserRole.OWNER);
        Category cat = new Category(); cat.setId(10L);
        TaxCategory tax8 = new TaxCategory(); tax8.setId(1L); tax8.setRate(new BigDecimal("8.00"));
        MenuItemWriteRequest req = new MenuItemWriteRequest();
        req.setCategoryId(10L); req.setName("Com Tam"); req.setPrice(BigDecimal.valueOf(40000));

        when(categoryRepository.findByIdAndIsDeletedFalse(10L)).thenReturn(Optional.of(cat));
        when(taxCategoryRepository.findByRate(any(BigDecimal.class))).thenReturn(Optional.of(tax8));
        when(menuItemRepository.save(any(MenuItem.class))).thenAnswer(inv -> inv.getArgument(0));

        MenuItemResponse res = menuItemService.createMenuItem(req);

        assertThat(res.getTaxRate()).isEqualByComparingTo("8.00");
    }

    @Test
    @DisplayName("UTCID03 (TC-F047-03) - Non-owner calling createMenuItem throws ForbiddenException")
    void createMenuItem_NonOwner_ThrowsForbidden() {
        mockAuth(UserRole.SERVICE_STAFF);
        assertThatThrownBy(() -> menuItemService.createMenuItem(new MenuItemWriteRequest()))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F047-04) - Missing category throws ResourceNotFoundException")
    void createMenuItem_MissingCategory_ThrowsNotFound() {
        mockAuth(UserRole.OWNER);
        MenuItemWriteRequest req = new MenuItemWriteRequest(); req.setCategoryId(99L);
        when(categoryRepository.findByIdAndIsDeletedFalse(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> menuItemService.createMenuItem(req)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("UTCID05 (TC-F047-05) - Null taxCategoryId and no 8.00 rate in DB saves with null taxCategory")
    void createMenuItem_No8RateInDb_SavesNullTax() {
        mockAuth(UserRole.OWNER);
        Category cat = new Category(); cat.setId(10L);
        MenuItemWriteRequest req = new MenuItemWriteRequest();
        req.setCategoryId(10L); req.setName("Tra Da"); req.setPrice(BigDecimal.valueOf(5000));

        when(categoryRepository.findByIdAndIsDeletedFalse(10L)).thenReturn(Optional.of(cat));
        when(taxCategoryRepository.findByRate(any(BigDecimal.class))).thenReturn(Optional.empty());
        when(menuItemRepository.save(any(MenuItem.class))).thenAnswer(inv -> inv.getArgument(0));

        MenuItemResponse res = menuItemService.createMenuItem(req);

        assertThat(res.getTaxCategoryId()).isNull();
    }

    @Test
    @DisplayName("UTCID01 (TC-F048-01) - Update item with null taxCategoryId preserves existing tax")
    void updateMenuItem_NullTax_PreservesExisting() {
        mockAuth(UserRole.OWNER);
        TaxCategory existingTax = new TaxCategory(); existingTax.setId(5L); existingTax.setRate(BigDecimal.TEN);
        MenuItem item = sampleItem(1L, MenuItemStatus.AVAILABLE); item.setTaxCategory(existingTax);
        Category cat = new Category(); cat.setId(10L);
        MenuItemWriteRequest req = new MenuItemWriteRequest();
        req.setCategoryId(10L); req.setName("Pho Updated"); req.setPrice(BigDecimal.valueOf(55000));

        when(menuItemRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(item));
        when(categoryRepository.findByIdAndIsDeletedFalse(10L)).thenReturn(Optional.of(cat));
        when(menuItemRepository.save(any(MenuItem.class))).thenAnswer(inv -> inv.getArgument(0));

        MenuItemResponse res = menuItemService.updateMenuItem(1L, req);

        assertThat(res.getTaxCategoryId()).isEqualTo(5L);
        verify(taxCategoryRepository, never()).findByRate(any());
        verify(menuContextInvalidator).afterCommit();
    }

    @Test
    @DisplayName("UTCID02 (TC-F048-02) - Update item with explicit taxCategoryId switches tax")
    void updateMenuItem_ExplicitTax_SwitchesTax() {
        mockAuth(UserRole.OWNER);
        MenuItem item = sampleItem(1L, MenuItemStatus.AVAILABLE);
        Category cat = new Category(); cat.setId(10L);
        TaxCategory newTax = new TaxCategory(); newTax.setId(3L); newTax.setRate(BigDecimal.valueOf(8));
        MenuItemWriteRequest req = new MenuItemWriteRequest();
        req.setCategoryId(10L); req.setTaxCategoryId(3L); req.setName("Pho"); req.setPrice(BigDecimal.valueOf(50000));

        when(menuItemRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(item));
        when(categoryRepository.findByIdAndIsDeletedFalse(10L)).thenReturn(Optional.of(cat));
        when(taxCategoryRepository.findById(3L)).thenReturn(Optional.of(newTax));
        when(menuItemRepository.save(any(MenuItem.class))).thenAnswer(inv -> inv.getArgument(0));

        MenuItemResponse res = menuItemService.updateMenuItem(1L, req);

        assertThat(res.getTaxCategoryId()).isEqualTo(3L);
    }

    @Test
    @DisplayName("UTCID03 (TC-F048-03) - Invalid id <= 0 throws ValidationException")
    void updateMenuItem_InvalidId_Throws() {
        mockAuth(UserRole.OWNER);
        assertThatThrownBy(() -> menuItemService.updateMenuItem(0L, new MenuItemWriteRequest()))
                .isInstanceOf(ValidationException.class);
    }

    private jakarta.validation.Validator dtoValidator() {
        return jakarta.validation.Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("UTCID06 (TC-F047-06) - MenuItemWriteRequest missing required fields fail @NotNull/@NotBlank")
    void createMenuItem_MissingRequiredDtoFields_Violations() {
        assertThat(dtoValidator().validate(new MenuItemWriteRequest()))
                .extracting(cv -> cv.getPropertyPath().toString())
                .contains("categoryId", "name", "price", "isFeatured");
    }

    @Test
    @DisplayName("UTCID07 (TC-F047-07) - MenuItemWriteRequest name max (255) passes and max+1 (256) fails")
    void createMenuItem_NameMaxBoundary() {
        var v = dtoValidator();
        MenuItemWriteRequest r = new MenuItemWriteRequest();
        r.setCategoryId(1L); r.setName("M".repeat(255)); r.setPrice(new BigDecimal("50000.00")); r.setIsFeatured(false);
        assertThat(v.validate(r)).isEmpty();
        r.setName("M".repeat(256));
        assertThat(v.validate(r)).hasSize(1);
    }

    @Test
    @DisplayName("UTCID08 (TC-F047-08) - MenuItemWriteRequest price min (0.00) passes and min-1 (-0.01) fails")
    void createMenuItem_PriceMinBoundary() {
        var v = dtoValidator();
        MenuItemWriteRequest r = new MenuItemWriteRequest();
        r.setCategoryId(1L); r.setName("Pho"); r.setPrice(new BigDecimal("0.00")); r.setIsFeatured(false);
        assertThat(v.validate(r)).isEmpty();
        r.setPrice(new BigDecimal("-0.01"));
        assertThat(v.validate(r)).hasSize(1);
    }

    @Test
    @DisplayName("UTCID09 (TC-F047-09) - MenuItemWriteRequest price scale > 2 and categoryId <= 0 fail")
    void createMenuItem_ScaleAndNonPositiveCategory_Fail() {
        MenuItemWriteRequest r = new MenuItemWriteRequest();
        r.setCategoryId(0L); r.setName("Pho"); r.setPrice(new BigDecimal("100.123")); r.setIsFeatured(false);
        assertThat(dtoValidator().validate(r)).extracting(cv -> cv.getPropertyPath().toString())
                .contains("categoryId", "price");
    }
}
