package com.trucktrack.location.controller;

import com.trucktrack.common.dto.PageResponse;
import com.trucktrack.location.dto.PassengerBoardingEventResponse;
import com.trucktrack.location.dto.PassengerBoardingSummaryResponse;
import com.trucktrack.location.service.PassengerBoardingService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/admin/passengers")
@PreAuthorize("hasAnyRole('ADMIN', 'DISPATCHER', 'FLEET_MANAGER')")
@RequiredArgsConstructor
public class AdminPassengerController {

    private final PassengerBoardingService passengerBoardingService;

    @GetMapping
    public PageResponse<PassengerBoardingEventResponse> search(
            @RequestParam(required = false) UUID tripId,
            @RequestParam(required = false) UUID truckId,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return passengerBoardingService.search(tripId, truckId, startDate, endDate, page, Math.min(size, 100));
    }

    @GetMapping("/summary")
    public PassengerBoardingSummaryResponse summary(
            @RequestParam(required = false) UUID tripId,
            @RequestParam(required = false) UUID truckId,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate) {
        return passengerBoardingService.summary(tripId, truckId, startDate, endDate);
    }
}
