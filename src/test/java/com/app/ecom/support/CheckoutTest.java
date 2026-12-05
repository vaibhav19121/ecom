package com.app.ecom.support;

import com.app.ecom.entity.Product;
import com.app.ecom.repository.ProductRepository;
import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cart and checkout helpers for tests that need orders. */
public abstract class CheckoutTest extends IntegrationTest {

    protected static final String ADDRESS = """
        {"fullName":"Asha Rao","phone":"+91 98200 11111","line1":"12 MG Road","line2":"","city":"Bengaluru",
         "state":"Karnataka","pincode":"560001"}""";

    @Autowired
    protected ProductRepository productRepository;

    /** Adds a product to the cart and returns the cart version. */
    protected String addToCart(String token, String productId, int quantity) throws Exception {
        String body = mvc.perform(auth(json(post("/api/cart/items"),
                "{\"productId\":\"" + productId + "\",\"quantity\":" + quantity + "}"), token))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.version");
    }

    protected String checkout(String token, String version, String idempotencyKey) throws Exception {
        return mvc.perform(auth(json(post("/api/orders"),
                    "{\"shippingAddress\":" + ADDRESS + ",\"paymentMethod\":\"upi\",\"cartVersion\":\"" + version + "\"}"), token)
                .header("Idempotency-Key", idempotencyKey))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
    }

    protected int stockOf(String productId) {
        return productRepository.findById(productId).map(Product::getStock).orElseThrow();
    }

}
