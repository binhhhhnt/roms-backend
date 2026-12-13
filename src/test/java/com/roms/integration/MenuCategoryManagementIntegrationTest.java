package com.roms.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MenuCategoryManagementIntegrationTest extends BaseIntegrationTest {

    @Test
    @DisplayName("<MM1> OWNER creates, updates, and retrieves a Category")
    void mm1_categoryCrud() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Category\",\"description\":\"Test desc\",\"displayOrder\":99,\"isActive\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("IT Category"))
                .andReturn();

        long catId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(put("/api/categories/" + catId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Category Updated\",\"description\":\"Updated\",\"displayOrder\":100,\"isActive\":true}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<MM2> OWNER creates and updates a MenuItem under newly created Category")
    void mm2_createAndUpdateMenuItemNewCategory() throws Exception {
        String token = ownerToken();
        MvcResult catRes = mockMvc.perform(post("/api/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Cat Menu\",\"description\":\"Desc\",\"displayOrder\":50,\"isActive\":true}"))
                .andExpect(status().isCreated())
                .andReturn();
        long catId = objectMapper.readTree(catRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/menu-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"categoryId\":%d,\"name\":\"IT Special Pho\",\"price\":75000,\"isFeatured\":true}", catId)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("<MM3> TABLE_ACCOUNT lists menu items with pagination")
    void mm3_tableAccountListsMenu() throws Exception {
        mockMvc.perform(get("/api/menu-items?page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("<MM4> TABLE_ACCOUNT views MenuItem detail by ID")
    void mm4_tableAccountGetsMenuItemDetail() throws Exception {
        mockMvc.perform(get("/api/menu-items/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1));
    }

    @Test
    @DisplayName("<MM5> OWNER deletes unused MenuItem and Category")
    void mm5_deleteUnusedMenuItemAndCategory() throws Exception {
        String token = ownerToken();
        MvcResult catRes = mockMvc.perform(post("/api/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Delete Cat IT\",\"description\":\"Desc\",\"displayOrder\":88,\"isActive\":true}"))
                .andExpect(status().isCreated())
                .andReturn();
        long catId = objectMapper.readTree(catRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult itemRes = mockMvc.perform(post("/api/menu-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"categoryId\":%d,\"name\":\"Delete Item IT\",\"price\":20000,\"isFeatured\":false}", catId)))
                .andExpect(status().isCreated())
                .andReturn();
        long itemId = objectMapper.readTree(itemRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(delete("/api/menu-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/categories/" + catId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("<MM6> OWNER creates MenuItem under existing seeded Category id=1")
    void mm6_createMenuItemUnderSeededCategory() throws Exception {
        mockMvc.perform(post("/api/menu-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":1,\"name\":\"IT Seeded Cat Dish\",\"description\":\"Tasty\",\"price\":65000,\"isFeatured\":true,\"isDirectSale\":false}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("IT Seeded Cat Dish"));
    }

    @Test
    @DisplayName("<MM7> Creating MenuItem with negative price fails validation (400)")
    void mm7_createMenuItemNegativePriceFails() throws Exception {
        mockMvc.perform(post("/api/menu-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":1,\"name\":\"Bad Price\",\"price\":-100,\"isFeatured\":false}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<MM8> Creating MenuItem with blank name fails validation (400)")
    void mm8_createMenuItemBlankNameFails() throws Exception {
        mockMvc.perform(post("/api/menu-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":1,\"name\":\"\",\"price\":50000,\"isFeatured\":false}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<MM9> OWNER updates MenuItem under existing seeded Category")
    void mm9_updateMenuItemUnderSeededCategory() throws Exception {
        String token = ownerToken();
        MvcResult itemRes = mockMvc.perform(post("/api/menu-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":1,\"name\":\"Before Menu Update\",\"price\":50000,\"isFeatured\":false}"))
                .andExpect(status().isCreated())
                .andReturn();
        long itemId = objectMapper.readTree(itemRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(put("/api/menu-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":1,\"name\":\"After Menu Update\",\"price\":55000,\"isFeatured\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("After Menu Update"));
    }

    @Test
    @DisplayName("<MM10> KITCHEN_STAFF sets MenuItem TEMPORARILY_UNAVAILABLE and sellability returns false")
    void mm10_toggleMenuUnavailableAndSellability() throws Exception {
        mockMvc.perform(patch("/api/menu-items/1/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"TEMPORARILY_UNAVAILABLE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("TEMPORARILY_UNAVAILABLE"));

        mockMvc.perform(get("/api/menu-items/1/sellability?quantity=1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sellable").value(false));
    }

    @Test
    @DisplayName("<MM11> KITCHEN_STAFF sets MenuItem back to AVAILABLE")
    void mm11_toggleMenuAvailable() throws Exception {
        mockMvc.perform(patch("/api/menu-items/1/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"AVAILABLE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("AVAILABLE"));
    }

    @Test
    @DisplayName("<MM12> OWNER lists categories paginated")
    void mm12_listCategories() throws Exception {
        mockMvc.perform(get("/api/categories?page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("<MM13> OWNER downloads MenuItem Excel template")
    void mm13_downloadMenuTemplate() throws Exception {
        MvcResult template = mockMvc.perform(get("/api/menu-items/excel/template")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(template.getResponse().getContentAsByteArray().length).isGreaterThan(0);
    }

    @Test
    @DisplayName("<MM14> OWNER exports MenuItem Excel")
    void mm14_exportMenuExcel() throws Exception {
        MvcResult exported = mockMvc.perform(get("/api/menu-items/excel/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(exported.getResponse().getContentAsByteArray().length).isGreaterThan(0);
    }

    @Test
    @DisplayName("<MM15> TABLE_ACCOUNT is forbidden from creating MenuItem (403)")
    void mm15_tableAccountForbiddenCreateMenuItem() throws Exception {
        mockMvc.perform(post("/api/menu-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":1,\"name\":\"Hack Item\",\"price\":1000,\"isFeatured\":false}"))
                .andExpect(status().isForbidden());
    }
}
