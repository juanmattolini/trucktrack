package com.trucktrack.location.dto;

import com.trucktrack.location.model.PassengerCaptureMethod;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
public class CreatePassengerBoardingRequest {

    @NotNull
    private UUID clientEventId;

    @NotBlank
    @Size(min = 6, max = 32)
    private String passengerDocument;

    @NotBlank
    @Size(max = 100)
    private String sector;

    @NotBlank
    @Size(max = 50)
    private String shift;

    @NotNull
    @DecimalMin("-90.0")
    @DecimalMax("90.0")
    private Double latitude;

    @NotNull
    @DecimalMin("-180.0")
    @DecimalMax("180.0")
    private Double longitude;

    @NotNull
    private Instant capturedAt;

    @NotNull
    private PassengerCaptureMethod captureMethod;
}
