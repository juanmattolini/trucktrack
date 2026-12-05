package com.trucktrack.location.service;

public class TripActionNotAllowedException extends RuntimeException {
    public TripActionNotAllowedException(String message) {
        super(message);
    }
}
