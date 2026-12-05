package com.app.ecom;

import com.app.ecom.config.StoreClock;
import com.app.ecom.enums.Role;
import com.app.ecom.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ServiceBookingApiTest extends IntegrationTest {

    /**
     * The {@code offset}-th open day (Pune-Baner: 2 bays; skipping Sundays and Mondays) from 3 days out.
     * Counted in open days, so each offset is a different date and tests never share a centre's bays.
     */
    static LocalDate openDay(int offset) {
        LocalDate d = LocalDate.now(StoreClock.ZONE).plusDays(3);
        for (int seen = 0; ; d = d.plusDays(1)) {
            if (d.getDayOfWeek() != DayOfWeek.MONDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY && seen++ == offset) {
                return d;
            }
        }
    }

    String firstSlot(LocalDate date, String typeId) throws Exception {
        String body = mvc.perform(get("/api/service-centers/pune-baner/slots").param("date", date.toString()).param("serviceTypeId", typeId))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<String> starts = JsonPath.read(body, "$.slots[?(@.available == true)].start");
        return starts.get(0);
    }

    static String booking(String start) {
        return """
            {"serviceTypeId":"diagnostics","centerId":"pune-baner","start":"%s",
             "vehicle":{"label":"Electric scooter","registration":"MH 12 AB 1234","vehicleClass":"two_wheeler"},
             "contactPhone":"+91 98200 11111","notes":""}""".formatted(start);
    }

    @Test
    void catalogueOfServicesIsPublic() throws Exception {
        mvc.perform(get("/api/service-types")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(5)));
        mvc.perform(get("/api/service-centers")).andExpect(status().isOk())
            .andExpect(jsonPath("$[0].opensAt").value("09:00"))
            .andExpect(jsonPath("$[0].bays").doesNotExist());
        LocalDate monday = LocalDate.now(StoreClock.ZONE).with(java.time.temporal.TemporalAdjusters.next(DayOfWeek.MONDAY));
        mvc.perform(get("/api/service-centers/pune-baner/slots").param("date", monday.toString()).param("serviceTypeId", "fitting"))
            .andExpect(jsonPath("$.slots", empty()))
            .andExpect(jsonPath("$.closedReason").value("This centre is closed on that day."));
    }

    @Test
    void bookCancelReschedule() throws Exception {
        String token = tokenFor(Role.USER);
        LocalDate day = openDay(0);
        String start = firstSlot(day, "diagnostics");

        String body = mvc.perform(auth(json(post("/api/appointments"), booking(start)), token).header("Idempotency-Key", "a1"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.reference", startsWith("SRV-")))
            .andExpect(jsonPath("$.status").value("booked"))
            .andExpect(jsonPath("$.vehicle.registration").value("MH 12 AB 1234"))
            .andExpect(jsonPath("$.canChange").value(true))
            .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.id");

        // Retried submit: same appointment.
        mvc.perform(auth(json(post("/api/appointments"), booking(start)), token).header("Idempotency-Key", "a1"))
            .andExpect(jsonPath("$.id").value(id));

        String later = firstSlot(openDay(1), "diagnostics");
        mvc.perform(auth(json(patch("/api/appointments/" + id + "/reschedule"), "{\"start\":\"" + later + "\"}"), token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.history[1].note", startsWith("Rescheduled from")));

        mvc.perform(auth(get("/api/appointments/me"), token)).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(auth(patch("/api/appointments/" + id + "/cancel"), tokenFor(Role.USER))).andExpect(status().isNotFound());
        mvc.perform(auth(patch("/api/appointments/" + id + "/cancel"), token))
            .andExpect(jsonPath("$.status").value("cancelled"))
            .andExpect(jsonPath("$.canChange").value(false));
    }

    @Test
    void bothBaysFullMeansSlotTaken() throws Exception {
        LocalDate day = openDay(2);
        String start = firstSlot(day, "diagnostics");
        // Pune-Baner has two bays.
        for (int i = 0; i < 2; i++) {
            mvc.perform(auth(json(post("/api/appointments"), booking(start)), tokenFor(Role.USER))).andExpect(status().isCreated());
        }
        mvc.perform(auth(json(post("/api/appointments"), booking(start)), tokenFor(Role.USER)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.fieldErrors.start").value("SLOT_TAKEN"));
        String slots = mvc.perform(get("/api/service-centers/pune-baner/slots").param("date", day.toString()).param("serviceTypeId", "diagnostics"))
            .andReturn().getResponse().getContentAsString();
        List<Boolean> available = JsonPath.read(slots, "$.slots[?(@.start == '" + start + "')].available");
        assertThat(available).containsExactly(false);
    }

    @Test
    void concurrentBookingsNeverExceedBays() throws Exception {
        LocalDate day = openDay(4);
        String start = firstSlot(day, "diagnostics");
        List<String> tokens = new java.util.ArrayList<>();
        for (int i = 0; i < 6; i++) {
            tokens.add(tokenFor(Role.USER));
        }
        ExecutorService pool = Executors.newFixedThreadPool(6);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> results = new java.util.ArrayList<>();
        for (String t : tokens) {
            results.add(pool.submit(() -> {
                go.await();
                return mvc.perform(auth(json(post("/api/appointments"), booking(start)), t)
                    .header("Idempotency-Key", UUID.randomUUID().toString())).andReturn().getResponse().getStatus();
            }));
        }
        go.countDown();
        int created = 0;
        for (Future<Integer> r : results) {
            if (r.get(30, TimeUnit.SECONDS) == 201) {
                created++;
            }
        }
        pool.shutdown();
        assertThat(created).isEqualTo(2);
    }

    @Test
    void validationAndVehicleRules() throws Exception {
        String token = tokenFor(Role.USER);
        String start = firstSlot(openDay(5), "diagnostics");
        mvc.perform(auth(json(post("/api/appointments"), booking(start).replace("MH 12 AB 1234", "??")), token))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors['vehicle.registration']").exists());
        // Off-grid time.
        mvc.perform(auth(json(post("/api/appointments"), booking(start.replace(":00Z", ":07Z").replace(":30Z", ":07Z"))), token))
            .andExpect(status().isBadRequest());
    }

    @Test
    void staffManageAppointmentsCustomersCannot() throws Exception {
        String customer = tokenFor(Role.USER);
        String start = firstSlot(openDay(6), "diagnostics");
        String id = JsonPath.read(mvc.perform(auth(json(post("/api/appointments"), booking(start)), customer))
            .andReturn().getResponse().getContentAsString(), "$.id");

        String staff = tokenFor(Role.SERVICE_STAFF);
        mvc.perform(auth(get("/api/admin/appointments").param("centerId", "pune-baner"), staff))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[*].center.id", everyItem(is("pune-baner"))))
            .andExpect(jsonPath("$.items[0].customer.email").exists());
        mvc.perform(auth(json(patch("/api/admin/appointments/" + id + "/status"), "{\"status\":\"confirmed\"}"), staff))
            .andExpect(jsonPath("$.status").value("confirmed"));
        // Too early to mark in progress (days ahead).
        mvc.perform(auth(json(patch("/api/admin/appointments/" + id + "/status"), "{\"status\":\"in_progress\"}"), staff))
            .andExpect(status().isConflict());
        mvc.perform(auth(json(patch("/api/admin/appointments/" + id + "/status"), "{\"status\":\"completed\"}"), staff))
            .andExpect(status().isConflict());

        mvc.perform(auth(get("/api/admin/appointments"), customer)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/admin/appointments"), tokenFor(Role.ANALYST))).andExpect(status().isForbidden());
        // Staff can't reach other admin areas.
        mvc.perform(auth(get("/api/admin/orders"), staff)).andExpect(status().isForbidden());
    }
}
