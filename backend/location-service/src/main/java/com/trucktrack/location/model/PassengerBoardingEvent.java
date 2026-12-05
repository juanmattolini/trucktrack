package com.trucktrack.location.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "passenger_boarding_events", indexes = {
    @Index(name = "idx_passenger_events_trip_time", columnList = "trip_id, captured_at"),
    @Index(name = "idx_passenger_events_truck_time", columnList = "truck_id, captured_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PassengerBoardingEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "client_event_id", nullable = false, unique = true)
    private UUID clientEventId;

    @Column(name = "trip_id", nullable = false)
    private UUID tripId;

    @Column(name = "driver_id", nullable = false)
    private UUID driverId;

    @Column(name = "truck_id", nullable = false)
    private UUID truckId;

    @Column(name = "document_ciphertext", nullable = false, columnDefinition = "TEXT")
    private String documentCiphertext;

    @Column(name = "document_fingerprint", nullable = false, length = 64)
    private String documentFingerprint;

    @Column(name = "document_last_four", nullable = false, length = 4)
    private String documentLastFour;

    @Column(name = "sector", nullable = false, length = 100)
    private String sector;

    @Column(name = "shift", nullable = false, length = 50)
    private String shift;

    @Column(name = "latitude", nullable = false, precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(name = "longitude", nullable = false, precision = 10, scale = 7)
    private BigDecimal longitude;

    @Enumerated(EnumType.STRING)
    @Column(name = "capture_method", nullable = false, length = 10)
    private PassengerCaptureMethod captureMethod;

    @Column(name = "captured_at", nullable = false)
    private Instant capturedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
