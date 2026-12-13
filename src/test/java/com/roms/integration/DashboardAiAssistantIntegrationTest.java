package com.roms.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DashboardAiAssistantIntegrationTest extends BaseIntegrationTest {

    @MockitoBean
    private GeminiClientAdapter geminiClientAdapter;

    private void stubGemini() {
        String aiJson = "{\"recommendedMenuItemIds\":[1],\"message\":\"Gợi ý món đặc trưng\"}";
        when(geminiClientAdapter.generateText(anyString())).thenReturn(aiJson);
        when(geminiClientAdapter.generateText(anyString(), anyString())).thenReturn(aiJson);
    }

    @Test
    @DisplayName("<DAM1> OWNER retrieves dashboard overview metrics")
    void dam1_dashboardOverview() throws Exception {
        mockMvc.perform(get("/api/dashboard/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRevenue").isNumber());
    }

    @Test
    @DisplayName("<DAM2> OWNER retrieves dashboard overview with explicit date range")
    void dam2_dashboardOverviewDateRange() throws Exception {
        mockMvc.perform(get("/api/dashboard/overview?startDate=2026-11-01&endDate=2026-11-28")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRevenue").isNumber());
    }

    @Test
    @DisplayName("<DAM3> OWNER retrieves best-selling dishes")
    void dam3_bestSellingDishes() throws Exception {
        mockMvc.perform(get("/api/dashboard/best-selling")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("<DAM4> OWNER retrieves best-selling dishes with custom limit=3")
    void dam4_bestSellingDishesCustomLimit() throws Exception {
        mockMvc.perform(get("/api/dashboard/best-selling?limit=3")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("<DAM5> OWNER retrieves daily revenue and expense trends")
    void dam5_dailyTrends() throws Exception {
        mockMvc.perform(get("/api/dashboard/trends")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("<DAM6> OWNER exports daily financial report Excel")
    void dam6_exportDashboardExcel() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/dashboard/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(result.getResponse().getContentAsByteArray().length).isGreaterThan(0);
    }

    @Test
    @DisplayName("<DAM7> SERVICE_STAFF is forbidden from dashboard overview (403)")
    void dam7_serviceStaffForbiddenDashboard() throws Exception {
        mockMvc.perform(get("/api/dashboard/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("<DAM8> KITCHEN_STAFF is forbidden from dashboard best-selling (403)")
    void dam8_kitchenForbiddenDashboard() throws Exception {
        mockMvc.perform(get("/api/dashboard/best-selling")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("<DAM9> INVENTORY_STAFF is forbidden from dashboard export (403)")
    void dam9_inventoryForbiddenDashboardExport() throws Exception {
        mockMvc.perform(get("/api/dashboard/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("<DAM10> TABLE_ACCOUNT is forbidden from dashboard overview (403)")
    void dam10_tableAccountForbiddenDashboard() throws Exception {
        mockMvc.perform(get("/api/dashboard/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("<DAM11> TABLE_ACCOUNT requests AI dish recommendations")
    void dam11_tableAccountAiRecommendations() throws Exception {
        stubGemini();
        mockMvc.perform(post("/api/ai/recommendations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"partySize\":2,\"preferences\":\"món nước\",\"budget\":200000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recommendations").isArray());
    }

    @Test
    @DisplayName("<DAM12> SERVICE_STAFF requests AI dish recommendations")
    void dam12_serviceStaffAiRecommendations() throws Exception {
        stubGemini();
        mockMvc.perform(post("/api/ai/recommendations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"partySize\":4,\"preferences\":\"món nướng\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recommendations").isArray());
    }

    @Test
    @DisplayName("<DAM13> OWNER requests AI dish recommendations")
    void dam13_ownerAiRecommendations() throws Exception {
        stubGemini();
        mockMvc.perform(post("/api/ai/recommendations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"partySize\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recommendations").isArray());
    }

    @Test
    @DisplayName("<DAM14> AI recommendations with empty JSON body still succeeds")
    void dam14_aiRecommendationsEmptyBody() throws Exception {
        stubGemini();
        mockMvc.perform(post("/api/ai/recommendations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recommendations").isArray());
    }

    @Test
    @DisplayName("<DAM15> KITCHEN_STAFF is forbidden from AI recommendations (403)")
    void dam15_kitchenForbiddenAiRecommendations() throws Exception {
        mockMvc.perform(post("/api/ai/recommendations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }
}
