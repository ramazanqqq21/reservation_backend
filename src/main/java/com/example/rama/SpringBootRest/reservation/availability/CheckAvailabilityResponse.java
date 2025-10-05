package com.example.rama.SpringBootRest.reservation.availability;

public record CheckAvailabilityResponse(

        String message,
        AvailabilityStatus status
) {
}
