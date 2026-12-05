package com.app.ecom.repository;

import com.app.ecom.entity.Appointment;
import com.app.ecom.entity.User;
import com.app.ecom.enums.AppointmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long>, JpaSpecificationExecutor<Appointment> {

    /** Bay-occupying appointments at a centre that overlap [from, to). */
    @Query("""
        SELECT a FROM Appointment a
        WHERE a.center.id = :centerId AND a.status IN :statuses AND a.startAt < :to AND a.endAt > :from
        """)
    List<Appointment> findOverlapping(@Param("centerId") String centerId, @Param("from") Instant from,
                                      @Param("to") Instant to, @Param("statuses") Collection<AppointmentStatus> statuses);

    List<Appointment> findByUserOrderByStartAtDesc(User user);

    long countByUserAndStatusInAndStartAtAfter(User user, Collection<AppointmentStatus> statuses, Instant after);

    Optional<Appointment> findByIdAndUser(Long id, User user);

    /**
     * Row lock for status changes. Staff transitions and customer cancel/reschedule all take it,
     * so a transition is always checked against the current status (lock order: appointment, then centre).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Appointment a WHERE a.id = :id")
    Optional<Appointment> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Appointment a WHERE a.id = :id AND a.user.id = :userId")
    Optional<Appointment> findByIdAndUserIdForUpdate(@Param("id") Long id, @Param("userId") Long userId);

    Optional<Appointment> findByIdempotencyKey(String key);

    boolean existsByReference(String reference);
}
