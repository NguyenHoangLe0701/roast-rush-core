package com.roastrush.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.roastrush.auth.application.dto.*;
import com.roastrush.auth.application.service.AuthApplicationService;
import com.roastrush.auth.domain.model.AccountStatus;
import com.roastrush.auth.domain.model.MemberTier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthApplicationService authApplicationService;

    private static final String INTERNAL_SECRET = "roastrush-local-internal-dev";

    private String loginAndGetJwt(String email, String password) throws Exception {
        LoginRequest loginReq = LoginRequest.builder()
                .email(email)
                .password(password)
                .build();
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .at("/data/accessToken")
                .asText();
    }

    @Test
    @DisplayName("1. Register new user returns JWT and syncs user into Admin Customer CRM list")
    void registerNewUser_returnsJwtAndAppearsInAdminCustomers() throws Exception {
        String email = "newbarista@roastrush.vn";
        RegisterRequest registerReq = RegisterRequest.builder()
                .fullName("Phạm Barista Mới")
                .email(email)
                .phone("0901222333")
                .password("roast2026")
                .build();

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken", notNullValue()))
                .andExpect(jsonPath("$.data.user.email").value(email))
                .andExpect(jsonPath("$.data.user.memberTier").value("MEMBER"));

        String adminJwt = loginAndGetJwt("admin@roastrush.vn", "admin123456");
        mockMvc.perform(get("/api/v1/admin/customers")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[?(@.email == '" + email + "')].name").exists());
    }

    @Test
    @DisplayName("2. Register duplicate email returns 409 Conflict with AUTH_EMAIL_ALREADY_EXISTS")
    void registerDuplicateEmail_returnsConflict() throws Exception {
        RegisterRequest duplicateReq = RegisterRequest.builder()
                .fullName("Duplicate User")
                .email("minhquan@roastrush.vn")
                .phone("0908123456")
                .password("Roast1234")
                .build();

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("AUTH_EMAIL_ALREADY_EXISTS"));
    }

    @Test
    @DisplayName("3. Login with seeded customer account succeeds and returns JWT")
    void loginSeededUser_returnsOkAndJwt() throws Exception {
        LoginRequest loginReq = LoginRequest.builder()
                .email("minhquan@roastrush.vn")
                .password("12345678")
                .build();

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken", notNullValue()))
                .andExpect(jsonPath("$.data.user.fullName").value("Nguyễn Minh Quân"));
    }

    @Test
    @DisplayName("4. Login with wrong password returns 401 Unauthorized")
    void loginWrongPassword_returnsUnauthorized() throws Exception {
        LoginRequest loginReq = LoginRequest.builder()
                .email("minhquan@roastrush.vn")
                .password("wrong-pass")
                .build();

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("AUTH_INVALID_CREDENTIALS"));
    }

    @Test
    @DisplayName("5. Locking customer in Admin CRM blocks subsequent login with 403 Forbidden")
    void lockCustomerThenLogin_returnsForbidden() throws Exception {
        String lockedEmail = "locktest@roastrush.vn";
        RegisterRequest registerReq = RegisterRequest.builder()
                .fullName("Khách Sắp Bị Khóa")
                .email(lockedEmail)
                .phone("0905556667")
                .password("secret123")
                .build();

        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String userId = regJson.at("/data/user/id").asText();

        UpdateTierStatusRequest lockReq = UpdateTierStatusRequest.builder()
                .tier(MemberTier.GOLD)
                .status(AccountStatus.LOCKED)
                .build();

        String adminJwt = loginAndGetJwt("admin@roastrush.vn", "admin123456");
        mockMvc.perform(patch("/api/v1/admin/customers/{id}/tier-status", userId)
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(lockReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("LOCKED"))
                .andExpect(jsonPath("$.data.tier").value("GOLD"));

        LoginRequest loginReq = LoginRequest.builder()
                .email(lockedEmail)
                .password("secret123")
                .build();

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("AUTH_ACCOUNT_LOCKED"));
    }

    @Test
    @DisplayName("6. Authenticated user can fetch /me and update profile via PUT /users/profile")
    void getMeAndUpdateProfileWithJwt_persistsChanges() throws Exception {
        LoginRequest loginReq = LoginRequest.builder()
                .email("hoangnam@gmail.com")
                .password("12345678")
                .build();

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andReturn();

        String jwt = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .at("/data/accessToken")
                .asText();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("hoangnam@gmail.com"));

        UpdateProfileRequest updateReq = UpdateProfileRequest.builder()
                .fullName("Trần Hoàng Nam Updated")
                .phone("0919998887")
                .defaultAddress("25 Lê Lợi, Quận 1, TP. Hồ Chí Minh")
                .build();

        mockMvc.perform(put("/api/v1/users/profile")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Trần Hoàng Nam Updated"))
                .andExpect(jsonPath("$.data.phone").value("0919998887"));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.defaultAddress", containsString("25 Lê Lợi")));
    }

    @Test
    @DisplayName("7. Internal purchase recording requires X-Internal-Secret and auto-upgrades MEMBER to GOLD")
    void recordPurchase_accumulatesSpendAndUpgradesTier() throws Exception {
        mockMvc.perform(post("/api/v1/internal/customers/cus-08/purchases")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amountVnd\": 1500000}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/internal/customers/cus-08/purchases")
                        .header("X-Internal-Secret", INTERNAL_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amountVnd\": 1500000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ordersCount").value(2))
                .andExpect(jsonPath("$.data.totalSpent").value(2180000))
                .andExpect(jsonPath("$.data.tier").value("GOLD"));
    }

    @Test
    @DisplayName("8. Admin CRM endpoints block unauthenticated (401) and CUSTOMER JWT (403)")
    void adminCustomers_enforcesAdminRole() throws Exception {
        mockMvc.perform(get("/api/v1/admin/customers"))
                .andExpect(status().isUnauthorized());

        String customerJwt = loginAndGetJwt("minhquan@roastrush.vn", "12345678");
        mockMvc.perform(get("/api/v1/admin/customers")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("9. Refresh token rotation, replay protection, and logout immediate revocation")
    void refreshTokenRotationAndLogoutRevocation_enforced() throws Exception {
        String email = "refreshuser@roastrush.vn";
        MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(RegisterRequest.builder()
                                .fullName("Refresh User")
                                .email(email)
                                .phone("0907778899")
                                .password("roast2026")
                                .build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refreshToken", notNullValue()))
                .andReturn();

        JsonNode regData = objectMapper.readTree(regRes.getResponse().getContentAsString()).at("/data");
        String access1 = regData.get("accessToken").asText();
        String refresh1 = regData.get("refreshToken").asText();

        // Rotate refresh token
        MvcResult refRes = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh1 + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken", notNullValue()))
                .andExpect(jsonPath("$.data.refreshToken", notNullValue()))
                .andReturn();

        String access2 = objectMapper.readTree(refRes.getResponse().getContentAsString()).at("/data/accessToken").asText();
        String refresh2 = objectMapper.readTree(refRes.getResponse().getContentAsString()).at("/data/refreshToken").asText();

        // Replaying old refresh token is rejected with 401
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh1 + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("AUTH_REFRESH_TOKEN_INVALID"));

        // Logout revokes active accessToken immediately
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + access2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh2 + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + access1))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("10. Change password & OTP forgot/reset password flow revoke old sessions and allow new password login")
    void changeAndResetPassword_succeed() throws Exception {
        String email = "passflow@roastrush.vn";
        MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(RegisterRequest.builder()
                                .fullName("Password Flow")
                                .email(email)
                                .phone("0906667788")
                                .password("roast2026")
                                .build())))
                .andExpect(status().isOk())
                .andReturn();
        String accessToken = objectMapper.readTree(regRes.getResponse().getContentAsString())
                .at("/data/accessToken").asText();

        // Change password
        mockMvc.perform(put("/api/v1/users/password")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"roast2026\",\"newPassword\":\"roast2027\"}"))
                .andExpect(status().isOk());

        // Old access token immediately invalid after password change
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());

        // Forgot & reset password with generated OTP
        String otp = authApplicationService.forgotPassword(
                ForgotPasswordRequest.builder().email(email).build()
        );
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"otp\":\"" + otp + "\",\"newPassword\":\"roast2028\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"roast2028\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken", notNullValue()));
    }

    @Test
    @DisplayName("11. Admin customers server-side pagination, filter & sort return PageResponse")
    void adminCustomersPaginationAndFilters_returnPageResponse() throws Exception {
        String adminJwt = loginAndGetJwt("admin@roastrush.vn", "admin123456");

        mockMvc.perform(get("/api/v1/admin/customers")
                        .header("Authorization", "Bearer " + adminJwt)
                        .param("page", "0")
                        .param("size", "2")
                        .param("tier", "ROASTER_VIP")
                        .param("sort", "SPENT_DESC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pageNumber").value(0))
                .andExpect(jsonPath("$.data.pageSize").value(2))
                .andExpect(jsonPath("$.data.totalElements", org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.content[0].tier").value("ROASTER_VIP"));
    }
}

