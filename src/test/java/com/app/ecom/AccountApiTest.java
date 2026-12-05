package com.app.ecom;

import com.app.ecom.enums.Role;
import com.app.ecom.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AccountApiTest extends IntegrationTest {

    @Test
    void customerUpdatesOwnProfileOnly() throws Exception {
        String token = tokenFor(Role.USER);
        mvc.perform(auth(json(patch("/api/users/me"), "{\"name\":\"New Name\",\"phone\":\"+91 98200 22222\",\"role\":\"admin\"}"), token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("New Name"))
            .andExpect(jsonPath("$.phone").value("+91 98200 22222"))
            .andExpect(jsonPath("$.role").value("customer"));
        mvc.perform(auth(get("/api/users/me"), token)).andExpect(jsonPath("$.name").value("New Name"));
        mvc.perform(auth(json(patch("/api/users/me"), "{\"name\":\"X\",\"phone\":\"abc\"}"), token))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.name").exists())
            .andExpect(jsonPath("$.fieldErrors.phone").exists());
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
    }
}
