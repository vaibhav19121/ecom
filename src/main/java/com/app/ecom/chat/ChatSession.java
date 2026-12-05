package com.app.ecom.chat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * A storefront chat session. Bound to the identity that started it (or to no one, for
 * guests), so personal data never crosses accounts. Transcripts are not stored.
 */
@Entity
@Table(name = "chat_sessions")
@Getter
@Setter
@NoArgsConstructor
public class ChatSession {

    @Id
    @Column(length = 40)
    private String id;

    /** Null for guests. */
    private Long userId;

    /** Consecutive replies the assistant didn't understand; after two it offers a person. */
    @Column(nullable = false)
    private int misses;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant lastActivityAt;
}
