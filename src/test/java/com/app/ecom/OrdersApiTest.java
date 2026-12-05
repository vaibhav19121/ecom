package com.app.ecom;

import com.app.ecom.entity.Product;
import com.app.ecom.entity.User;
import com.app.ecom.enums.Role;
import com.app.ecom.support.CheckoutTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class OrdersApiTest extends CheckoutTest {

    @Test
    void checkoutPayAndFulfil() throws Exception {
        User customer = createUser(Role.USER);
        String token = login(customer);
        String admin = tokenFor(Role.ADMIN);
        int stockBefore = stockOf("chg-type2-cable");

        String version = addToCart(token, "chg-type2-cable", 2);
        String created = checkout(token, version, "key-1");
        String orderId = JsonPath.read(created, "$.order.id");
        String session = JsonPath.read(created, "$.payment.sessionId");
        assertThat(orderId).startsWith("ORD-");
        assertThat(stockOf("chg-type2-cable")).isEqualTo(stockBefore - 2);

        // Same Idempotency-Key: same order, no second reservation.
        String again = checkout(token, version, "key-1");
        assertThat((String) JsonPath.read(again, "$.order.id")).isEqualTo(orderId);
        assertThat(stockOf("chg-type2-cable")).isEqualTo(stockBefore - 2);

        mvc.perform(auth(get("/api/orders/" + orderId), token))
            .andExpect(jsonPath("$.paymentStatus").value("pending"))
            .andExpect(jsonPath("$.fulfillmentStatus").value("placed"))
            .andExpect(jsonPath("$.shippingAddress.city").value("Bengaluru"))
            .andExpect(jsonPath("$.history", hasSize(2)));

        // Unpaid orders can't be fulfilled.
        mvc.perform(auth(json(patch("/api/admin/orders/" + orderId + "/status"), "{\"status\":\"processing\"}"), admin))
            .andExpect(status().isConflict());

        // Another customer can't pay for or see this order.
        String other = tokenFor(Role.USER);
        mvc.perform(auth(json(post("/api/payments/" + session + "/simulate"), "{\"outcome\":\"success\"}"), other))
            .andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/orders/" + orderId), other)).andExpect(status().isNotFound());

        mvc.perform(auth(json(post("/api/payments/" + session + "/simulate"), "{\"outcome\":\"success\"}"), token))
            .andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/orders/" + orderId), token))
            .andExpect(jsonPath("$.paymentStatus").value("paid"))
            .andExpect(jsonPath("$.fulfillmentStatus").value("processing"))
            .andExpect(jsonPath("$.paymentSessionId").doesNotExist());
        mvc.perform(auth(get("/api/cart"), token)).andExpect(jsonPath("$.items", empty()));

        mvc.perform(auth(get("/api/users/me/orders"), token))
            .andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.items[0].itemCount").value(2))
            .andExpect(jsonPath("$.items[0].firstItem.productId").value("chg-type2-cable"));

        // Skipping a step is rejected; following the steps works and is audited.
        mvc.perform(auth(json(patch("/api/admin/orders/" + orderId + "/status"), "{\"status\":\"delivered\"}"), admin))
            .andExpect(status().isConflict());
        mvc.perform(auth(json(patch("/api/admin/orders/" + orderId + "/status"), "{\"status\":\"ready_for_delivery\",\"note\":\"Packed\"}"), admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.customer.email").value(customer.getEmail()))
            .andExpect(jsonPath("$.fulfillmentStatus").value("ready_for_delivery"));

        mvc.perform(auth(get("/api/admin/orders").param("q", customer.getEmail()), admin))
            .andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.items[0].paymentMethod").value("upi"));

        mvc.perform(auth(get("/api/admin/users/" + customer.getId()), admin))
            .andExpect(jsonPath("$.orderCount").value(1))
            .andExpect(jsonPath("$.recentOrders", hasSize(1)));

        mvc.perform(auth(get("/api/admin/dashboard").param("days", "7"), admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.periodDays").value(7))
            .andExpect(jsonPath("$.daily", hasSize(7)))
            .andExpect(jsonPath("$.paidOrders.value", greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.topProducts[*].productId", hasItem("chg-type2-cable")));
    }

    @Test
    void cancellingReleasesStockAndRefunds() throws Exception {
        String token = tokenFor(Role.USER);
        String admin = tokenFor(Role.ADMIN);
        int before = stockOf("acc-phone-mount");
        String created = checkout(token, addToCart(token, "acc-phone-mount", 1), "k-cancel");
        String orderId = JsonPath.read(created, "$.order.id");
        String session = JsonPath.read(created, "$.payment.sessionId");
        mvc.perform(auth(json(post("/api/payments/" + session + "/simulate"), "{\"outcome\":\"success\"}"), token));
        assertThat(stockOf("acc-phone-mount")).isEqualTo(before - 1);

        mvc.perform(auth(json(patch("/api/admin/orders/" + orderId + "/status"), "{\"status\":\"cancelled\"}"), admin))
            .andExpect(jsonPath("$.paymentStatus").value("refunded"));
        assertThat(stockOf("acc-phone-mount")).isEqualTo(before);

        // An ordered product can't be deleted, only archived.
        mvc.perform(auth(json(patch("/api/admin/products/acc-phone-mount"), "{\"status\":\"draft\"}"), admin));
        mvc.perform(auth(delete("/api/admin/products/acc-phone-mount"), admin)).andExpect(status().isConflict());
        mvc.perform(auth(json(patch("/api/admin/products/acc-phone-mount"), "{\"status\":\"published\"}"), admin));
    }

    @Test
    void paymentKeepsCartItemsAddedWhileItWasPending() throws Exception {
        String token = tokenFor(Role.USER);
        String created = checkout(token, addToCart(token, "acc-phone-mount", 1), "k-keep-cart");
        String session = JsonPath.read(created, "$.payment.sessionId");
        addToCart(token, "acc-phone-mount", 2); // the cart now holds 3; the pending order covers 1

        mvc.perform(auth(json(post("/api/payments/" + session + "/simulate"), "{\"outcome\":\"success\"}"), token))
            .andExpect(status().is2xxSuccessful());
        mvc.perform(auth(get("/api/cart"), token))
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(jsonPath("$.items[0].productId").value("acc-phone-mount"))
            .andExpect(jsonPath("$.items[0].quantity").value(2));
    }

    @Test
    void failedPaymentCanBeRetried() throws Exception {
        String token = tokenFor(Role.USER);
        String created = checkout(token, addToCart(token, "acc-led-kit", 1), "k-retry");
        String orderId = JsonPath.read(created, "$.order.id");
        String session = JsonPath.read(created, "$.payment.sessionId");
        mvc.perform(auth(json(post("/api/payments/" + session + "/simulate"), "{\"outcome\":\"failure\"}"), token))
            .andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/orders/" + orderId), token)).andExpect(jsonPath("$.paymentStatus").value("failed"));

        String retry = mvc.perform(auth(post("/api/orders/" + orderId + "/payment"), token))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String newSession = JsonPath.read(retry, "$.sessionId");
        assertThat(newSession).isNotEqualTo(session);
        mvc.perform(auth(json(post("/api/payments/" + newSession + "/simulate"), "{\"outcome\":\"success\"}"), token))
            .andExpect(status().isNoContent());
        mvc.perform(auth(post("/api/orders/" + orderId + "/payment"), token)).andExpect(status().isConflict());
    }

    @Test
    void staleCartAndBadAddressAreRejected() throws Exception {
        String token = tokenFor(Role.USER);
        addToCart(token, "spr-cabin-filter", 1);
        mvc.perform(auth(json(post("/api/orders"),
                "{\"shippingAddress\":" + ADDRESS + ",\"paymentMethod\":\"card\",\"cartVersion\":\"old\"}"), token))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.fieldErrors.cart").value("stale"));
        mvc.perform(auth(json(post("/api/orders"),
                "{\"shippingAddress\":" + ADDRESS.replace("560001", "12") + ",\"paymentMethod\":\"card\",\"cartVersion\":\"x\"}"), token))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors['shippingAddress.pincode']").exists());
    }

    @Test
    void cannotBuyMoreThanInStock() throws Exception {
        Product p = productRepository.findById("acc-floor-mats").orElseThrow();
        p.setStock(1);
        productRepository.save(p);
        String token = tokenFor(Role.USER);
        String version = addToCart(token, "acc-floor-mats", 2);
        mvc.perform(auth(json(post("/api/orders"),
                "{\"shippingAddress\":" + ADDRESS + ",\"paymentMethod\":\"card\",\"cartVersion\":\"" + version + "\"}"), token))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message", containsString("Only 1")));
    }
}
