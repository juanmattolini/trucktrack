package com.trucktrack.location.service;

import com.trucktrack.common.dto.PageResponse;
import com.trucktrack.location.dto.CreatePassengerBoardingRequest;
import com.trucktrack.location.dto.PassengerBoardingEventResponse;
import com.trucktrack.location.dto.PassengerBoardingSummaryResponse;
import com.trucktrack.location.model.PassengerBoardingEvent;
import com.trucktrack.location.model.Trip;
import com.trucktrack.location.model.TripStatus;
import com.trucktrack.location.repository.PassengerBoardingEventRepository;
import com.trucktrack.location.repository.TripRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PassengerBoardingService {

    private final PassengerBoardingEventRepository eventRepository;
    private final TripRepository tripRepository;
    private final PassengerDocumentCrypto documentCrypto;

    @Transactional
    public PassengerBoardingEventResponse register(UUID tripId, UUID driverId, CreatePassengerBoardingRequest request) {
        Trip trip = tripRepository.findById(tripId)
            .orElseThrow(() -> new EntityNotFoundException("Trip not found: " + tripId));
        boolean tripCanAcceptEvents = trip.getStatus() == TripStatus.IN_PROGRESS
            || trip.getStatus() == TripStatus.COMPLETED;
        if (!driverId.equals(trip.getAssignedDriverId()) || !tripCanAcceptEvents) {
            throw new PassengerBoardingNotAllowedException(
                "Passenger boarding is available only to the assigned driver during or after the trip.");
        }

        PassengerBoardingEvent existing = eventRepository.findByClientEventId(request.getClientEventId()).orElse(null);
        if (existing != null) {
            if (!existing.getTripId().equals(tripId) || !existing.getDriverId().equals(driverId)) {
                throw new DuplicatePassengerBoardingException();
            }
            return PassengerBoardingEventResponse.fromEntity(existing);
        }

        if (trip.getAssignedTruckId() == null) {
            throw new PassengerBoardingNotAllowedException("The active trip has no assigned vehicle.");
        }
        if (trip.getStartedAt() != null && request.getCapturedAt().isBefore(trip.getStartedAt())) {
            throw new PassengerBoardingNotAllowedException("The boarding event predates the trip start.");
        }
        if (trip.getCompletedAt() != null && request.getCapturedAt().isAfter(trip.getCompletedAt())) {
            throw new PassengerBoardingNotAllowedException("The boarding event postdates the trip completion.");
        }
        if (request.getCapturedAt().isAfter(Instant.now().plusSeconds(300))) {
            throw new PassengerBoardingNotAllowedException("The boarding event timestamp is in the future.");
        }

        if (documentCrypto.normalize(request.getPassengerDocument()).length() < 6
                || documentCrypto.normalize(request.getPassengerDocument()).length() > 32) {
            throw new IllegalArgumentException("Passenger document must contain 6 to 32 letters or digits.");
        }
        String fingerprint = documentCrypto.fingerprint(request.getPassengerDocument());
        if (eventRepository.existsByTripIdAndDocumentFingerprint(tripId, fingerprint)) {
            throw new DuplicatePassengerBoardingException();
        }

        PassengerBoardingEvent event = PassengerBoardingEvent.builder()
            .clientEventId(request.getClientEventId())
            .tripId(tripId)
            .driverId(driverId)
            .truckId(trip.getAssignedTruckId())
            .documentCiphertext(documentCrypto.encrypt(request.getPassengerDocument()))
            .documentFingerprint(fingerprint)
            .documentLastFour(documentCrypto.lastFour(request.getPassengerDocument()))
            .sector(trip.getSector() != null ? trip.getSector() : request.getSector().trim())
            .shift(trip.getShift() != null ? trip.getShift() : request.getShift().trim())
            .latitude(BigDecimal.valueOf(request.getLatitude()))
            .longitude(BigDecimal.valueOf(request.getLongitude()))
            .captureMethod(request.getCaptureMethod())
            .capturedAt(request.getCapturedAt())
            .createdAt(Instant.now())
            .build();

        try {
            return PassengerBoardingEventResponse.fromEntity(eventRepository.saveAndFlush(event));
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicatePassengerBoardingException();
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<PassengerBoardingEventResponse> getForTrip(UUID tripId, int page, int size) {
        validatePage(page, size);
        if (!tripRepository.existsById(tripId)) {
            throw new EntityNotFoundException("Trip not found: " + tripId);
        }
        Page<PassengerBoardingEvent> events = eventRepository.findByTripIdOrderByCapturedAtDesc(
            tripId, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "capturedAt")));
        return pageResponse(events);
    }

    @Transactional(readOnly = true)
    public boolean isAssignedDriver(UUID tripId, UUID driverId) {
        return tripRepository.findById(tripId)
            .map(trip -> driverId.equals(trip.getAssignedDriverId()))
            .orElse(false);
    }

    @Transactional(readOnly = true)
    public PageResponse<PassengerBoardingEventResponse> search(
            UUID tripId, UUID truckId, Instant startDate, Instant endDate, int page, int size) {
        validatePage(page, size);
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("startDate must be before or equal to endDate.");
        }
        Page<PassengerBoardingEvent> events = eventRepository.search(
            tripId, truckId, startDate, endDate,
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "capturedAt")));
        return pageResponse(events);
    }

    @Transactional(readOnly = true)
    public PassengerBoardingSummaryResponse summary(UUID tripId, UUID truckId, Instant startDate, Instant endDate) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("startDate must be before or equal to endDate.");
        }
        return new PassengerBoardingSummaryResponse(
            eventRepository.countFiltered(tripId, truckId, startDate, endDate));
    }

    private static PageResponse<PassengerBoardingEventResponse> pageResponse(Page<PassengerBoardingEvent> events) {
        return new PageResponse<>(
            events.getContent().stream().map(PassengerBoardingEventResponse::fromEntity).collect(Collectors.toList()),
            events.getNumber(),
            events.getSize(),
            events.getTotalElements()
        );
    }

    private static void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page must be non-negative and size must be between 1 and 100.");
        }
    }
}
