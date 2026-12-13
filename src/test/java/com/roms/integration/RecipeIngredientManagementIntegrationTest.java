package com.roms.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RecipeIngredientManagementIntegrationTest extends BaseIntegrationTest {

    @Test
    @DisplayName("<RIM1> INVENTORY_STAFF creates an Ingredient")
    void rim1_createIngredient() throws Exception {
        mockMvc.perform(post("/api/ingredients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Beef\",\"unit\":\"kg\",\"minimumStock\":5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("IT Beef"));
    }

    @Test
    @DisplayName("<RIM2> Creating Ingredient with blank name fails validation (400)")
    void rim2_createIngredientBlankNameFails() throws Exception {
        mockMvc.perform(post("/api/ingredients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"unit\":\"kg\",\"minimumStock\":5}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<RIM3> Creating Ingredient with negative minimumStock fails validation (400)")
    void rim3_createIngredientNegativeStockFails() throws Exception {
        mockMvc.perform(post("/api/ingredients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Neg\",\"unit\":\"kg\",\"minimumStock\":-1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<RIM4> INVENTORY_STAFF lists ingredients paginated")
    void rim4_listIngredients() throws Exception {
        mockMvc.perform(get("/api/ingredients?page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("<RIM5> INVENTORY_STAFF retrieves Ingredient by ID")
    void rim5_getIngredientById() throws Exception {
        String token = inventoryToken();
        MvcResult created = mockMvc.perform(post("/api/ingredients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Salt\",\"unit\":\"kg\",\"minimumStock\":1}"))
                .andExpect(status().isCreated())
                .andReturn();
        long ingId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/ingredients/" + ingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(ingId));
    }

    @Test
    @DisplayName("<RIM6> INVENTORY_STAFF updates an Ingredient")
    void rim6_updateIngredient() throws Exception {
        String token = inventoryToken();
        MvcResult created = mockMvc.perform(post("/api/ingredients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Pepper\",\"unit\":\"kg\",\"minimumStock\":1}"))
                .andExpect(status().isCreated())
                .andReturn();
        long ingId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(put("/api/ingredients/" + ingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Black Pepper\",\"unit\":\"kg\",\"minimumStock\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("IT Black Pepper"));
    }

    @Test
    @DisplayName("<RIM7> OWNER deactivates an Ingredient")
    void rim7_deactivateIngredient() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/ingredients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Onion\",\"unit\":\"kg\",\"minimumStock\":2}"))
                .andExpect(status().isCreated())
                .andReturn();
        long ingId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(patch("/api/ingredients/" + ingId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(false));
    }

    @Test
    @DisplayName("<RIM8> OWNER reactivates a deactivated Ingredient")
    void rim8_reactivateIngredient() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/ingredients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Ginger\",\"unit\":\"kg\",\"minimumStock\":2}"))
                .andExpect(status().isCreated())
                .andReturn();
        long ingId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(patch("/api/ingredients/" + ingId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/ingredients/" + ingId + "/activate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(true));
    }

    @Test
    @DisplayName("<RIM9> INVENTORY_STAFF is forbidden from deactivating Ingredient (403)")
    void rim9_inventoryForbiddenDeactivateIngredient() throws Exception {
        mockMvc.perform(patch("/api/ingredients/1/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("<RIM10> KITCHEN_STAFF reads recipe of a MenuItem")
    void rim10_getRecipe() throws Exception {
        mockMvc.perform(get("/api/menu-items/1/recipe")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isArray());
    }

    @Test
    @DisplayName("<RIM11> OWNER adds a RecipeItem to a MenuItem")
    void rim11_addRecipeItem() throws Exception {
        String token = ownerToken();
        MvcResult ingRes = mockMvc.perform(post("/api/ingredients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Garlic\",\"unit\":\"gram\",\"minimumStock\":100}"))
                .andExpect(status().isCreated())
                .andReturn();
        long ingId = objectMapper.readTree(ingRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/menu-items/1/recipe/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"ingredientId\":%d,\"quantityRequired\":15}", ingId)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("<RIM12> OWNER updates RecipeItem quantity")
    void rim12_updateRecipeItem() throws Exception {
        String token = ownerToken();
        MvcResult ingRes = mockMvc.perform(post("/api/ingredients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Chili\",\"unit\":\"gram\",\"minimumStock\":50}"))
                .andExpect(status().isCreated())
                .andReturn();
        long ingId = objectMapper.readTree(ingRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/menu-items/1/recipe/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"ingredientId\":%d,\"quantityRequired\":10}", ingId)))
                .andExpect(status().isCreated());

        mockMvc.perform(patch("/api/menu-items/1/recipe/items/" + ingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantityRequired\":25}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<RIM13> OWNER deletes a RecipeItem from a MenuItem")
    void rim13_deleteRecipeItem() throws Exception {
        String token = ownerToken();
        MvcResult ingRes = mockMvc.perform(post("/api/ingredients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Herb\",\"unit\":\"gram\",\"minimumStock\":50}"))
                .andExpect(status().isCreated())
                .andReturn();
        long ingId = objectMapper.readTree(ingRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/menu-items/1/recipe/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"ingredientId\":%d,\"quantityRequired\":5}", ingId)))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/menu-items/1/recipe/items/" + ingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<RIM14> INVENTORY_STAFF retrieves stock movements history")
    void rim14_getStockMovements() throws Exception {
        mockMvc.perform(get("/api/stock-movements?page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<RIM15> TABLE_ACCOUNT is forbidden from viewing ingredients (403)")
    void rim15_tableAccountForbiddenIngredients() throws Exception {
        mockMvc.perform(get("/api/ingredients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token()))
                .andExpect(status().isForbidden());
    }
}
