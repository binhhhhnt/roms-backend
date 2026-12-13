package com.roms.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InventoryPurchaseExpenseIntegrationTest extends BaseIntegrationTest {

    private long createIngredient(String token, String name) throws Exception {
        MvcResult ingRes = mockMvc.perform(post("/api/ingredients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"name\":\"%s\",\"unit\":\"kg\",\"minimumStock\":5}", name)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(ingRes.getResponse().getContentAsString()).path("data").path("id").asLong();
    }

    @Test
    @DisplayName("<IPEM1> INVENTORY_STAFF creates Purchase and increases ingredient stock")
    void ipem1_createPurchaseIncreasesStock() throws Exception {
        String token = inventoryToken();
        long ingId = createIngredient(token, "IT Purchase Flour");

        mockMvc.perform(post("/api/purchases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"purchaseDate\":\"2026-11-28\",\"note\":\"IT purchase\",\"items\":[{\"ingredientId\":%d,\"quantity\":10,\"unitPrice\":25000}]}", ingId)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/ingredients/" + ingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStock").value(10));
    }

    @Test
    @DisplayName("<IPEM2> Creating Purchase with empty items fails validation (400)")
    void ipem2_createPurchaseEmptyItemsFails() throws Exception {
        mockMvc.perform(post("/api/purchases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"purchaseDate\":\"2026-11-28\",\"items\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<IPEM3> INVENTORY_STAFF retrieves Purchase by ID")
    void ipem3_getPurchaseById() throws Exception {
        String token = inventoryToken();
        long ingId = createIngredient(token, "IT Purchase Rice");
        MvcResult created = mockMvc.perform(post("/api/purchases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"purchaseDate\":\"2026-11-28\",\"items\":[{\"ingredientId\":%d,\"quantity\":5,\"unitPrice\":20000}]}", ingId)))
                .andExpect(status().isCreated())
                .andReturn();
        long purchaseId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/purchases/" + purchaseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(purchaseId));
    }

    @Test
    @DisplayName("<IPEM4> INVENTORY_STAFF lists purchases paginated")
    void ipem4_listPurchases() throws Exception {
        mockMvc.perform(get("/api/purchases?page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("<IPEM5> INVENTORY_STAFF creates InventoryCheck with stock discrepancy")
    void ipem5_createInventoryCheck() throws Exception {
        String token = inventoryToken();
        long ingId = createIngredient(token, "IT Check Sugar");

        mockMvc.perform(post("/api/inventory-checks")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"note\":\"Kiểm kê\",\"items\":[{\"ingredientId\":%d,\"actualQuantity\":4.5,\"reason\":\"Kiểm đếm thực tế\"}]}", ingId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("<IPEM6> Creating InventoryCheck with negative actualQuantity fails validation (400)")
    void ipem6_createInventoryCheckNegativeQtyFails() throws Exception {
        String token = inventoryToken();
        long ingId = createIngredient(token, "IT Check Neg");

        mockMvc.perform(post("/api/inventory-checks")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"items\":[{\"ingredientId\":%d,\"actualQuantity\":-1}]}", ingId)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<IPEM7> INVENTORY_STAFF retrieves InventoryCheck by ID")
    void ipem7_getInventoryCheckById() throws Exception {
        String token = inventoryToken();
        long ingId = createIngredient(token, "IT Check Salt");
        MvcResult created = mockMvc.perform(post("/api/inventory-checks")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"note\":\"Check\",\"items\":[{\"ingredientId\":%d,\"actualQuantity\":2}]}", ingId)))
                .andExpect(status().isCreated())
                .andReturn();
        long checkId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/inventory-checks/" + checkId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(checkId));
    }

    @Test
    @DisplayName("<IPEM8> INVENTORY_STAFF lists inventory checks paginated")
    void ipem8_listInventoryChecks() throws Exception {
        mockMvc.perform(get("/api/inventory-checks?page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("<IPEM9> OWNER creates an Expense")
    void ipem9_createExpense() throws Exception {
        mockMvc.perform(post("/api/expenses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "IT Electricity Bill",
                                    "amount": 1500000,
                                    "expenseDate": "2026-11-28",
                                    "note": "Monthly bill"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("IT Electricity Bill"));
    }

    @Test
    @DisplayName("<IPEM10> Creating Expense with negative amount fails validation (400)")
    void ipem10_createExpenseNegativeAmountFails() throws Exception {
        mockMvc.perform(post("/api/expenses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Bad Expense",
                                    "amount": -5000,
                                    "expenseDate": "2026-11-28"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<IPEM11> OWNER updates an Expense")
    void ipem11_updateExpense() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/expenses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Water Bill\",\"amount\":500000,\"expenseDate\":\"2026-11-28\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long expenseId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(put("/api/expenses/" + expenseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Water Bill V2\",\"amount\":550000,\"expenseDate\":\"2026-11-28\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("IT Water Bill V2"));
    }

    @Test
    @DisplayName("<IPEM12> OWNER gets Expense by ID and lists Expenses paginated")
    void ipem12_getAndListExpenses() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/expenses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Internet\",\"amount\":300000,\"expenseDate\":\"2026-11-28\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long expenseId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/expenses/" + expenseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(expenseId));

        mockMvc.perform(get("/api/expenses?page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("<IPEM13> OWNER cancels an Expense with cancelReason")
    void ipem13_cancelExpense() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/expenses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Cancel Target\",\"amount\":200000,\"expenseDate\":\"2026-11-28\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long expenseId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/expenses/" + expenseId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cancelReason\":\"Nhập nhầm\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("<IPEM14> Cancelling Expense with blank cancelReason fails validation (400)")
    void ipem14_cancelExpenseBlankReasonFails() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/expenses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"IT Cancel Blank\",\"amount\":200000,\"expenseDate\":\"2026-11-28\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long expenseId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/expenses/" + expenseId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cancelReason\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<IPEM15> TABLE_ACCOUNT is forbidden from accessing Purchase or Expense (403)")
    void ipem15_tableAccountForbiddenPurchaseAndExpense() throws Exception {
        String table = tableT01Token();
        mockMvc.perform(get("/api/purchases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + table))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/expenses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + table))
                .andExpect(status().isForbidden());
    }
}
