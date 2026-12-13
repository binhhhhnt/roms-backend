package com.roms.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.roms.entity.RestaurantTable;
import com.roms.entity.ServiceSession;
import com.roms.entity.User;
import com.roms.enums.ServiceSessionStatus;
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

class KitchenManagementIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private RestaurantTableRepository tableRepository;

    @Autowired
    private ServiceSessionRepository sessionRepository;

    @Autowired
    private UserRepository userRepository;

    private ServiceSession activeSession;

    @BeforeEach
    void initSession() {
        RestaurantTable table1 = tableRepository.findByTableCode("T01").orElseThrow();
        User owner = userRepository.findByUsername("owner").orElseThrow();
        activeSession = sessionRepository.findByTableIdAndStatus(table1.getId(), ServiceSessionStatus.ACTIVE)
                .orElseGet(() -> sessionRepository.save(ServiceSession.builder()
                        .table(table1)
                        .openedBy(owner)
                        .status(ServiceSessionStatus.ACTIVE)
                        .build()));
    }

    private JsonNode createOrder() throws Exception {
        String body = String.format("{\"sessionId\":%d,\"items\":[{\"menuItemId\":1,\"quantity\":1}]}", activeSession.getId());
        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    @Test
    @DisplayName("<KM1> KITCHEN_STAFF views kitchen order queue")
    void km1_viewKitchenQueue() throws Exception {
        createOrder();
        mockMvc.perform(get("/api/kitchen/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("<KM2> KITCHEN_STAFF views kitchen order detail by ID")
    void km2_viewKitchenOrderDetail() throws Exception {
        long orderId = createOrder().path("id").asLong();
        mockMvc.perform(get("/api/kitchen/orders/" + orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(orderId));
    }

    @Test
    @DisplayName("<KM3> Viewing non-existent kitchen order returns 404")
    void km3_viewNonExistentKitchenOrder404() throws Exception {
        mockMvc.perform(get("/api/kitchen/orders/999999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("<KM4> KITCHEN_STAFF accepts a PENDING order")
    void km4_acceptOrder() throws Exception {
        long orderId = createOrder().path("id").asLong();
        mockMvc.perform(post("/api/kitchen/orders/" + orderId + "/accept")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<KM5> Accepting non-existent kitchen order returns 404")
    void km5_acceptNonExistentOrder404() throws Exception {
        mockMvc.perform(post("/api/kitchen/orders/999999/accept")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("<KM6> KITCHEN_STAFF runs cook-all on order")
    void km6_cookAllOrder() throws Exception {
        long orderId = createOrder().path("id").asLong();
        mockMvc.perform(post("/api/kitchen/orders/" + orderId + "/cook-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<KM7> KITCHEN_STAFF runs ready-all after cook-all")
    void km7_readyAllOrder() throws Exception {
        long orderId = createOrder().path("id").asLong();
        String kitchen = kitchenToken();
        mockMvc.perform(post("/api/kitchen/orders/" + orderId + "/cook-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchen))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/kitchen/orders/" + orderId + "/ready-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchen))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<KM8> KITCHEN_STAFF updates single item status PENDING -> COOKING")
    void km8_updateItemToCooking() throws Exception {
        JsonNode order = createOrder();
        long orderId = order.path("id").asLong();
        long itemId = order.path("items").get(0).path("id").asLong();

        mockMvc.perform(patch("/api/kitchen/orders/" + orderId + "/items/" + itemId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COOKING\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<KM9> KITCHEN_STAFF updates single item status COOKING -> READY")
    void km9_updateItemToReady() throws Exception {
        JsonNode order = createOrder();
        long orderId = order.path("id").asLong();
        long itemId = order.path("items").get(0).path("id").asLong();
        String kitchen = kitchenToken();

        mockMvc.perform(patch("/api/kitchen/orders/" + orderId + "/items/" + itemId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchen)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COOKING\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/kitchen/orders/" + orderId + "/items/" + itemId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchen)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"READY\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<KM10> Updating item with null status fails validation (400)")
    void km10_updateItemNullStatusFails() throws Exception {
        JsonNode order = createOrder();
        long orderId = order.path("id").asLong();
        long itemId = order.path("items").get(0).path("id").asLong();

        mockMvc.perform(patch("/api/kitchen/orders/" + orderId + "/items/" + itemId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<KM11> OWNER can view kitchen order queue")
    void km11_ownerViewsKitchenQueue() throws Exception {
        mockMvc.perform(get("/api/kitchen/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<KM12> OWNER can accept a kitchen order")
    void km12_ownerAcceptsKitchenOrder() throws Exception {
        long orderId = createOrder().path("id").asLong();
        mockMvc.perform(post("/api/kitchen/orders/" + orderId + "/accept")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<KM13> TABLE_ACCOUNT is forbidden from accessing kitchen queue (403)")
    void km13_tableAccountForbiddenKitchen() throws Exception {
        mockMvc.perform(get("/api/kitchen/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("<KM14> TABLE_ACCOUNT is forbidden from updating kitchen item status (403)")
    void km14_tableAccountForbiddenUpdateItemStatus() throws Exception {
        JsonNode order = createOrder();
        long orderId = order.path("id").asLong();
        long itemId = order.path("items").get(0).path("id").asLong();

        mockMvc.perform(patch("/api/kitchen/orders/" + orderId + "/items/" + itemId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COOKING\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("<KM15> INVENTORY_STAFF is forbidden from accessing kitchen queue (403)")
    void km15_inventoryStaffForbiddenKitchen() throws Exception {
        mockMvc.perform(get("/api/kitchen/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken()))
                .andExpect(status().isForbidden());
    }
}
