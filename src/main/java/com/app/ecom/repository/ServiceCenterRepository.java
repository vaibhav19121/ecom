package com.app.ecom.repository;

import com.app.ecom.entity.ServiceCenter;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ServiceCenterRepository extends JpaRepository<ServiceCenter, String> {

    List<ServiceCenter> findAllByOrderByPositionAsc();

    /** Serialises bookings per centre: the slot check and the insert happen under this lock. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ServiceCenter c WHERE c.id = :id")
    Optional<ServiceCenter> findByIdForUpdate(@Param("id") String id);
}
