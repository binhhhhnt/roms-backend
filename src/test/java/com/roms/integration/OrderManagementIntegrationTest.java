package com.roms.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.roms.entity.Area;
import com.roms.entity.RestaurantTable;
import com.roms.entity.ServiceSession;
import com.roms.entity.User;
import com.roms.enums.ServiceSessionStatus;
import com.roms.repository.AreaRepository;
import com.roms.repository.RestaurantTableRepository;
import com.roms.repository.ServiceSessionRepository;
import com.roms.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderManagementIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private RestaurantTableRepository tableRepository;

    @Autowired
    private ServiceSessionRepository sessionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AreaRepository areaRepository;

    private ServiceSession activeSessionT01;

    @BeforeEach
    void initSession() {
        RestaurantTable table1 = tableRepository.findByTableCode("T01").orElseThrow();
        User owner = userRepository.findByUsername("owner").orElseThrow();
        activeSessionT01 = sessionRepository.findByTableIdAndStatus(table1.getId(), ServiceSessionStatus.ACTIVE)
                .orElseGet(() -> sessionRepository.save(ServiceSession.builder()
                        .table(table1)
                        .openedBy(owner)
                        .status(ServiceSessionStatus.ACTIVE)
                        .build()));
    }

    @Test
    @DisplayName("<OM1> TABLE_ACCOUNT creates order for its own active session")
    void om1_tableAccountCreatesOrder() throws Exception {
        String body = String.format("{\"sessionId\":%d,\"items\":[{\"menuItemId\":1,\"quantity\":1}]}", activeSessionT01.getId());
        mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    @DisplayName("<OM2> SERVICE_STAFF creates order for an active session")
    void om2_serviceStaffCreatesOrder() throws Exception {
        String body = String.format("{\"sessionId\":%d,\"items\":[{\"menuItemId\":1,\"quantity\":2}]}", activeSessionT01.getId());
        mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    @DisplayName("<OM3> Creating order with empty items list fails validation (400)")
    void om3_emptyItemsValidationFails() throws Exception {
        String body = String.format("{\"sessionId\":%d,\"items\":[]}", activeSessionT01.getId());
        mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<OM4> Creating order with item quantity <= 0 fails validation (400)")
    void om4_zeroQuantityValidationFails() throws Exception {
        String body = String.format("{\"sessionId\":%d,\"items\":[{\"menuItemId\":1,\"quantity\":0}]}", activeSessionT01.getId());
        mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<OM5> Creating order for non-existent session returns 404")
    void om5_nonExistentSessionReturns404() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":999999,\"items\":[{\"menuItemId\":1,\"quantity\":1}]}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("<OM6> Creating order on a CLOSED session fails (400/409)")
    void om6_closedSessionOrderRejected() throws Exception {
        Area area = areaRepository.findAll().stream().findFirst().orElseThrow();
        RestaurantTable freshTable = tableRepository.save(RestaurantTable.builder()
                .tableCode("IT_OM_CL").capacity(4).area(area).isActive(true).build());
        String staff = serviceToken();
        MvcResult opened = mockMvc.perform(post("/api/sessions/tables/" + freshTable.getId() + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff))
                .andExpect(status().isCreated())
                .andReturn();
        long closedSid = objectMapper.readTree(opened.getResponse().getContentAsString()).path("data").path("id").asLong();
        mockMvc.perform(post("/api/sessions/" + closedSid + "/close")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"sessionId\":%d,\"items\":[{\"menuItemId\":1,\"quantity\":1}]}", closedSid)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("<OM7> TABLE_ACCOUNT T01 is forbidden from creating order for another table session (403)")
    void om7_tableAccountForbiddenOtherTableSession() throws Exception {
        Area area = areaRepository.findAll().stream().findFirst().orElseThrow();
        RestaurantTable otherTable = tableRepository.save(RestaurantTable.builder()
                .tableCode("IT_OM_OT").capacity(4).area(area).isActive(true).build());
        MvcResult opened = mockMvc.perform(post("/api/sessions/tables/" + otherTable.getId() + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isCreated())
                .andReturn();
        long otherSid = objectMapper.readTree(opened.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"sessionId\":%d,\"items\":[{\"menuItemId\":1,\"quantity\":1}]}", otherSid)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("<OM8> SERVICE_STAFF retrieves order detail by ID")
    void om8_getOrderById() throws Exception {
        String staff = serviceToken();
        MvcResult created = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"sessionId\":%d,\"items\":[{\"menuItemId\":1,\"quantity\":1}]}", activeSessionT01.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/orders/" + orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(orderId));
    }

    @Test
    @DisplayName("<OM9> Getting non-existent order returns 404")
    void om9_getNonExistentOrder404() throws Exception {
        mockMvc.perform(get("/api/orders/999999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("<OM10> SERVICE_STAFF lists orders paginated")
    void om10_listOrdersPaged() throws Exception {
        mockMvc.perform(get("/api/orders/paged?page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("<OM11> SERVICE_STAFF lists orders filtered by sessionId")
    void om11_listOrdersBySession() throws Exception {
        mockMvc.perform(get("/api/orders?sessionId=" + activeSessionT01.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("<OM12> SERVICE_STAFF cancels a single order item")
    void om12_cancelOrderItem() throws Exception {
        String staff = serviceToken();
        MvcResult created = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"sessionId\":%d,\"items\":[{\"menuItemId\":1,\"quantity\":1},{\"menuItemId\":2,\"quantity\":1}]}", activeSessionT01.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode data = objectMapper.readTree(created.getResponse().getContentAsString()).path("data");
        long orderId = data.path("id").asLong();
        long itemId = data.path("items").get(0).path("id").asLong();

        mockMvc.perform(post("/api/orders/" + orderId + "/items/" + itemId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Khách đổi món\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<OM13> SERVICE_STAFF cancels entire PENDING order")
    void om13_cancelEntireOrder() throws Exception {
        String staff = serviceToken();
        MvcResult created = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"sessionId\":%d,\"items\":[{\"menuItemId\":1,\"quantity\":1}]}", activeSessionT01.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/orders/" + orderId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Khách hủy đơn\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("<OM14> Cancelling an already CANCELLED order fails (400/409)")
    void om14_cancelAlreadyCancelledOrderRejected() throws Exception {
        String staff = serviceToken();
        MvcResult created = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"sessionId\":%d,\"items\":[{\"menuItemId\":1,\"quantity\":1}]}", activeSessionT01.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/orders/" + orderId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Cancel 1\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/orders/" + orderId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Cancel 2\"}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("<OM15> KITCHEN_STAFF is forbidden from creating an order (403)")
    void om15_kitchenForbiddenCreateOrder() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"sessionId\":%d,\"items\":[{\"menuItemId\":1,\"quantity\":1}]}", activeSessionT01.getId())))
                .andExpect(status().isForbidden());
    }
}
