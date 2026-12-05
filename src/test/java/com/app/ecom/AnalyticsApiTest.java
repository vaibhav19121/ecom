package com.app.ecom;

import com.app.ecom.enums.Role;
import com.app.ecom.support.CheckoutTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AnalyticsApiTest extends CheckoutTest {

    @Test
    void analyticsCountPaidOrdersOnly() throws Exception {
        String token = tokenFor(Role.USER);
        String created = checkout(token, addToCart(token, "chg-type2-cable", 3), "an-1");
        String session = JsonPath.read(created, "$.payment.sessionId");
        mvc.perform(auth(json(post("/api/payments/" + session + "/simulate"), "{\"outcome\":\"success\"}"), token))
            .andExpect(status().isNoContent());
        // A pending order must not count.
        String pendingToken = tokenFor(Role.USER);
        checkout(pendingToken, addToCart(pendingToken, "chg-type2-cable", 1), "an-2");

        String analyst = tokenFor(Role.ANALYST);
        mvc.perform(auth(get("/api/admin/analytics/overview"), analyst))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orders.value", greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.unitsSold.value", greaterThanOrEqualTo(3)))
            .andExpect(jsonPath("$.definitions.revenue", notNullValue()));
        mvc.perform(auth(get("/api/admin/analytics/products"), analyst))
            .andExpect(jsonPath("$.rows[?(@.productId == 'chg-type2-cable')].units", hasItem(greaterThanOrEqualTo(3))));
        mvc.perform(auth(get("/api/admin/analytics/revenue").param("interval", "week"), analyst))
            .andExpect(jsonPath("$.interval").value("week"))
            .andExpect(jsonPath("$.points", not(empty())));
        mvc.perform(auth(get("/api/admin/analytics/customers"), analyst))
            .andExpect(jsonPath("$.points", hasSize(30)));

        mvc.perform(auth(get("/api/admin/analytics/revenue").param("interval", "hour"), analyst))
            .andExpect(status().isBadRequest());
        mvc.perform(auth(get("/api/admin/analytics/overview").param("from", "2026-02-01").param("to", "2026-01-01"), analyst))
            .andExpect(status().isBadRequest());
        mvc.perform(auth(get("/api/admin/analytics/overview"), tokenFor(Role.SERVICE_STAFF)))
            .andExpect(status().isForbidden());
    }
}
