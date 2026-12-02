package com.example.ticket_reservation.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ReservationRequest(

    @NotBlank(message = "Event ID is required")
    String eventId,

    @NotNull(message = "Number of seats is required")
    @Min(value = 1, message = "Minimum reservation is 1 seat")
    @Max(value = 10, message = "Maximum reservation is 10 seats")
    Integer seats

) {}
