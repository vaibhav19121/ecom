package com.app.ecom.repository;

import com.app.ecom.entity.Appointment;
import com.app.ecom.entity.User;
import com.app.ecom.enums.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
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

    Optional<Appointment> findByIdempotencyKey(String key);

    boolean existsByReference(String reference);
}
