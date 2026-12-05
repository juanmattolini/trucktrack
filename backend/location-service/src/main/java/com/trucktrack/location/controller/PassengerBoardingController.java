package com.trucktrack.location.controller;

import com.trucktrack.common.dto.PageResponse;
import com.trucktrack.common.security.GatewayUserPrincipal;
import com.trucktrack.location.dto.CreatePassengerBoardingRequest;
import com.trucktrack.location.dto.PassengerBoardingEventResponse;
import com.trucktrack.location.service.PassengerBoardingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.AccessDeniedException;

import java.util.UUID;

@RestController
@RequestMapping("/location/v1/trips/{tripId}/passengers")
@RequiredArgsConstructor
public class PassengerBoardingController {

    private final PassengerBoardingService passengerBoardingService;

    @PostMapping
    public ResponseEntity<PassengerBoardingEventResponse> register(
            @PathVariable UUID tripId,
            @Valid @RequestBody CreatePassengerBoardingRequest request,
            @AuthenticationPrincipal GatewayUserPrincipal principal) {
        if (principal == null || principal.userId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        PassengerBoardingEventResponse response = passengerBoardingService.register(
            tripId, UUID.fromString(principal.userId()), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<PageResponse<PassengerBoardingEventResponse>> getTripPassengers(
            @PathVariable UUID tripId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @AuthenticationPrincipal GatewayUserPrincipal principal) {
        if (principal == null || principal.userId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (!isAuthorizedForTrip(principal.role(), principal.userId(), tripId)) {
            throw new AccessDeniedException("Not authorized to view passenger events for this trip.");
        }
        return ResponseEntity.ok(passengerBoardingService.getForTrip(tripId, page, Math.min(size, 100)));
    }

    private boolean isAuthorizedForTrip(String role, String userId, UUID tripId) {
        if ("ADMIN".equals(role) || "DISPATCHER".equals(role) || "FLEET_MANAGER".equals(role)) {
            return true;
        }
        return passengerBoardingService.isAssignedDriver(tripId, UUID.fromString(userId));
    }
}
