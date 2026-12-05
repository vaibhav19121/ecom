package com.app.ecom.config;

import com.app.ecom.entity.Product;
import com.app.ecom.entity.ProductSpec;
import com.app.ecom.enums.ProductAvailability;
import com.app.ecom.enums.ProductCategory;
import com.app.ecom.enums.ProductStatus;
import com.app.ecom.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads the demo catalogue (src/main/resources/seed/products.json, exported from the
 * storefront's mock data) on startup. Only inserts products whose id doesn't exist yet,
 * so it never overwrites an admin's edits. Turn off with SEED_DEMO_DATA=false.
 */
@Slf4j
@Component
@Order(10)
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {

    private final ProductRepository productRepository;
    private final JsonMapper jsonMapper;
    private final ObjectProvider<DemoSeed> otherSeeds;

    @Value("${app.seed.enabled:true}")
    private boolean enabled;

    /** Other modules' demo data (service centres, ...), run after the catalogue. */
    public interface DemoSeed {
        void seed() throws IOException;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        if (!enabled) {
            return;
        }
        int added = seedProducts();
        if (added > 0) {
            log.info("Seeded {} demo products", added);
        }
        for (DemoSeed seed : otherSeeds.orderedStream().toList()) {
            seed.seed();
        }
    }

    private int seedProducts() throws IOException {
        JsonNode root = read("seed/products.json");
        List<Product> toSave = new ArrayList<>();
        for (JsonNode n : root) {
            String id = n.get("id").asString();
            if (productRepository.existsById(id)) {
                continue;
            }
            long popularity = n.path("unitsSold").asLong(0);
            Product p = new Product();
            p.setId(id);
            p.setSku(n.get("sku").asString());
            p.setName(n.get("name").asString());
            p.setBrand(n.get("brand").asString());
            ProductCategory category = ProductCategory.fromValue(n.get("category").asString());
            p.setCategory(category);
            p.setTint(category.tint());
            p.setPrice(new BigDecimal(n.get("price").asString()));
            JsonNode compareAt = n.get("compareAtPrice");
            p.setCompareAtPrice(compareAt == null || compareAt.isNull() ? null : new BigDecimal(compareAt.asString()));
            p.setCurrency(n.path("currency").asString("INR"));
            p.setRating(n.path("rating").asDouble(0));
            p.setReviewCount(n.path("reviewCount").asInt(0));
            ProductAvailability availability = ProductAvailability.fromValue(n.get("availability").asString());
            p.setAvailability(availability);
            p.setStock(availability == ProductAvailability.IN_STOCK ? (int) (10 + popularity % 40) : 0);
            p.setUnitsSold(popularity * 7);
            p.setShortDescription(n.get("shortDescription").asString());
            p.setCompatibility(n.get("compatibility").asString());
            p.setIcon(n.get("icon").asString());
            JsonNode image = n.get("imageUrl");
            p.setImageUrl(image == null || image.isNull() ? null : image.asString());
            p.setDescription(n.path("description").asString(null));
            n.path("highlights").forEach(h -> p.getHighlights().add(h.asString()));
            n.path("inTheBox").forEach(h -> p.getInTheBox().add(h.asString()));
            n.path("specs").forEach(s -> p.getSpecs().add(new ProductSpec(s.get("label").asString(), s.get("value").asString())));
            p.setWarrantyMonths(n.path("warrantyMonths").isMissingNode() ? null : n.get("warrantyMonths").asInt());
            p.setStatus(ProductStatus.PUBLISHED);
            p.setCreatedAt(Instant.parse(n.get("createdAt").asString()));
            toSave.add(p);
        }
        productRepository.saveAll(toSave);
        return toSave.size();
    }

    public JsonNode read(String path) throws IOException {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return jsonMapper.readTree(in);
        }
    }
}
