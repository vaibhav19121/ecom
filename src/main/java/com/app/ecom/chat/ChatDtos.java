package com.app.ecom.chat;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Chat shapes, matching the storefront's chat.types.ts. The assistant never sends HTML. */
public final class ChatDtos {

    public static final int MAX_LENGTH = 500;

    private ChatDtos() {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Message(String id, String role, String text, Instant createdAt, List<Block> blocks, List<String> suggestions) {
    }

    /** Text plus optional typed blocks and quick replies, before it gets an id and timestamp. */
    public record Reply(String text, List<Block> blocks, List<String> suggestions) {
        public static Reply of(String text) {
            return new Reply(text, null, null);
        }

        public Reply withSuggestions(List<String> s) {
            return new Reply(text, blocks, s);
        }
    }

    public record Session(String sessionId, List<Message> messages) {
    }

    public record SendResponse(List<Message> messages) {
    }

    public record SendRequest(
        @Size(max = MAX_LENGTH, message = "Messages can be up to " + MAX_LENGTH + " characters.") String text,
        @Pattern(regexp = "escalate", message = "Unknown action.") String action
    ) {
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
    @JsonSubTypes({
        @JsonSubTypes.Type(value = ProductsBlock.class, name = "products"),
        @JsonSubTypes.Type(value = OrdersBlock.class, name = "orders"),
        @JsonSubTypes.Type(value = AppointmentsBlock.class, name = "appointments"),
        @JsonSubTypes.Type(value = LinksBlock.class, name = "links"),
        @JsonSubTypes.Type(value = EscalationBlock.class, name = "escalation")
    })
    public sealed interface Block permits ProductsBlock, OrdersBlock, AppointmentsBlock, LinksBlock, EscalationBlock {
    }

    public record ProductItem(String id, String name, String brand, String icon, String tint, String imageUrl,
                              BigDecimal price, String currency) {
    }

    public record ProductsBlock(List<ProductItem> products) implements Block {
    }

    public record OrderItem(String id, Instant createdAt, String summary, String paymentStatus, String fulfillmentStatus) {
    }

    public record OrdersBlock(List<OrderItem> orders) implements Block {
    }

    public record AppointmentItem(String id, String reference, Instant start, String service, String center, String status) {
    }

    public record AppointmentsBlock(List<AppointmentItem> appointments) implements Block {
    }

    public record Link(String label, String to) {
    }

    public record LinksBlock(List<Link> links) implements Block {
        public static LinksBlock of(String label, String to) {
            return new LinksBlock(List.of(new Link(label, to)));
        }
    }

    public record EscalationBlock(String ticketId, String channel) implements Block {
    }
}
