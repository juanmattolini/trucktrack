package com.trucktrack.location.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StartTripMetadataRequest {

    @NotBlank
    @Size(max = 100)
    private String sector;

    @NotBlank
    @Size(max = 50)
    private String shift;
}
