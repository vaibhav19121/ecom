package com.app.ecom.config;

import com.app.ecom.entity.ServiceCenter;
import com.app.ecom.entity.ServiceType;
import com.app.ecom.repository.ServiceCenterRepository;
import com.app.ecom.repository.ServiceTypeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalTime;

/** Service types and centres from seed/service.json. Only missing rows are added. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ServiceDemoSeed implements DemoDataSeeder.DemoSeed {

    private final ServiceTypeRepository typeRepository;
    private final ServiceCenterRepository centerRepository;
    private final DemoDataSeeder seeder;

    @Override
    public void seed() throws IOException {
        JsonNode root = seeder.read("seed/service.json");
        int added = 0;
        int position = 0;
        for (JsonNode n : root.get("serviceTypes")) {
            position++;
            if (typeRepository.existsById(n.get("id").asString())) {
                continue;
            }
            ServiceType t = new ServiceType();
            t.setId(n.get("id").asString());
            t.setName(n.get("name").asString());
            t.setDescription(n.get("description").asString());
            t.setDurationMinutes(n.get("durationMinutes").asInt());
            t.setPriceFrom(new BigDecimal(n.get("priceFrom").asString()));
            t.setCurrency(n.path("currency").asString("INR"));
            t.setAppliesTo(n.path("appliesTo").asString("all"));
            t.setPosition(position);
            typeRepository.save(t);
            added++;
        }
        position = 0;
        for (JsonNode n : root.get("serviceCenters")) {
            position++;
            if (centerRepository.existsById(n.get("id").asString())) {
                continue;
            }
            ServiceCenter c = new ServiceCenter();
            c.setId(n.get("id").asString());
            c.setName(n.get("name").asString());
            c.setAddress(n.get("address").asString());
            c.setCity(n.get("city").asString());
            c.setPhone(n.get("phone").asString());
            c.setOpensAt(LocalTime.parse(n.get("opensAt").asString()));
            c.setClosesAt(LocalTime.parse(n.get("closesAt").asString()));
            n.get("closedWeekdays").forEach(d -> c.getClosedWeekdays().add(d.asInt()));
            n.get("serviceTypeIds").forEach(id -> c.getServiceTypeIds().add(id.asString()));
            c.setBays(n.get("bays").asInt());
            c.setPosition(position);
            centerRepository.save(c);
            added++;
        }
        if (added > 0) {
            log.info("Seeded {} demo service types and centres", added);
        }
    }
}
