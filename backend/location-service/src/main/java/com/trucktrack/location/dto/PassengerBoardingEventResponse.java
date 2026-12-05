package com.trucktrack.location.dto;

import com.trucktrack.location.model.PassengerBoardingEvent;
import com.trucktrack.location.model.PassengerCaptureMethod;
import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.UUID;

@Value
@Builder
public class PassengerBoardingEventResponse {
    UUID id;
    UUID tripId;
    UUID driverId;
    UUID truckId;
    String maskedDocument;
    String sector;
    String shift;
    Double latitude;
    Double longitude;
    PassengerCaptureMethod captureMethod;
    Instant capturedAt;

    public static PassengerBoardingEventResponse fromEntity(PassengerBoardingEvent event) {
        return PassengerBoardingEventResponse.builder()
            .id(event.getId())
            .tripId(event.getTripId())
            .driverId(event.getDriverId())
            .truckId(event.getTruckId())
            .maskedDocument("****" + event.getDocumentLastFour())
            .sector(event.getSector())
            .shift(event.getShift())
            .latitude(event.getLatitude().doubleValue())
            .longitude(event.getLongitude().doubleValue())
            .captureMethod(event.getCaptureMethod())
            .capturedAt(event.getCapturedAt())
            .build();
    }
}
