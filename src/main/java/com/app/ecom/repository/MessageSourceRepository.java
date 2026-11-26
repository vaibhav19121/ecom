package com.app.ecom.repository;

import com.app.ecom.entity.MessageSource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface MessageSourceRepository extends JpaRepository<MessageSource, UUID> {
}