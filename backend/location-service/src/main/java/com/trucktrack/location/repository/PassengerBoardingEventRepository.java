package com.trucktrack.location.repository;

import com.trucktrack.location.model.PassengerBoardingEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PassengerBoardingEventRepository extends JpaRepository<PassengerBoardingEvent, UUID> {

    Optional<PassengerBoardingEvent> findByClientEventId(UUID clientEventId);

    boolean existsByTripIdAndDocumentFingerprint(UUID tripId, String documentFingerprint);

    Page<PassengerBoardingEvent> findByTripIdOrderByCapturedAtDesc(UUID tripId, Pageable pageable);

    @Query("""
        SELECT e FROM PassengerBoardingEvent e
        WHERE (:tripId IS NULL OR e.tripId = :tripId)
          AND (:truckId IS NULL OR e.truckId = :truckId)
          AND (:startDate IS NULL OR e.capturedAt >= :startDate)
          AND (:endDate IS NULL OR e.capturedAt <= :endDate)
        """)
    Page<PassengerBoardingEvent> search(
        @Param("tripId") UUID tripId,
        @Param("truckId") UUID truckId,
        @Param("startDate") Instant startDate,
        @Param("endDate") Instant endDate,
        Pageable pageable
    );

    @Query("""
        SELECT COUNT(e) FROM PassengerBoardingEvent e
        WHERE (:tripId IS NULL OR e.tripId = :tripId)
          AND (:truckId IS NULL OR e.truckId = :truckId)
          AND (:startDate IS NULL OR e.capturedAt >= :startDate)
          AND (:endDate IS NULL OR e.capturedAt <= :endDate)
        """)
    long countFiltered(
        @Param("tripId") UUID tripId,
        @Param("truckId") UUID truckId,
        @Param("startDate") Instant startDate,
        @Param("endDate") Instant endDate
    );
}
