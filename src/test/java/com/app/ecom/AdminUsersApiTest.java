package com.app.ecom;

import com.app.ecom.entity.User;
import com.app.ecom.enums.Role;
import com.app.ecom.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AdminUsersApiTest extends IntegrationTest {

    @Test
    void listIsPaginatedOneBasedAndFilterable() throws Exception {
        String admin = tokenFor(Role.ADMIN);
        User staff = createUser(Role.SERVICE_STAFF);

        mvc.perform(auth(get("/api/admin/users").param("page", "1").param("pageSize", "5"), admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.page").value(1))
            .andExpect(jsonPath("$.pageSize").value(5))
            .andExpect(jsonPath("$.total", greaterThanOrEqualTo(2)))
            .andExpect(jsonPath("$.items[0].status").exists())
            .andExpect(jsonPath("$.items[0].password").doesNotExist());

        mvc.perform(auth(get("/api/admin/users").param("q", staff.getEmail()).param("role", "service_staff"), admin))
            .andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.items[0].id").value(String.valueOf(staff.getId())));
    }

    @Test
    void customersAndStaffCannotManageUsers() throws Exception {
        mvc.perform(auth(get("/api/admin/users"), tokenFor(Role.USER))).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/admin/users"), tokenFor(Role.SERVICE_STAFF))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
    }

    @Test
    void roleChangeIsAudited() throws Exception {
        String admin = tokenFor(Role.ADMIN);
        User target = createUser(Role.USER);

        mvc.perform(auth(json(patch("/api/admin/users/" + target.getId() + "/role"), "{\"role\":\"analyst\"}"), admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("analyst"))
            .andExpect(jsonPath("$.audit[0].action").value("user.role"))
            .andExpect(jsonPath("$.audit[0].summary").value("Role changed from Customer to Analyst"));

        mvc.perform(auth(get("/api/admin/users/" + target.getId()), admin))
            .andExpect(jsonPath("$.audit", hasSize(1)))
            .andExpect(jsonPath("$.recentOrders").isArray());
    }

    @Test
    void adminCannotChangeOwnRoleOrDeactivateSelf() throws Exception {
        User admin = createUser(Role.ADMIN);
        String token = login(admin);
        mvc.perform(auth(json(patch("/api/admin/users/" + admin.getId() + "/role"), "{\"role\":\"customer\"}"), token))
            .andExpect(status().isConflict());
        mvc.perform(auth(json(patch("/api/admin/users/" + admin.getId() + "/status"), "{\"status\":\"inactive\"}"), token))
            .andExpect(status().isConflict());
    }

    @Test
    void deactivationLocksTheUserOutImmediately() throws Exception {
        String admin = tokenFor(Role.ADMIN);
        User target = createUser(Role.USER);
        String targetToken = login(target);
        mvc.perform(auth(get("/api/auth/me"), targetToken)).andExpect(status().isOk());

        mvc.perform(auth(json(patch("/api/admin/users/" + target.getId() + "/status"), "{\"status\":\"inactive\"}"), admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("inactive"));

        mvc.perform(auth(get("/api/auth/me"), targetToken)).andExpect(status().isUnauthorized());

        mvc.perform(auth(get("/api/admin/users").param("status", "inactive").param("q", target.getEmail()), admin))
            .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void unknownRoleIs400() throws Exception {
        String admin = tokenFor(Role.ADMIN);
        User target = createUser(Role.USER);
        mvc.perform(auth(json(patch("/api/admin/users/" + target.getId() + "/role"), "{\"role\":\"superuser\"}"), admin))
            .andExpect(status().isBadRequest());
    }
}
