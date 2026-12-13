package com.roms.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserManagementIntegrationTest extends BaseIntegrationTest {

    @Test
    @DisplayName("<UM1> OWNER lists users with pagination")
    void um1_ownerListsUsers() throws Exception {
        mockMvc.perform(get("/api/users?page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.totalElements").isNumber());
    }

    @Test
    @DisplayName("<UM2> OWNER filters users by role SERVICE_STAFF")
    void um2_ownerFiltersUsersByRole() throws Exception {
        mockMvc.perform(get("/api/users?role=SERVICE_STAFF")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("<UM3> OWNER searches users by keyword 'service01'")
    void um3_ownerSearchesUsers() throws Exception {
        mockMvc.perform(get("/api/users?search=service01")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].username").value("service01"));
    }

    @Test
    @DisplayName("<UM4> SERVICE_STAFF is forbidden from listing users (403)")
    void um4_serviceStaffForbiddenListUsers() throws Exception {
        mockMvc.perform(get("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("<UM5> OWNER creates new SERVICE_STAFF user and retrieves by ID")
    void um5_ownerCreatesAndGetsUser() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "it_staff_01",
                                    "password": "Password@123",
                                    "fullName": "Integration Staff",
                                    "email": "it_staff_01@roms.vn",
                                    "role": "SERVICE_STAFF"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.username").value("it_staff_01"))
                .andReturn();

        long userId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(get("/api/users/" + userId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Integration Staff"));
    }

    @Test
    @DisplayName("<UM6> Creating user with duplicate username returns 409/400")
    void um6_createDuplicateUsernameRejected() throws Exception {
        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "service01",
                                    "password": "Password@123",
                                    "fullName": "Dup User",
                                    "email": "dup_service01@roms.vn",
                                    "role": "SERVICE_STAFF"
                                }
                                """))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("<UM7> Creating user with blank username fails validation (400)")
    void um7_createUserBlankUsernameValidation() throws Exception {
        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "",
                                    "password": "123",
                                    "fullName": "Invalid",
                                    "role": "SERVICE_STAFF"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<UM8> Creating TABLE_ACCOUNT without tableId fails business validation (400)")
    void um8_createTableAccountWithoutTableIdRejected() throws Exception {
        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "it_table_no_id",
                                    "password": "Password@123",
                                    "fullName": "Table No Id",
                                    "role": "TABLE_ACCOUNT"
                                }
                                """))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("<UM9> OWNER updates user profile fields")
    void um9_ownerUpdatesUser() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "it_staff_02",
                                    "password": "Password@123",
                                    "fullName": "Before Update",
                                    "email": "it_staff_02@roms.vn",
                                    "role": "KITCHEN_STAFF"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        long userId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(put("/api/users/" + userId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "fullName": "After Update",
                                    "email": "it_staff_02_updated@roms.vn",
                                    "role": "KITCHEN_STAFF"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("After Update"));
    }

    @Test
    @DisplayName("<UM10> Getting non-existent user returns 404")
    void um10_getNonExistentUserReturns404() throws Exception {
        mockMvc.perform(get("/api/users/999999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("<UM11> OWNER deactivates user active status")
    void um11_ownerDeactivatesUser() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "it_staff_deact",
                                    "password": "Password@123",
                                    "fullName": "Deact Staff",
                                    "email": "it_staff_deact@roms.vn",
                                    "role": "INVENTORY_STAFF"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long userId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(patch("/api/users/" + userId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(false));
    }

    @Test
    @DisplayName("<UM12> OWNER reactivates deactivated user")
    void um12_ownerReactivatesUser() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "it_staff_react",
                                    "password": "Password@123",
                                    "fullName": "React Staff",
                                    "email": "it_staff_react@roms.vn",
                                    "role": "INVENTORY_STAFF"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long userId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(patch("/api/users/" + userId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/users/" + userId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(true));
    }

    @Test
    @DisplayName("<UM13> OWNER soft-deletes user")
    void um13_ownerSoftDeletesUser() throws Exception {
        String token = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "it_staff_03",
                                    "password": "Password@123",
                                    "fullName": "Temp Staff",
                                    "email": "it_staff_03@roms.vn",
                                    "role": "INVENTORY_STAFF"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long userId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(delete("/api/users/" + userId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("<UM14> Authenticated staff views own profile via /api/users/me/profile")
    void um14_staffViewsOwnProfile() throws Exception {
        mockMvc.perform(get("/api/users/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("service01"));
    }

    @Test
    @DisplayName("<UM15> Authenticated staff updates own profile via /api/users/me/profile")
    void um15_staffUpdatesOwnProfile() throws Exception {
        mockMvc.perform(put("/api/users/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Thu Ngan Updated\",\"email\":\"service01@roms.vn\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Thu Ngan Updated"));
    }
}
