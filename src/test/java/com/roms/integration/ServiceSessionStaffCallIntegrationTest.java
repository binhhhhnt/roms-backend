package com.roms.integration;

import com.roms.entity.Area;
import com.roms.entity.RestaurantTable;
import com.roms.repository.AreaRepository;
import com.roms.repository.RestaurantTableRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ServiceSessionStaffCallIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private RestaurantTableRepository tableRepository;

    @Autowired
    private AreaRepository areaRepository;

    private RestaurantTable createFreshTable(String code) {
        Area area = areaRepository.findAll().stream().findFirst().orElseThrow();
        return tableRepository.save(RestaurantTable.builder()
                .tableCode(code)
                .capacity(4)
                .area(area)
                .isActive(true)
                .build());
    }

    @Test
    @DisplayName("<SSM1> SERVICE_STAFF opens a new ServiceSession on an empty table")
    void ssm1_openSession() throws Exception {
        RestaurantTable table = createFreshTable("IT_S1");
        mockMvc.perform(post("/api/sessions/tables/" + table.getId() + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("<SSM2> OWNER opens a ServiceSession on an empty table")
    void ssm2_ownerOpensSession() throws Exception {
        RestaurantTable table = createFreshTable("IT_S2");
        mockMvc.perform(post("/api/sessions/tables/" + table.getId() + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("<SSM3> Opening duplicate active session on same table returns 409")
    void ssm3_duplicateActiveSessionRejected() throws Exception {
        RestaurantTable table = createFreshTable("IT_S3");
        String token = serviceToken();

        mockMvc.perform(post("/api/sessions/tables/" + table.getId() + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/sessions/tables/" + table.getId() + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("<SSM4> Opening session on non-existent table returns 404")
    void ssm4_openSessionNonExistentTable404() throws Exception {
        mockMvc.perform(post("/api/sessions/tables/999999/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("<SSM5> SERVICE_STAFF gets session detail by ID")
    void ssm5_getSessionDetail() throws Exception {
        RestaurantTable table = createFreshTable("IT_S5");
        String token = serviceToken();
        MvcResult opened = mockMvc.perform(post("/api/sessions/tables/" + table.getId() + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        long sessionId = objectMapper.readTree(opened.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/sessions/" + sessionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(sessionId));
    }

    @Test
    @DisplayName("<SSM6> SERVICE_STAFF closes empty active session")
    void ssm6_closeSession() throws Exception {
        RestaurantTable table = createFreshTable("IT_S6");
        String token = serviceToken();
        MvcResult opened = mockMvc.perform(post("/api/sessions/tables/" + table.getId() + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        long sessionId = objectMapper.readTree(opened.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/sessions/" + sessionId + "/close")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));
    }

    @Test
    @DisplayName("<SSM7> Closing already-closed session returns 400/409")
    void ssm7_closeAlreadyClosedSessionRejected() throws Exception {
        RestaurantTable table = createFreshTable("IT_S7");
        String token = serviceToken();
        MvcResult opened = mockMvc.perform(post("/api/sessions/tables/" + table.getId() + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        long sessionId = objectMapper.readTree(opened.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/sessions/" + sessionId + "/close")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/sessions/" + sessionId + "/close")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("<SSM8> SERVICE_STAFF transfers active session to empty target table")
    void ssm8_transferSessionSuccess() throws Exception {
        RestaurantTable from = createFreshTable("IT_SF8");
        RestaurantTable to = createFreshTable("IT_ST8");
        String token = serviceToken();
        MvcResult opened = mockMvc.perform(post("/api/sessions/tables/" + from.getId() + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        long sessionId = objectMapper.readTree(opened.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/sessions/" + sessionId + "/transfer")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"toTableId\":%d}", to.getId())))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<SSM9> Transferring session to occupied table fails (400/409)")
    void ssm9_transferToOccupiedTableRejected() throws Exception {
        RestaurantTable from = createFreshTable("IT_SF9");
        RestaurantTable occupied = createFreshTable("IT_SO9");
        String token = serviceToken();
        MvcResult s1 = mockMvc.perform(post("/api/sessions/tables/" + from.getId() + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        mockMvc.perform(post("/api/sessions/tables/" + occupied.getId() + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated());
        long sessionId = objectMapper.readTree(s1.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/sessions/" + sessionId + "/transfer")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"toTableId\":%d}", occupied.getId())))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("<SSM10> SERVICE_STAFF retrieves session transfer history")
    void ssm10_getTransferHistory() throws Exception {
        RestaurantTable from = createFreshTable("IT_SF10");
        RestaurantTable to = createFreshTable("IT_ST10");
        String token = serviceToken();
        MvcResult opened = mockMvc.perform(post("/api/sessions/tables/" + from.getId() + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        long sessionId = objectMapper.readTree(opened.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/sessions/" + sessionId + "/transfer")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"toTableId\":%d}", to.getId())))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/sessions/" + sessionId + "/transfers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("<SSM11> SERVICE_STAFF lists sessions with status filter and pagination")
    void ssm11_listSessions() throws Exception {
        mockMvc.perform(get("/api/sessions?status=ACTIVE&page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("<SSM12> TABLE_ACCOUNT calls staff for own table T01")
    void ssm12_callStaffOwnTable() throws Exception {
        RestaurantTable table1 = tableRepository.findByTableCode("T01").orElseThrow();
        mockMvc.perform(post("/api/tables/" + table1.getId() + "/call-staff")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<SSM13> SERVICE_STAFF acknowledges staff call")
    void ssm13_acknowledgeStaffCall() throws Exception {
        RestaurantTable table1 = tableRepository.findByTableCode("T01").orElseThrow();
        mockMvc.perform(post("/api/tables/" + table1.getId() + "/call-staff/acknowledge?requestId=req-it-13")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<SSM14> TABLE_ACCOUNT T01 forbidden from calling staff for another table (403)")
    void ssm14_tableAccountForbiddenCallOtherTable() throws Exception {
        RestaurantTable table2 = tableRepository.findByTableCode("T02").orElseThrow();
        mockMvc.perform(post("/api/tables/" + table2.getId() + "/call-staff")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("<SSM15> KITCHEN_STAFF forbidden from opening service session (403)")
    void ssm15_kitchenStaffForbiddenOpenSession() throws Exception {
        RestaurantTable table = createFreshTable("IT_S15");
        mockMvc.perform(post("/api/sessions/tables/" + table.getId() + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken()))
                .andExpect(status().isForbidden());
    }
}
