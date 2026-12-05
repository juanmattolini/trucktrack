package com.trucktrack.location.service;

public class PassengerBoardingNotAllowedException extends RuntimeException {
    public PassengerBoardingNotAllowedException(String message) {
        super(message);
    }
}
