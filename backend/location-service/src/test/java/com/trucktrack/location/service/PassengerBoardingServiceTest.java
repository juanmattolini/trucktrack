package com.trucktrack.location.service;

import com.trucktrack.location.dto.CreatePassengerBoardingRequest;
import com.trucktrack.location.dto.PassengerBoardingEventResponse;
import com.trucktrack.location.model.PassengerBoardingEvent;
import com.trucktrack.location.model.PassengerCaptureMethod;
import com.trucktrack.location.model.Trip;
import com.trucktrack.location.model.TripStatus;
import com.trucktrack.location.repository.PassengerBoardingEventRepository;
import com.trucktrack.location.repository.TripRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PassengerBoardingServiceTest {

    @Mock
    private PassengerBoardingEventRepository eventRepository;

    @Mock
    private TripRepository tripRepository;

    @Mock
    private PassengerDocumentCrypto documentCrypto;

    @InjectMocks
    private PassengerBoardingService service;

    @Test
    void registersBoardingForAssignedDriverAndReturnsOnlyMaskedDocument() {
        UUID tripId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        UUID truckId = UUID.randomUUID();
        CreatePassengerBoardingRequest request = request(UUID.randomUUID());
        Trip trip = Trip.builder()
            .id(tripId)
            .assignedDriverId(driverId)
            .assignedTruckId(truckId)
            .status(TripStatus.IN_PROGRESS)
            .build();
        when(eventRepository.findByClientEventId(request.getClientEventId())).thenReturn(Optional.empty());
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(documentCrypto.normalize(request.getPassengerDocument())).thenReturn("TESTAB12");
        when(documentCrypto.fingerprint(request.getPassengerDocument())).thenReturn("fingerprint");
        when(documentCrypto.encrypt(request.getPassengerDocument())).thenReturn("v1:encrypted");
        when(documentCrypto.lastFour(request.getPassengerDocument())).thenReturn("AB12");
        when(eventRepository.existsByTripIdAndDocumentFingerprint(tripId, "fingerprint")).thenReturn(false);
        when(eventRepository.saveAndFlush(any(PassengerBoardingEvent.class))).thenAnswer(invocation -> {
            PassengerBoardingEvent event = invocation.getArgument(0);
            event.setId(UUID.randomUUID());
            return event;
        });

        PassengerBoardingEventResponse response = service.register(tripId, driverId, request);

        ArgumentCaptor<PassengerBoardingEvent> eventCaptor = ArgumentCaptor.forClass(PassengerBoardingEvent.class);
        verify(eventRepository).saveAndFlush(eventCaptor.capture());
        assertEquals("v1:encrypted", eventCaptor.getValue().getDocumentCiphertext());
        assertEquals("****AB12", response.getMaskedDocument());
        assertEquals(truckId, response.getTruckId());
    }

    @Test
    void rejectsPassengerEventsFromDriversNotAssignedToActiveTrip() {
        UUID tripId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        CreatePassengerBoardingRequest request = request(UUID.randomUUID());
        Trip trip = Trip.builder()
            .id(tripId)
            .assignedDriverId(UUID.randomUUID())
            .assignedTruckId(UUID.randomUUID())
            .status(TripStatus.IN_PROGRESS)
            .build();
        when(eventRepository.findByClientEventId(request.getClientEventId())).thenReturn(Optional.empty());
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));

        assertThrows(PassengerBoardingNotAllowedException.class, () -> service.register(tripId, driverId, request));
        verify(documentCrypto, never()).encrypt(anyString());
    }

    @Test
    void rejectsDuplicatePassengerDocumentWithinTrip() {
        UUID tripId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        CreatePassengerBoardingRequest request = request(UUID.randomUUID());
        Trip trip = Trip.builder()
            .id(tripId)
            .assignedDriverId(driverId)
            .assignedTruckId(UUID.randomUUID())
            .status(TripStatus.IN_PROGRESS)
            .build();
        when(eventRepository.findByClientEventId(request.getClientEventId())).thenReturn(Optional.empty());
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(documentCrypto.normalize(request.getPassengerDocument())).thenReturn("TESTAB12");
        when(documentCrypto.fingerprint(request.getPassengerDocument())).thenReturn("fingerprint");
        when(eventRepository.existsByTripIdAndDocumentFingerprint(tripId, "fingerprint")).thenReturn(true);

        assertThrows(DuplicatePassengerBoardingException.class,
            () -> service.register(tripId, driverId, request));
        verify(eventRepository, never()).saveAndFlush(any());
    }

    @Test
    void acceptsOfflineBoardingCapturedBeforeTripCompletion() {
        UUID tripId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        UUID truckId = UUID.randomUUID();
        CreatePassengerBoardingRequest request = request(UUID.randomUUID());
        Trip trip = Trip.builder()
            .id(tripId)
            .assignedDriverId(driverId)
            .assignedTruckId(truckId)
            .status(TripStatus.COMPLETED)
            .startedAt(Instant.parse("2026-12-05T11:00:00Z"))
            .completedAt(Instant.parse("2026-12-05T13:00:00Z"))
            .build();
        when(eventRepository.findByClientEventId(request.getClientEventId())).thenReturn(Optional.empty());
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(documentCrypto.normalize(request.getPassengerDocument())).thenReturn("TESTAB12");
        when(documentCrypto.fingerprint(request.getPassengerDocument())).thenReturn("fingerprint");
        when(documentCrypto.encrypt(request.getPassengerDocument())).thenReturn("v1:encrypted");
        when(documentCrypto.lastFour(request.getPassengerDocument())).thenReturn("AB12");
        when(eventRepository.existsByTripIdAndDocumentFingerprint(tripId, "fingerprint")).thenReturn(false);
        when(eventRepository.saveAndFlush(any(PassengerBoardingEvent.class))).thenAnswer(invocation -> {
            PassengerBoardingEvent event = invocation.getArgument(0);
            event.setId(UUID.randomUUID());
            return event;
        });

        assertEquals("****AB12", service.register(tripId, driverId, request).getMaskedDocument());
    }

    @Test
    void returnsExistingEventWhenAnOfflineRetryUsesSameClientEventId() {
        UUID tripId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        UUID clientEventId = UUID.randomUUID();
        PassengerBoardingEvent existing = PassengerBoardingEvent.builder()
            .id(eventId)
            .clientEventId(clientEventId)
            .tripId(tripId)
            .driverId(driverId)
            .truckId(UUID.randomUUID())
            .documentLastFour("AB12")
            .capturedAt(Instant.now())
            .build();
        Trip trip = Trip.builder()
            .id(tripId)
            .assignedDriverId(driverId)
            .status(TripStatus.COMPLETED)
            .build();
        CreatePassengerBoardingRequest request = request(clientEventId);
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(eventRepository.findByClientEventId(clientEventId)).thenReturn(Optional.of(existing));

        PassengerBoardingEventResponse response = service.register(tripId, driverId, request);

        assertEquals(eventId, response.getId());
        assertEquals("****AB12", response.getMaskedDocument());
        verify(tripRepository).findById(tripId);
        verify(eventRepository, never()).save(any());
    }

    @Test
    void rejectsOfflineRetryAfterDriverIsReassigned() {
        UUID tripId = UUID.randomUUID();
        UUID formerDriverId = UUID.randomUUID();
        UUID currentDriverId = UUID.randomUUID();
        UUID clientEventId = UUID.randomUUID();
        Trip trip = Trip.builder()
            .id(tripId)
            .assignedDriverId(currentDriverId)
            .status(TripStatus.COMPLETED)
            .build();
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));

        assertThrows(PassengerBoardingNotAllowedException.class,
            () -> service.register(tripId, formerDriverId, request(clientEventId)));
        verify(eventRepository, never()).findByClientEventId(clientEventId);
        verify(eventRepository, never()).save(any());
    }

    private static CreatePassengerBoardingRequest request(UUID eventId) {
        CreatePassengerBoardingRequest request = new CreatePassengerBoardingRequest();
        request.setClientEventId(eventId);
        request.setPassengerDocument("TEST-AB12");
        request.setSector("Centro");
        request.setShift("Mañana");
        request.setLatitude(-34.6);
        request.setLongitude(-58.4);
        request.setCapturedAt(Instant.parse("2026-12-05T12:00:00Z"));
        request.setCaptureMethod(PassengerCaptureMethod.MANUAL);
        return request;
    }
}
