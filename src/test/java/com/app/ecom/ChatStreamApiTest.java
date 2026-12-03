package com.app.ecom;

import com.app.ecom.chat.AssistantModel;
import com.app.ecom.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ChatStreamApiTest extends IntegrationTest {

    static final String ACCEPT = "text/event-stream, application/json";

    @MockitoBean
    AssistantModel model;

    record Event(String name, String data) {
    }

    String start() throws Exception {
        String body = mvc.perform(post("/api/chat/sessions")).andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.sessionId");
    }

    List<Event> stream(String session, String text) throws Exception {
        MvcResult pending = mvc.perform(json(post("/api/chat/sessions/" + session + "/messages/stream"), "{\"text\":\"" + text + "\"}")
                .header("Accept", ACCEPT))
            .andExpect(request().asyncStarted())
            .andReturn();
        String body = mvc.perform(asyncDispatch(pending))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", org.hamcrest.Matchers.startsWith("text/event-stream")))
            .andReturn().getResponse().getContentAsString();
        List<Event> events = new ArrayList<>();
        for (String block : body.split("\n\n")) {
            String name = null;
            StringBuilder data = new StringBuilder();
            for (String line : block.split("\n")) {
                if (line.startsWith("event:")) name = line.substring(6).trim();
                if (line.startsWith("data:")) data.append(line.substring(5));
            }
            if (name != null) events.add(new Event(name, data.toString()));
        }
        return events;
    }

    @Test
    void ruleRepliesComeAsStartThenOneMessage() throws Exception {
        List<Event> events = stream(start(), "what is your return policy");
        assertThat(events).extracting(Event::name).containsExactly("start", "message");
        String id = JsonPath.read(events.get(0).data(), "$.id");
        assertThat((String) JsonPath.read(events.get(1).data(), "$.id")).isEqualTo(id);
        assertThat((String) JsonPath.read(events.get(1).data(), "$.text")).contains("7 days");
    }

    @Test
    void requestProblemsAreJsonErrorsBeforeTheStreamOpens() throws Exception {
        mvc.perform(json(post("/api/chat/sessions/chat_missing/messages/stream"), "{\"text\":\"hi\"}").header("Accept", ACCEPT))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.fieldErrors.session").value("expired"));
        mvc.perform(json(post("/api/chat/sessions/" + start() + "/messages/stream"), "{\"text\":\"  \"}").header("Accept", ACCEPT))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Message is empty."));
    }

    @Test
    void modelAnswersStreamAsDeltasThenTheCleanMessage() throws Exception {
        given(model.isEnabled()).willReturn(true);
        given(model.stream(anyString())).willReturn(Flux.just("Regenerative ", "braking <b>recovers</b> ", "energy."));

        List<Event> events = stream(start(), "how does regen braking work");

        assertThat(events).extracting(Event::name).containsExactly("start", "delta", "delta", "delta", "message");
        assertThat((String) JsonPath.read(events.get(1).data(), "$.text")).isEqualTo("Regenerative ");
        assertThat((String) JsonPath.read(events.get(4).data(), "$.text")).isEqualTo("Regenerative braking recovers energy.");
        assertThat((List<String>) JsonPath.read(events.get(4).data(), "$.suggestions")).containsExactly("Talk to a person");
    }

    @Test
    void aFailingModelFallsBackToTheRuleReply() throws Exception {
        given(model.isEnabled()).willReturn(true);
        given(model.stream(anyString())).willReturn(Flux.concat(Flux.just("Partial "), Flux.error(new IllegalStateException("model down"))));

        List<Event> events = stream(start(), "how does regen braking work");

        assertThat(events.get(events.size() - 1).name()).isEqualTo("message");
        assertThat((String) JsonPath.read(events.get(events.size() - 1).data(), "$.text")).doesNotContain("Partial");
    }
}
