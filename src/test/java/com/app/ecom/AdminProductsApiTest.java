package com.app.ecom;

import com.app.ecom.enums.Role;
import com.app.ecom.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AdminProductsApiTest extends IntegrationTest {

    static String productJson(String sku, String status, int stock) {
        return """
            {"name":"Test Wall Charger","sku":"%s","brand":"VoltDrive","category":"chargers","icon":"charger",
             "imageUrl":"","status":"%s","price":19999,"compareAtPrice":null,"stock":%d,"availability":"in_stock",
             "warrantyMonths":24,"shortDescription":"A compact 7 kW wall charger.",
             "description":"A compact 7 kW wall charger with app control and scheduled charging.",
             "compatibility":"Cars with a Type 2 port","highlights":["7 kW"],"inTheBox":["Charger"],
             "specs":[{"label":"Power","value":"7 kW"}]}
            """.formatted(sku, status, stock);
    }

    static String sku() {
        return "T-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    @Test
    void createEditPublishArchiveDelete() throws Exception {
        String admin = tokenFor(Role.ADMIN);
        String sku = sku();
        String body = mvc.perform(auth(json(post("/api/admin/products"), productJson(sku.toLowerCase(), "draft", 0)), admin))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.sku").value(sku))
            .andExpect(jsonPath("$.tint").value("#b8860b"))
            .andExpect(jsonPath("$.imageUrl").doesNotExist())
            .andExpect(jsonPath("$.createdAt").isNotEmpty())
            .andExpect(jsonPath("$.updatedAt").isNotEmpty())
            .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.id");

        // Drafts stay off the storefront.
        mvc.perform(get("/api/products/" + id)).andExpect(status().isNotFound());

        mvc.perform(auth(json(patch("/api/admin/products/" + id), "{\"status\":\"published\"}"), admin))
            .andExpect(jsonPath("$.status").value("published"));
        // Published with zero stock shows as out of stock to shoppers.
        mvc.perform(get("/api/products/" + id)).andExpect(jsonPath("$.availability").value("out_of_stock"));

        mvc.perform(auth(json(patch("/api/admin/products/" + id), productJson(sku, "published", 5)), admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.stock").value(5));
        mvc.perform(get("/api/products/" + id)).andExpect(jsonPath("$.availability").value("in_stock"));

        // Only drafts can be deleted.
        mvc.perform(auth(delete("/api/admin/products/" + id), admin)).andExpect(status().isConflict());
        mvc.perform(auth(json(patch("/api/admin/products/" + id), "{\"status\":\"draft\"}"), admin)).andExpect(status().isOk());
        mvc.perform(auth(delete("/api/admin/products/" + id), admin)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/admin/products/" + id), admin)).andExpect(status().isNotFound());
    }

    @Test
    void nullSpecIsAFieldErrorNotAServerError() throws Exception {
        String admin = tokenFor(Role.ADMIN);
        String body = productJson(sku(), "draft", 1).replace("[{\"label\":\"Power\",\"value\":\"7 kW\"}]", "[null]");
        mvc.perform(auth(json(post("/api/admin/products"), body), admin))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors['specs.0']").exists());
    }

    @Test
    void aDraftStillInSomeonesCartCanBeDeleted() throws Exception {
        String admin = tokenFor(Role.ADMIN);
        String customer = tokenFor(Role.USER);
        String body = mvc.perform(auth(json(post("/api/admin/products"), productJson(sku(), "published", 5)), admin))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.id");
        mvc.perform(auth(json(post("/api/cart/items"), "{\"productId\":\"" + id + "\",\"quantity\":1}"), customer))
            .andExpect(status().isOk());

        mvc.perform(auth(json(patch("/api/admin/products/" + id), "{\"status\":\"draft\"}"), admin)).andExpect(status().isOk());
        mvc.perform(auth(delete("/api/admin/products/" + id), admin)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/cart"), customer)).andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void validationAndSkuUniqueness() throws Exception {
        String admin = tokenFor(Role.ADMIN);
        mvc.perform(auth(json(post("/api/admin/products"), productJson("VD-ACC-101", "draft", 1)), admin))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.fieldErrors.sku").exists());

        String bad = productJson(sku(), "draft", 1)
            .replace("\"compareAtPrice\":null", "\"compareAtPrice\":100")
            .replace("{\"label\":\"Power\",\"value\":\"7 kW\"}", "{\"label\":\"Power\",\"value\":\"7 kW\"},{\"label\":\"power\",\"value\":\"x\"}");
        mvc.perform(auth(json(post("/api/admin/products"), bad), admin))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.compareAtPrice").exists())
            .andExpect(jsonPath("$.fieldErrors['specs.1.label']").exists());

        mvc.perform(auth(json(post("/api/admin/products"), productJson("x", "draft", -1).replace("\"Test Wall Charger\"", "\"\"")), admin))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.sku").exists())
            .andExpect(jsonPath("$.fieldErrors.name").exists())
            .andExpect(jsonPath("$.fieldErrors.stock").exists());
    }

    @Test
    void listFiltersAndRequiresAdmin() throws Exception {
        String admin = tokenFor(Role.ADMIN);
        mvc.perform(auth(get("/api/admin/products").param("category", "batteries").param("sort", "stock:asc"), admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[*].category", everyItem(is("batteries"))))
            .andExpect(jsonPath("$.items[0].stock").exists());
        mvc.perform(auth(get("/api/admin/products"), tokenFor(Role.USER))).andExpect(status().isForbidden());
    }
}
