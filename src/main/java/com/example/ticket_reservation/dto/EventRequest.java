
package com.example.ticket_reservation.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDateTime;

public record EventRequest(

    @NotBlank(message = "Event name is required")
    String name,

    String description,

    @NotBlank(message = "Venue is required")
    String venue,

    @NotNull(message = "Event date is required")
    @Future(message = "Event date must be in the future")
    LocalDateTime eventDate,

    @NotNull(message = "Total seats are required")
    @Min(value = 1, message = "At least one seat is required")
    Integer totalSeats,

    @NotNull(message = "Ticket price is required")
    @DecimalMin(value = "0.0", inclusive = false)
    Double ticketPrice

) {}
