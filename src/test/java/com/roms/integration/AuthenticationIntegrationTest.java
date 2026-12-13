package com.roms.integration;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthenticationIntegrationTest extends BaseIntegrationTest {

    private static final Pattern COOKIE_PATTERN = Pattern.compile("refreshToken=([^;]+);");

    private String extractRefreshCookie(String setCookieHeader) {
        assertThat(setCookieHeader).isNotNull();
        Matcher matcher = COOKIE_PATTERN.matcher(setCookieHeader);
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    @Test
    @DisplayName("<AT1> Login with valid OWNER credentials returns JWT and refresh cookie")
    void at1_loginOwnerSuccess() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"owner\",\"password\":\"Password@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andReturn();

        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE))
                .contains("refreshToken=").contains("HttpOnly");
    }

    @Test
    @DisplayName("<AT2> Login with valid SERVICE_STAFF credentials returns accessToken")
    void at2_loginServiceStaffSuccess() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"service01\",\"password\":\"Password@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());
    }

    @Test
    @DisplayName("<AT3> TABLE_ACCOUNT new login revokes previous refresh token session")
    void at3_tableAccountRevokesPreviousSession() throws Exception {
        MvcResult first = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"table_t01\",\"password\":\"Password@123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String cookie1 = extractRefreshCookie(first.getResponse().getHeader(HttpHeaders.SET_COOKIE));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"table_t01\",\"password\":\"Password@123\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(new Cookie("refreshToken", cookie1)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("<AT4> Login with wrong password returns 401 Unauthorized")
    void at4_loginWrongPasswordFails() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"owner\",\"password\":\"WrongPass123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("<AT5> Login with non-existent username returns 401 Unauthorized")
    void at5_loginNonExistentUserFails() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ghost_user_999\",\"password\":\"Password@123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("<AT6> Login with blank username or password fails validation (400)")
    void at6_loginBlankCredentialsValidation() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("<AT7> Login with deactivated user returns 401/403")
    void at7_loginDeactivatedUserFails() throws Exception {
        String owner = ownerToken();
        MvcResult created = mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "it_inactive_auth",
                                    "password": "Password@123",
                                    "fullName": "Inactive User",
                                    "email": "it_inactive_auth@roms.vn",
                                    "role": "SERVICE_STAFF"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long id = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/users/" + id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"it_inactive_auth\",\"password\":\"Password@123\"}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("<AT8> GET /api/auth/me with valid Bearer token returns current user profile")
    void at8_getCurrentUserProfile() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("owner"))
                .andExpect(jsonPath("$.data.role").value("OWNER"));
    }

    @Test
    @DisplayName("<AT9> Access protected endpoint without token returns 401 Unauthorized")
    void at9_accessWithoutTokenUnauthorized() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("<AT10> Access protected endpoint with malformed Bearer token returns 401")
    void at10_accessWithMalformedTokenUnauthorized() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("<AT11> Refresh token rotates new access token")
    void at11_refreshTokenRotation() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"service01\",\"password\":\"Password@123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String refreshToken = extractRefreshCookie(loginResult.getResponse().getHeader(HttpHeaders.SET_COOKIE));

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(new Cookie("refreshToken", refreshToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());
    }

    @Test
    @DisplayName("<AT12> Reusing already-rotated refresh token returns 401")
    void at12_reusedRefreshTokenRejected() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"kitchen01\",\"password\":\"Password@123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String oldCookie = extractRefreshCookie(loginResult.getResponse().getHeader(HttpHeaders.SET_COOKIE));

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(new Cookie("refreshToken", oldCookie)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(new Cookie("refreshToken", oldCookie)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("<AT13> Refresh without cookie returns 401")
    void at13_refreshWithoutCookieFails() throws Exception {
        mockMvc.perform(post("/api/auth/refresh"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("<AT14> Logout revokes refresh token so subsequent refresh returns 401")
    void at14_logoutRevokesRefreshToken() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"service02\",\"password\":\"Password@123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String accessToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
        String refreshToken = extractRefreshCookie(loginResult.getResponse().getHeader(HttpHeaders.SET_COOKIE));

        mockMvc.perform(post("/api/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .cookie(new Cookie("refreshToken", refreshToken)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(new Cookie("refreshToken", refreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("<AT15> Verify OTP with invalid code returns 400")
    void at15_verifyInvalidOtpFails() throws Exception {
        mockMvc.perform(post("/api/auth/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"owner@roms.vn\",\"otp\":\"000000\"}"))
                .andExpect(status().is4xxClientError());
    }
}
