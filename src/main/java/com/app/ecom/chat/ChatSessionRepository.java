package com.app.ecom.chat;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface ChatSessionRepository extends JpaRepository<ChatSession, String> {

    @Modifying
    @Query("DELETE FROM ChatSession s WHERE s.lastActivityAt < :before")
    int deleteIdleSince(@Param("before") Instant before);
}
