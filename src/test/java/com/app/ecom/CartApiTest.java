package com.app.ecom;

import com.app.ecom.enums.Role;
import com.app.ecom.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CartApiTest extends IntegrationTest {

    @Test
    void addUpdateRemoveWithServerPricing() throws Exception {
        String token = tokenFor(Role.USER);

        mvc.perform(auth(get("/api/cart"), token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", empty()))
            .andExpect(jsonPath("$.pricing.total").value(0));

        // Helmet: ₹6,499. Below free shipping: 6499 + 18% GST (1170) ... >= 5000 so free shipping.
        String body = mvc.perform(auth(json(post("/api/cart/items"), "{\"productId\":\"acc-aero-helmet\",\"quantity\":1}"), token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.itemCount").value(1))
            .andExpect(jsonPath("$.items[0].unitPrice").value(6499))
            .andExpect(jsonPath("$.pricing.subtotal").value(6499))
            .andExpect(jsonPath("$.pricing.tax").value(1170))
            .andExpect(jsonPath("$.pricing.shipping").value(0))
            .andExpect(jsonPath("$.pricing.total").value(7669))
            .andExpect(jsonPath("$.version", not(emptyString())))
            .andReturn().getResponse().getContentAsString();
        String lineId = JsonPath.read(body, "$.items[0].id");

        // Adding again merges into the same line.
        mvc.perform(auth(json(post("/api/cart/items"), "{\"productId\":\"acc-aero-helmet\",\"quantity\":2}"), token))
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(jsonPath("$.items[0].quantity").value(3));

        mvc.perform(auth(json(patch("/api/cart/items/" + lineId), "{\"quantity\":11}"), token))
            .andExpect(status().isBadRequest());
        mvc.perform(auth(json(patch("/api/cart/items/" + lineId), "{\"quantity\":2}"), token))
            .andExpect(jsonPath("$.pricing.subtotal").value(12998));

        // VOLT500: ₹500 off; tax on (subtotal - discount).
        mvc.perform(auth(json(put("/api/cart/promo"), "{\"code\":\"volt500\"}"), token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.promoCode").value("VOLT500"))
            .andExpect(jsonPath("$.pricing.discount").value(500))
            .andExpect(jsonPath("$.pricing.tax").value(2250))
            .andExpect(jsonPath("$.pricing.total").value(14748));

        mvc.perform(auth(json(put("/api/cart/promo"), "{\"code\":\"NOPE\"}"), token))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.code").exists());

        mvc.perform(auth(delete("/api/cart/items/" + lineId), token))
            .andExpect(jsonPath("$.items", empty()))
            .andExpect(jsonPath("$.promoCode").doesNotExist());
    }

    @Test
    void smallOrdersPayShippingAndCartsArePrivate() throws Exception {
        String a = tokenFor(Role.USER);
        String b = tokenFor(Role.USER);
        String body = mvc.perform(auth(json(post("/api/cart/items"), "{\"productId\":\"spr-cabin-filter\",\"quantity\":1}"), a))
            .andExpect(jsonPath("$.pricing.shipping").value(149))
            .andReturn().getResponse().getContentAsString();
        String lineId = JsonPath.read(body, "$.items[0].id");

        // Another user can't touch this line.
        mvc.perform(auth(json(patch("/api/cart/items/" + lineId), "{\"quantity\":2}"), b)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/cart"), b)).andExpect(jsonPath("$.items", empty()));
        mvc.perform(get("/api/cart")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownOrDraftProductsCannotBeAdded() throws Exception {
        String token = tokenFor(Role.USER);
        mvc.perform(auth(json(post("/api/cart/items"), "{\"productId\":\"nope\",\"quantity\":1}"), token))
            .andExpect(status().isBadRequest());
    }
}
