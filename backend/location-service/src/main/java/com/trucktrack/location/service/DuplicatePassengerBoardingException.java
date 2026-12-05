package com.trucktrack.location.service;

public class DuplicatePassengerBoardingException extends RuntimeException {
    public DuplicatePassengerBoardingException() {
        super("This passenger is already registered for the trip.");
    }
}
