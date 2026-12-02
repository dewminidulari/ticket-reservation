package com.example.ticket_reservation.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ReservationUpdateRequest(
        @NotNull(message = "Seats count is required")
        @Min(value = 1, message = "Minimum 1 seat required")
        @Max(value = 10, message = "Maximum 10 seats allowed")
        Integer seats
) {}
