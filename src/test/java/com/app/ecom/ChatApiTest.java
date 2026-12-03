package com.app.ecom;

import com.app.ecom.enums.Role;
import com.app.ecom.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ChatApiTest extends IntegrationTest {

    String start(String token) throws Exception {
        MockHttpServletRequestBuilder req = post("/api/chat/sessions");
        if (token != null) {
            req = auth(req, token);
        }
        String body = mvc.perform(req)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.messages[0].role").value("assistant"))
            .andExpect(jsonPath("$.messages[0].suggestions", not(empty())))
            .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.sessionId");
    }

    MockHttpServletRequestBuilder say(String session, String text) {
        return json(post("/api/chat/sessions/" + session + "/messages"), "{\"text\":\"" + text + "\"}");
    }

    @Test
    void guestsGetProductsAndPoliciesButNotPersonalData() throws Exception {
        String s = start(null);
        mvc.perform(say(s, "chargers under 20k"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.messages[0].blocks[0].type").value("products"))
            .andExpect(jsonPath("$.messages[0].blocks[0].products", not(empty())))
            .andExpect(jsonPath("$.messages[0].blocks[0].products[*].price", everyItem(lessThanOrEqualTo(20000.0))))
            .andExpect(jsonPath("$.messages[0].blocks[1].type").value("links"));
        mvc.perform(say(s, "what is your return policy"))
            .andExpect(jsonPath("$.messages[0].text", containsString("7 days")));
        mvc.perform(say(s, "where is my order"))
            .andExpect(jsonPath("$.messages[0].text", containsString("sign in")))
            .andExpect(jsonPath("$.messages[0].blocks[0].links[0].to").value("/login"));
    }

    @Test
    void signedInUsersSeeTheirOwnOrders() throws Exception {
        String token = tokenFor(Role.USER);
        String s = start(token);
        mvc.perform(auth(say(s, "where is my order"), token))
            .andExpect(jsonPath("$.messages[0].text").value("You don’t have any orders yet."));
        mvc.perform(auth(say(s, "status of ORD-123456"), token))
            .andExpect(jsonPath("$.messages[0].text", containsString("couldn’t find order ORD-123456")));
        // A different identity can't continue the session.
        mvc.perform(say(s, "hello")).andExpect(status().isConflict())
            .andExpect(jsonPath("$.fieldErrors.session").value("expired"));
    }

    @Test
    void escalationFallbackAndLimits() throws Exception {
        String s = start(null);
        mvc.perform(json(post("/api/chat/sessions/" + s + "/messages"), "{\"action\":\"escalate\"}"))
            .andExpect(jsonPath("$.messages[0].blocks[0].type").value("escalation"))
            .andExpect(jsonPath("$.messages[0].blocks[0].ticketId", startsWith("SUP-")));
        mvc.perform(say(s, "qwerty zxcv"))
            .andExpect(jsonPath("$.messages[0].text", startsWith("Sorry, I didn’t quite get that")));
        mvc.perform(say(s, "asdf ghjk"))
            .andExpect(jsonPath("$.messages[0].suggestions[0]").value("Talk to a person"));
        mvc.perform(say(s, "x".repeat(501))).andExpect(status().isBadRequest());
        mvc.perform(say("chat_nope", "hi")).andExpect(status().isConflict());

        for (int i = 0; i < 12; i++) {
            mvc.perform(say(s, "hi"));
        }
        mvc.perform(say(s, "hi")).andExpect(status().isTooManyRequests());
    }
}
