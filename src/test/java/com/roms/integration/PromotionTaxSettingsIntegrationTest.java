package com.roms.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PromotionTaxSettingsIntegrationTest extends BaseIntegrationTest {

    @Test
    @DisplayName("<PTS1> OWNER creates PERCENT promotion")
    void pts1_createPercentPromotion() throws Exception {
        mockMvc.perform(post("/api/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "IT Promo 10%",
                                    "code": "ITPROMO10",
                                    "discountType": "PERCENT",
                                    "discountValue": 10,
                                    "maxUses": 100,
                                    "isActive": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.code").value("ITPROMO10"));
    }

    @Test
    @DisplayName("<PTS2> OWNER creates FIXED_AMOUNT promotion")
    void pts2_createFixedPromotion() throws Exception {
        mockMvc.perform(post("/api/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "IT Promo 20K",
                                    "code": "ITPROMO20K",
                                    "discountType": "FIXED_AMOUNT",
                                    "discountValue": 20000,
                                    "isActive": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.code").value("ITPROMO20K"));
    }

    @Test
    @DisplayName("<PTS3> Creating promotion with invalid code pattern fails validation (400)")
    void pts3_createPromotionInvalidCodeFails() throws Exception {
        mockMvc.perform(post("/api/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Bad Promo",
                                    "code": "INVALID CODE!",
                                    "discountType": "PERCENT",
                                    "discountValue": 10
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<PTS4> Creating promotion with negative discountValue fails validation (400)")
    void pts4_createPromotionNegativeValueFails() throws Exception {
        mockMvc.perform(post("/api/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Neg Promo",
                                    "code": "NEGPROMO",
                                    "discountType": "PERCENT",
                                    "discountValue": -5
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<PTS5> OWNER lists promotions paginated")
    void pts5_ownerListsPromotions() throws Exception {
        mockMvc.perform(get("/api/promotions?page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("<PTS6> OWNER retrieves promotion by ID")
    void pts6_getPromotionById() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "IT Get Promo",
                                    "code": "ITGET15",
                                    "discountType": "PERCENT",
                                    "discountValue": 15,
                                    "isActive": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long promoId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/promotions/" + promoId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").value("ITGET15"));
    }

    @Test
    @DisplayName("<PTS7> OWNER toggles promotion active status")
    void pts7_togglePromotionStatus() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "IT Toggle Promo",
                                    "code": "ITTOGGLE",
                                    "discountType": "PERCENT",
                                    "discountValue": 5,
                                    "isActive": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long promoId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(patch("/api/promotions/" + promoId + "/toggle-status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(false));
    }

    @Test
    @DisplayName("<PTS8> OWNER deletes a promotion")
    void pts8_deletePromotion() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "IT Delete Promo",
                                    "code": "ITDELETE",
                                    "discountType": "PERCENT",
                                    "discountValue": 5,
                                    "isActive": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long promoId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(delete("/api/promotions/" + promoId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<PTS9> SERVICE_STAFF retrieves valid promotions for checkout")
    void pts9_serviceStaffGetsValidPromotions() throws Exception {
        mockMvc.perform(get("/api/promotions/valid")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("<PTS10> OWNER creates TaxCategory")
    void pts10_createTaxCategory() throws Exception {
        mockMvc.perform(post("/api/tax-categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rate\":8.50}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.rate").value(8.5));
    }

    @Test
    @DisplayName("<PTS11> Creating TaxCategory with negative rate fails validation (400)")
    void pts11_createTaxCategoryNegativeRateFails() throws Exception {
        mockMvc.perform(post("/api/tax-categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rate\":-1.00}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<PTS12> Authenticated user lists TaxCategories")
    void pts12_listTaxCategories() throws Exception {
        mockMvc.perform(get("/api/tax-categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("<PTS13> OWNER gets and updates RestaurantSettings")
    void pts13_getAndUpdateSettings() throws Exception {
        String token = ownerToken();
        mockMvc.perform(get("/api/settings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/settings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "menu_price_includes_vat": true,
                                    "restaurant_name": "ROMS Integration Bistro",
                                    "address": "123 Test Street",
                                    "phone": "0900000000",
                                    "receipt_footer": "Thank you!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.restaurantName").value("ROMS Integration Bistro"));
    }

    @Test
    @DisplayName("<PTS14> OWNER retrieves installed printers list")
    void pts14_getAvailablePrinters() throws Exception {
        mockMvc.perform(get("/api/settings/printers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("<PTS15> SERVICE_STAFF is forbidden from updating RestaurantSettings (403)")
    void pts15_serviceStaffForbiddenUpdateSettings() throws Exception {
        mockMvc.perform(put("/api/settings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"menu_price_includes_vat\":true}"))
                .andExpect(status().isForbidden());
    }
}
