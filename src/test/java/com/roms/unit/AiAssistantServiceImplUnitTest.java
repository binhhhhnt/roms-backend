package com.roms.unit;

import com.roms.dto.request.AiRecommendationRequest;
import com.roms.dto.response.AiRecommendationResponse;
import com.roms.entity.Category;
import com.roms.entity.Ingredient;
import com.roms.entity.MenuItem;
import com.roms.entity.RecipeItem;
import com.roms.enums.MenuItemStatus;
import com.roms.integration.GeminiClientAdapter;
import com.roms.repository.MenuItemRepository;
import com.roms.repository.RecipeItemRepository;
import com.roms.service.MenuContextService;
import com.roms.service.impl.AiAssistantServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiAssistantServiceImplUnitTest {

    @Mock private GeminiClientAdapter geminiClientAdapter;
    @Mock private MenuContextService menuContextService;
    @Mock private MenuItemRepository menuItemRepository;
    @Mock private RecipeItemRepository recipeItemRepository;

    private AiAssistantServiceImpl aiAssistantService;

    @BeforeEach
    void setUp() {
        aiAssistantService = new AiAssistantServiceImpl(
                geminiClientAdapter, menuContextService, menuItemRepository,
                recipeItemRepository, new ObjectMapper()
        );
    }

    private MenuItem dish(Long id, String name, MenuItemStatus status) {
        Category cat = new Category();
        cat.setId(1L);
        cat.setName("Main");
        MenuItem mi = new MenuItem();
        mi.setId(id);
        mi.setName(name);
        mi.setPrice(new BigDecimal("50000"));
        mi.setCategory(cat);
        mi.setStatus(status);
        return mi;
    }

    private RecipeItem recipe(MenuItem mi, String ingName, String stock, String req) {
        Ingredient ing = new Ingredient();
        ing.setId(mi.getId() * 10);
        ing.setName(ingName);
        ing.setIsActive(true);
        ing.setCurrentStock(new BigDecimal(stock));
        RecipeItem r = new RecipeItem();
        r.setMenuItem(mi);
        r.setIngredient(ing);
        r.setQuantityRequired(new BigDecimal(req));
        return r;
    }

    @Test
    @DisplayName("UTCID01 (TC-F044-01) - Configured Gemini returns valid JSON with stocked AVAILABLE items")
    void getRecommendations_GeminiConfiguredValidJson_ReturnsValidatedItems() {
        MenuItem pho = dish(1L, "Phở bò", MenuItemStatus.AVAILABLE);
        when(geminiClientAdapter.isConfigured()).thenReturn(true);
        when(menuContextService.getOrBuildContext()).thenReturn("[]");
        when(geminiClientAdapter.generateText(anyString(), anyString()))
                .thenReturn("{\"message\":\"Gợi ý món ngon\",\"recommendations\":[{\"menuItemId\":1,\"reason\":\"Đậm đà\"}]}");
        when(menuItemRepository.findByIdInWithCategory(Set.of(1L))).thenReturn(List.of(pho));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of());

        AiRecommendationRequest req = new AiRecommendationRequest();
        req.setMessage("Gợi ý món");

        AiRecommendationResponse res = aiAssistantService.getRecommendations(req);

        assertThat(res.getMessage()).isEqualTo("Gợi ý món ngon");
        assertThat(res.getRecommendations()).hasSize(1);
        assertThat(res.getRecommendations().get(0).getMenuItemId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("UTCID02 (TC-F044-02) - Gemini unconfigured with ingredient query returns matching beef dish")
    void getRecommendations_UnconfiguredSpecificIngredient_ReturnsMatchingDish() {
        MenuItem phoBo = dish(1L, "Phở bò", MenuItemStatus.AVAILABLE);
        MenuItem comGa = dish(2L, "Cơm gà", MenuItemStatus.AVAILABLE);

        when(geminiClientAdapter.isConfigured()).thenReturn(false);
        when(menuItemRepository.findByStatusNotWithCategory(MenuItemStatus.DISCONTINUED)).thenReturn(List.of(phoBo, comGa));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of(recipe(phoBo, "Thịt bò", "5", "1")));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(2L)).thenReturn(List.of(recipe(comGa, "Thịt gà", "5", "1")));
        when(recipeItemRepository.findByMenuItemIdInWithIngredient(any())).thenReturn(List.of(
                recipe(phoBo, "Thịt bò", "5", "1"),
                recipe(comGa, "Thịt gà", "5", "1")
        ));

        AiRecommendationRequest req = new AiRecommendationRequest();
        req.setMessage("Có món nào có thịt bò không?");

        AiRecommendationResponse res = aiAssistantService.getRecommendations(req);

        assertThat(res.getRecommendations()).hasSize(1);
        assertThat(res.getRecommendations().get(0).getName()).isEqualTo("Phở bò");
    }

    @Test
    @DisplayName("UTCID03 (TC-F044-03) - Gemini exception falls back seamlessly to DB recommender")
    void getRecommendations_GeminiThrows_FallsBackToDb() {
        MenuItem phoBo = dish(1L, "Phở bò", MenuItemStatus.AVAILABLE);
        when(geminiClientAdapter.isConfigured()).thenReturn(true);
        when(menuContextService.getOrBuildContext()).thenThrow(new RuntimeException("Timeout"));
        when(menuItemRepository.findByStatusNotWithCategory(MenuItemStatus.DISCONTINUED)).thenReturn(List.of(phoBo));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of());
        when(recipeItemRepository.findByMenuItemIdInWithIngredient(any())).thenReturn(List.of());

        AiRecommendationRequest req = new AiRecommendationRequest();
        req.setMessage("Gợi ý món");

        AiRecommendationResponse res = aiAssistantService.getRecommendations(req);

        assertThat(res.getRecommendations()).isNotEmpty();
    }

    @Test
    @DisplayName("UTCID04 (TC-F044-04) - Gemini hallucinated DISCONTINUED or unstocked item filtered out")
    void getRecommendations_DiscontinuedOrUnstocked_FilteredOut() {
        MenuItem disc = dish(1L, "Món cũ", MenuItemStatus.DISCONTINUED);
        MenuItem outOfStock = dish(2L, "Món hết", MenuItemStatus.AVAILABLE);

        when(geminiClientAdapter.isConfigured()).thenReturn(true);
        when(menuContextService.getOrBuildContext()).thenReturn("[]");
        when(geminiClientAdapter.generateText(anyString(), anyString()))
                .thenReturn("{\"message\":\"Ok\",\"recommendations\":[{\"menuItemId\":1,\"reason\":\"r1\"},{\"menuItemId\":2,\"reason\":\"r2\"}]}");
        when(menuItemRepository.findByIdInWithCategory(Set.of(1L, 2L))).thenReturn(List.of(disc, outOfStock));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(2L))
                .thenReturn(List.of(recipe(outOfStock, "Tôm", "0", "1")));

        AiRecommendationRequest req = new AiRecommendationRequest();
        req.setMessage("Gợi ý");

        AiRecommendationResponse res = aiAssistantService.getRecommendations(req);

        assertThat(res.getRecommendations()).isEmpty();
    }

    @Test
    @DisplayName("UTCID05 (TC-F044-05) - All dishes contain allergen falls back to available items")
    void getRecommendations_AllContainAllergen_FallsBackToAvailable() {
        MenuItem shrimpDish = dish(1L, "Tôm hấp", MenuItemStatus.AVAILABLE);
        when(geminiClientAdapter.isConfigured()).thenReturn(false);
        when(menuItemRepository.findByStatusNotWithCategory(MenuItemStatus.DISCONTINUED)).thenReturn(List.of(shrimpDish));
        when(recipeItemRepository.findByMenuItemIdWithIngredient(1L)).thenReturn(List.of(recipe(shrimpDish, "Tôm", "5", "1")));
        when(recipeItemRepository.findByMenuItemIdInWithIngredient(any())).thenReturn(List.of(recipe(shrimpDish, "Tôm", "5", "1")));

        AiRecommendationRequest req = new AiRecommendationRequest();
        req.setMessage("Gợi ý món");
        req.setAllergies("tôm");

        AiRecommendationResponse res = aiAssistantService.getRecommendations(req);

        assertThat(res.getRecommendations()).hasSize(1);
    }
}
