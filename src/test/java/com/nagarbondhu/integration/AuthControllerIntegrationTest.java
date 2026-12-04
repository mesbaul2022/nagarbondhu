package com.nagarbondhu.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.nagarbondhu.dto.request.LoginRequest;
import com.nagarbondhu.dto.request.RefreshTokenRequest;
import com.nagarbondhu.dto.request.RegisterRequest;
import com.nagarbondhu.entity.Role;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.RoleName;
import com.nagarbondhu.repository.RoleRepository;
import com.nagarbondhu.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MvcResult;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void registerLoginRefreshLogout_fullFlowReturnsExpectedStatuses() throws Exception {
        String email = "auth.it." + UUID.randomUUID().toString().substring(0, 8) + "@nagarbondhu.gov.bd";
        RegisterRequest registerRequest = RegisterRequest.builder()
                .name("Integration Resident")
                .email(email)
                .password("Resident@123")
                .phone("+880-1711-223344")
                .build();

        // 1. Register -> 201 Created
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken", notNullValue()))
                .andExpect(jsonPath("$.refreshToken", notNullValue()))
                .andExpect(jsonPath("$.roles", hasItem("BUYER")));

        // 2. Login -> 200 OK
        LoginRequest loginRequest = LoginRequest.builder()
                .email(email)
                .password("Resident@123")
                .build();

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", notNullValue()))
                .andExpect(jsonPath("$.refreshToken", notNullValue()))
                .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String refreshToken = loginJson.get("refreshToken").asText();

        // 3. Refresh -> 200 OK (rotates refresh token)
        RefreshTokenRequest refreshRequest = RefreshTokenRequest.builder()
                .refreshToken(refreshToken)
                .build();

        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(refreshRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", notNullValue()))
                .andExpect(jsonPath("$.refreshToken", notNullValue()))
                .andReturn();

        JsonNode refreshJson = objectMapper.readTree(refreshResult.getResponse().getContentAsString());
        String rotatedAccessToken = refreshJson.get("accessToken").asText();
        String rotatedRefreshToken = refreshJson.get("refreshToken").asText();

        // 4. Logout -> 204 No Content
        RefreshTokenRequest logoutRequest = RefreshTokenRequest.builder()
                .refreshToken(rotatedRefreshToken)
                .build();

        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + rotatedAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(logoutRequest)))
                .andExpect(status().isNoContent());

        // Revoked refresh token cannot be reused -> 401 Unauthorized
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(logoutRequest)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_wrongPassword_returns401Unauthorized() throws Exception {
        LoginRequest invalidLogin = LoginRequest.builder()
                .email("resident@nagarbondhu.gov.bd")
                .password("WrongPassword@999")
                .build();

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidLogin)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_blockedUser_isRejected() throws Exception {
        String blockedEmail = "blocked." + UUID.randomUUID().toString().substring(0, 8) + "@nagarbondhu.gov.bd";
        Role buyerRole = roleRepository.findByName(RoleName.BUYER).orElseThrow();

        userRepository.save(User.builder()
                .name("Blocked Resident")
                .email(blockedEmail)
                .password(passwordEncoder.encode("Blocked@123"))
                .phone("+880-1700-999999")
                .active(false)
                .roles(new HashSet<>(Set.of(buyerRole)))
                .build());

        LoginRequest blockedLogin = LoginRequest.builder()
                .email(blockedEmail)
                .password("Blocked@123")
                .build();

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blockedLogin)))
                .andExpect(status().is(anyOf(is(401), is(403))));
    }
}
