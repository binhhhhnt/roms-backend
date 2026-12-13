package com.roms.unit;

import com.roms.entity.Category;
import com.roms.enums.UserRole;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ForbiddenException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.exception.ValidationException;
import com.roms.repository.CategoryRepository;
import com.roms.repository.MenuItemImageRepository;
import com.roms.repository.MenuItemRepository;
import com.roms.repository.OrderItemRepository;
import com.roms.repository.RecipeItemRepository;
import com.roms.security.UserPrincipal;
import com.roms.service.MenuItemImageService;
import com.roms.service.impl.CatalogDeletionServiceImpl;
import com.roms.service.impl.MenuContextInvalidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogDeletionServiceImplUnitTest {

    @Mock private CategoryRepository categoryRepository;
    @Mock private MenuItemRepository menuItemRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private RecipeItemRepository recipeItemRepository;
    @Mock private MenuItemImageRepository menuItemImageRepository;
    @Mock private MenuItemImageService menuItemImageService;
    @Mock private MenuContextInvalidator menuContextInvalidator;

    private CatalogDeletionServiceImpl deletionService;

    @BeforeEach
    void setUp() {
        deletionService = new CatalogDeletionServiceImpl(
                categoryRepository, menuItemRepository, orderItemRepository,
                recipeItemRepository, menuItemImageRepository, menuItemImageService, menuContextInvalidator
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void mockAuth(UserRole role) {
        UserPrincipal p = UserPrincipal.builder().id(1L).username("u1").role(role).active(true).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities())
        );
    }

    @Test
    @DisplayName("UTCID01 (TC-F026-01) - Delete middle category compacts remaining displayOrder")
    void deleteCategory_MiddleCategory_CompactsOrder() {
        mockAuth(UserRole.OWNER);
        Category c1 = new Category(); c1.setId(1L); c1.setDisplayOrder(1);
        Category c2 = new Category(); c2.setId(2L); c2.setDisplayOrder(2);
        Category c3 = new Category(); c3.setId(3L); c3.setDisplayOrder(3);
        when(categoryRepository.findAllForUpdateInDisplayOrder()).thenReturn(List.of(c1, c2, c3));
        when(menuItemRepository.existsByCategoryIdAndIsDeletedFalse(2L)).thenReturn(false);

        deletionService.deleteCategory(2L);

        assertThat(c2.getIsDeleted()).isTrue();
        assertThat(c3.getDisplayOrder()).isEqualTo(2);
        verify(menuContextInvalidator).afterCommit();
    }

    @Test
    @DisplayName("UTCID02 (TC-F026-02) - Category with active menu items throws CATEGORY_IN_USE")
    void deleteCategory_InUse_Throws() {
        mockAuth(UserRole.OWNER);
        Category c1 = new Category(); c1.setId(1L);
        when(categoryRepository.findAllForUpdateInDisplayOrder()).thenReturn(List.of(c1));
        when(menuItemRepository.existsByCategoryIdAndIsDeletedFalse(1L)).thenReturn(true);

        assertThatThrownBy(() -> deletionService.deleteCategory(1L))
                .isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("CATEGORY_IN_USE");
    }

    @Test
    @DisplayName("UTCID03 (TC-F026-03) - Boundary: id <= 0 throws ValidationException")
    void deleteCategory_InvalidId_ThrowsValidation() {
        mockAuth(UserRole.OWNER);
        assertThatThrownBy(() -> deletionService.deleteCategory(0L)).isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F026-04) - Non-owner throws ForbiddenException and missing id throws ResourceNotFoundException")
    void deleteCategory_NonOwnerOrMissing_Throws() {
        mockAuth(UserRole.SERVICE_STAFF);
        assertThatThrownBy(() -> deletionService.deleteCategory(1L)).isInstanceOf(ForbiddenException.class);

        mockAuth(UserRole.OWNER);
        when(categoryRepository.findAllForUpdateInDisplayOrder()).thenReturn(List.of());
        assertThatThrownBy(() -> deletionService.deleteCategory(99L)).isInstanceOf(ResourceNotFoundException.class);
    }
}
