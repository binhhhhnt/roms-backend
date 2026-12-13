package com.roms.integration;

import com.fasterxml.jackson.databind.JsonNode;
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

import java.math.BigDecimal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BillingPaymentIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private RestaurantTableRepository tableRepository;

    @Autowired
    private AreaRepository areaRepository;

    private long openSessionWithServedOrder(String staffToken) throws Exception {
        Area area = areaRepository.findAll().stream().findFirst().orElseThrow();
        RestaurantTable freshTable = tableRepository.save(RestaurantTable.builder()
                .tableCode("IT_BILL_" + System.nanoTime() % 100000)
                .capacity(4)
                .area(area)
                .isActive(true)
                .build());

        MvcResult sessionRes = mockMvc.perform(post("/api/sessions/tables/" + freshTable.getId() + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isCreated())
                .andReturn();
        long sessionId = objectMapper.readTree(sessionRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        MvcResult orderRes = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"sessionId\":%d,\"items\":[{\"menuItemId\":1,\"quantity\":1}]}", sessionId)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode orderData = objectMapper.readTree(orderRes.getResponse().getContentAsString()).path("data");
        long orderId = orderData.path("id").asLong();
        long itemId = orderData.path("items").get(0).path("id").asLong();

        String kitchen = kitchenToken();
        mockMvc.perform(post("/api/kitchen/orders/" + orderId + "/cook-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchen))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/kitchen/orders/" + orderId + "/ready-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchen))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/orders/" + orderId + "/items/" + itemId + "/complete")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk());

        return sessionId;
    }

    private BigDecimal getAmountBeforeDiscount(String staffToken, long sessionId) throws Exception {
        MvcResult previewRes = mockMvc.perform(get("/api/bills/sessions/" + sessionId + "/preview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(previewRes.getResponse().getContentAsString())
                .path("data").path("amountBeforeDiscount").decimalValue();
    }

    @Test
    @DisplayName("<BM1> SERVICE_STAFF previews bill for active session with served items")
    void bm1_previewBill() throws Exception {
        String staff = serviceToken();
        long sessionId = openSessionWithServedOrder(staff);

        mockMvc.perform(get("/api/bills/sessions/" + sessionId + "/preview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sessionId").value(sessionId))
                .andExpect(jsonPath("$.data.amountBeforeDiscount").isNumber());
    }

    @Test
    @DisplayName("<BM2> Previewing bill for non-existent session returns 404")
    void bm2_previewNonExistentSession404() throws Exception {
        mockMvc.perform(get("/api/bills/sessions/999999/preview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("<BM3> SERVICE_STAFF checks out bill with CASH payment")
    void bm3_checkoutCash() throws Exception {
        String staff = serviceToken();
        long sessionId = openSessionWithServedOrder(staff);
        BigDecimal total = getAmountBeforeDiscount(staff, sessionId);

        mockMvc.perform(post("/api/bills/sessions/" + sessionId + "/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"payments\":[{\"paymentMethod\":\"CASH\",\"amount\":%s}]}", total.toPlainString())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.billCode").isNotEmpty());
    }

    @Test
    @DisplayName("<BM4> SERVICE_STAFF checks out bill with split payment (CASH + BANK_TRANSFER)")
    void bm4_checkoutSplitPayment() throws Exception {
        String staff = serviceToken();
        long sessionId = openSessionWithServedOrder(staff);
        BigDecimal total = getAmountBeforeDiscount(staff, sessionId);
        BigDecimal part1 = total.divide(BigDecimal.valueOf(2));
        BigDecimal part2 = total.subtract(part1);

        mockMvc.perform(post("/api/bills/sessions/" + sessionId + "/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"payments\":[{\"paymentMethod\":\"CASH\",\"amount\":%s},{\"paymentMethod\":\"BANK_TRANSFER\",\"amount\":%s}]}",
                                part1.toPlainString(), part2.toPlainString())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.billCode").isNotEmpty());
    }

    @Test
    @DisplayName("<BM5> Checkout fails when payment amount is less than total (400)")
    void bm5_insufficientPaymentRejected() throws Exception {
        String staff = serviceToken();
        long sessionId = openSessionWithServedOrder(staff);

        mockMvc.perform(post("/api/bills/sessions/" + sessionId + "/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payments\":[{\"paymentMethod\":\"CASH\",\"amount\":1}]}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("<BM6> Checkout with empty payments list fails validation (400)")
    void bm6_emptyPaymentsValidationFails() throws Exception {
        String staff = serviceToken();
        long sessionId = openSessionWithServedOrder(staff);

        mockMvc.perform(post("/api/bills/sessions/" + sessionId + "/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payments\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<BM7> Checking out an already checked-out session fails (409/400)")
    void bm7_doubleCheckoutRejected() throws Exception {
        String staff = serviceToken();
        long sessionId = openSessionWithServedOrder(staff);
        BigDecimal total = getAmountBeforeDiscount(staff, sessionId);
        String body = String.format("{\"payments\":[{\"paymentMethod\":\"CASH\",\"amount\":%s}]}", total.toPlainString());

        mockMvc.perform(post("/api/bills/sessions/" + sessionId + "/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/bills/sessions/" + sessionId + "/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("<BM8> SERVICE_STAFF retrieves bill by ID")
    void bm8_getBillById() throws Exception {
        String staff = serviceToken();
        long sessionId = openSessionWithServedOrder(staff);
        BigDecimal total = getAmountBeforeDiscount(staff, sessionId);

        MvcResult checkout = mockMvc.perform(post("/api/bills/sessions/" + sessionId + "/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"payments\":[{\"paymentMethod\":\"CASH\",\"amount\":%s}]}", total.toPlainString())))
                .andExpect(status().isCreated())
                .andReturn();
        long billId = objectMapper.readTree(checkout.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/bills/" + billId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(billId));
    }

    @Test
    @DisplayName("<BM9> Getting non-existent bill returns 404")
    void bm9_getNonExistentBill404() throws Exception {
        mockMvc.perform(get("/api/bills/999999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("<BM10> SERVICE_STAFF retrieves bill by sessionId")
    void bm10_getBillBySessionId() throws Exception {
        String staff = serviceToken();
        long sessionId = openSessionWithServedOrder(staff);
        BigDecimal total = getAmountBeforeDiscount(staff, sessionId);

        mockMvc.perform(post("/api/bills/sessions/" + sessionId + "/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"payments\":[{\"paymentMethod\":\"CASH\",\"amount\":%s}]}", total.toPlainString())))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/bills/sessions/" + sessionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.billCode").isNotEmpty());
    }

    @Test
    @DisplayName("<BM11> OWNER lists paginated bills")
    void bm11_ownerListsBills() throws Exception {
        mockMvc.perform(get("/api/bills?page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("<BM12> OWNER searches bills by keyword")
    void bm12_ownerSearchesBills() throws Exception {
        mockMvc.perform(get("/api/bills?search=BILL&page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("<BM13> SERVICE_STAFF is forbidden from listing all bills (403)")
    void bm13_serviceStaffForbiddenListBills() throws Exception {
        mockMvc.perform(get("/api/bills")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("<BM14> TABLE_ACCOUNT is forbidden from previewing bill (403)")
    void bm14_tableAccountForbiddenPreviewBill() throws Exception {
        mockMvc.perform(get("/api/bills/sessions/1/preview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tableT01Token()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("<BM15> KITCHEN_STAFF is forbidden from checking out bill (403)")
    void bm15_kitchenForbiddenCheckout() throws Exception {
        mockMvc.perform(post("/api/bills/sessions/1/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payments\":[{\"paymentMethod\":\"CASH\",\"amount\":100000}]}"))
                .andExpect(status().isForbidden());
    }
}
