package com.app.ecom;

import com.app.ecom.entity.User;
import com.app.ecom.enums.Role;
import com.app.ecom.enums.UserStatus;
import com.app.ecom.support.IntegrationTest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthApiTest extends IntegrationTest {

    @Test
    void registerReturnsUserAndTokenAndSetsRefreshCookie() throws Exception {
        mvc.perform(json(post("/api/auth/register"),
                "{\"name\":\"Asha\",\"email\":\"Asha@Example.com\",\"phone\":\"+91 98200 11111\",\"password\":\"longenough\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.id", isA(String.class)))
            .andExpect(jsonPath("$.user.email").value("asha@example.com"))
            .andExpect(jsonPath("$.user.phone").value("+91 98200 11111"))
            .andExpect(jsonPath("$.user.role").value("customer"))
            .andExpect(jsonPath("$.user.password").doesNotExist())
            .andExpect(jsonPath("$.accessToken", not(emptyString())))
            .andExpect(header().string("Set-Cookie", containsString("HttpOnly")));
    }

    @Test
    void repeatedSignInAttemptsForOneAccountAreLimited() throws Exception {
        User user = createUser(Role.USER);
        String wrong = "{\"email\":\"" + user.getEmail() + "\",\"password\":\"wrong-password\"}";
        for (int i = 0; i < 10; i++) {
            mvc.perform(json(post("/api/auth/login"), wrong)).andExpect(status().isUnauthorized());
        }
        // Even the right password is refused until the window passes.
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"" + user.getEmail().toUpperCase() + "\",\"password\":\"" + PASSWORD + "\"}"))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.message", containsString("Too many sign-in attempts")));
    }

    @Test
    void duplicateEmailIs409WithFieldError() throws Exception {
        User existing = createUser(Role.USER);
        mvc.perform(json(post("/api/auth/register"),
                "{\"name\":\"X\",\"email\":\"" + existing.getEmail().toUpperCase() + "\",\"password\":\"longenough\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void validationErrorsComeBackPerField() throws Exception {
        mvc.perform(json(post("/api/auth/register"), "{\"name\":\"\",\"email\":\"nope\",\"password\":\"short\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").exists())
            .andExpect(jsonPath("$.fieldErrors.name").exists())
            .andExpect(jsonPath("$.fieldErrors.email").exists())
            .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void wrongPasswordIs401() throws Exception {
        User user = createUser(Role.USER);
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"" + user.getEmail() + "\",\"password\":\"wrong-password\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value("Invalid email or password."));
    }

    @Test
    void deactivatedUserCannotLogIn() throws Exception {
        User user = createUser(Role.USER);
        user.setStatus(UserStatus.INACTIVE);
        userRepository.save(user);
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"" + user.getEmail() + "\",\"password\":\"" + PASSWORD + "\"}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.message").value("This account has been deactivated."));
    }

    @Test
    void meReturnsTheSignedInUser() throws Exception {
        User user = createUser(Role.ADMIN);
        mvc.perform(auth(get("/api/auth/me"), login(user)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(user.getEmail()))
            .andExpect(jsonPath("$.role").value("admin"));
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshRotatesTheCookie() throws Exception {
        User user = createUser(Role.USER);
        Cookie cookie = mvc.perform(json(post("/api/auth/login"),
                "{\"email\":\"" + user.getEmail() + "\",\"password\":\"" + PASSWORD + "\"}"))
            .andReturn().getResponse().getCookie("refresh_token");
        mvc.perform(post("/api/auth/refresh").cookie(cookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken", not(emptyString())));
        // The used token can't be replayed.
        mvc.perform(post("/api/auth/refresh").cookie(cookie)).andExpect(status().isUnauthorized());
    }

    @Test
    void forgotPasswordAlwaysSucceeds() throws Exception {
        mvc.perform(json(post("/api/auth/forgot-password"), "{\"email\":\"nobody@test.dev\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").exists());
    }
}
