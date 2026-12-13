package com.roms.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AreaTableManagementIntegrationTest extends BaseIntegrationTest {

    @Test
    @DisplayName("<ATM1> OWNER lists areas")
    void atm1_ownerListsAreas() throws Exception {
        mockMvc.perform(get("/api/areas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("<ATM2> OWNER creates a new Area")
    void atm2_ownerCreatesArea() throws Exception {
        mockMvc.perform(post("/api/areas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"VIP Garden IT\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("VIP Garden IT"));
    }

    @Test
    @DisplayName("<ATM3> Creating Area with blank name fails validation (400)")
    void atm3_createAreaBlankNameFails() throws Exception {
        mockMvc.perform(post("/api/areas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<ATM4> OWNER updates an Area name")
    void atm4_ownerUpdatesArea() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/areas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Area Before\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long areaId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(put("/api/areas/" + areaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Area After\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Area After"));
    }

    @Test
    @DisplayName("<ATM5> OWNER toggles Area status false -> true")
    void atm5_ownerTogglesAreaStatus() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/areas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Toggle Area IT\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long areaId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(patch("/api/areas/" + areaId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(false));

        mockMvc.perform(patch("/api/areas/" + areaId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(true));
    }

    @Test
    @DisplayName("<ATM6> SERVICE_STAFF can list areas but cannot create an area (403)")
    void atm6_serviceStaffAreaPermissions() throws Exception {
        String token = serviceToken();
        mockMvc.perform(get("/api/areas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/areas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Unauthorized Area\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("<ATM7> OWNER creates a new Table in an Area and retrieves it by ID")
    void atm7_createAndGetTable() throws Exception {
        String token = ownerToken();
        MvcResult areaRes = mockMvc.perform(post("/api/areas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Rooftop IT\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long areaId = objectMapper.readTree(areaRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult tableRes = mockMvc.perform(post("/api/tables")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"tableCode\":\"IT99\",\"capacity\":6,\"areaId\":%d}", areaId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.tableCode").value("IT99"))
                .andReturn();
        long tableId = objectMapper.readTree(tableRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/tables/" + tableId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tableCode").value("IT99"));
    }

    @Test
    @DisplayName("<ATM8> Creating Table with duplicate tableCode returns 409/400")
    void atm8_createDuplicateTableCodeRejected() throws Exception {
        String token = ownerToken();
        MvcResult areaRes = mockMvc.perform(post("/api/areas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Dup Table Area\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long areaId = objectMapper.readTree(areaRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/tables")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"tableCode\":\"T01\",\"capacity\":4,\"areaId\":%d}", areaId)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("<ATM9> Creating Table with capacity < 1 fails validation (400)")
    void atm9_createTableInvalidCapacity() throws Exception {
        mockMvc.perform(post("/api/tables")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tableCode\":\"IT00\",\"capacity\":0,\"areaId\":1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<ATM10> OWNER updates Table capacity")
    void atm10_updateTableCapacity() throws Exception {
        String token = ownerToken();
        MvcResult areaRes = mockMvc.perform(post("/api/areas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Terrace IT\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long areaId = objectMapper.readTree(areaRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult tableRes = mockMvc.perform(post("/api/tables")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"tableCode\":\"IT98\",\"capacity\":4,\"areaId\":%d}", areaId)))
                .andExpect(status().isCreated())
                .andReturn();
        long tableId = objectMapper.readTree(tableRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(put("/api/tables/" + tableId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"tableCode\":\"IT98\",\"capacity\":8,\"areaId\":%d}", areaId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.capacity").value(8));
    }

    @Test
    @DisplayName("<ATM11> OWNER toggles Table active status")
    void atm11_toggleTableStatus() throws Exception {
        String token = ownerToken();
        MvcResult areaRes = mockMvc.perform(post("/api/areas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Status Area IT\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long areaId = objectMapper.readTree(areaRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult tableRes = mockMvc.perform(post("/api/tables")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"tableCode\":\"IT97\",\"capacity\":4,\"areaId\":%d}", areaId)))
                .andExpect(status().isCreated())
                .andReturn();
        long tableId = objectMapper.readTree(tableRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(patch("/api/tables/" + tableId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(false));
    }

    @Test
    @DisplayName("<ATM12> SERVICE_STAFF lists paginated tables with search filter")
    void atm12_serviceStaffListsTables() throws Exception {
        mockMvc.perform(get("/api/tables?search=T01&page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("<ATM13> SERVICE_STAFF filters tables by areaId")
    void atm13_serviceStaffFiltersTablesByArea() throws Exception {
        mockMvc.perform(get("/api/tables?areaId=1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("<ATM14> TABLE_ACCOUNT views table detail by ID")
    void atm14_tableAccountViewsTableDetail() throws Exception {
        mockMvc.perform(get("/api/tables/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1));
    }

    @Test
    @DisplayName("<ATM15> KITCHEN_STAFF is forbidden from listing tables (403)")
    void atm15_kitchenStaffForbiddenListTables() throws Exception {
        mockMvc.perform(get("/api/tables")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken()))
                .andExpect(status().isForbidden());
    }
}
