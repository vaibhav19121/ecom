package com.app.ecom;

import com.app.ecom.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CatalogApiTest extends IntegrationTest {

    @Test
    void seededCatalogueIsListedWithFacetsAndImages() throws Exception {
        mvc.perform(get("/api/products").param("pageSize", "100"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total", greaterThanOrEqualTo(25)))
            .andExpect(jsonPath("$.page").value(1))
            .andExpect(jsonPath("$.facets.categories", hasSize(5)))
            .andExpect(jsonPath("$.items[*].imageUrl", hasItem("/images/products/acc-aero-helmet.jpg")))
            .andExpect(jsonPath("$.items[0].stock").doesNotExist())
            .andExpect(jsonPath("$.items[0].unitsSold").doesNotExist());
    }

    @Test
    void filtersAndDetail() throws Exception {
        mvc.perform(get("/api/products").param("category", "chargers"))
            .andExpect(jsonPath("$.items[*].category", everyItem(is("chargers"))));
        mvc.perform(get("/api/products/acc-aero-helmet"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.specs", not(empty())))
            .andExpect(jsonPath("$.availability").value("in_stock"));
        mvc.perform(get("/api/products/nope")).andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").exists());
        mvc.perform(get("/api/products").param("sort", "bogus")).andExpect(status().isBadRequest());
    }
}
