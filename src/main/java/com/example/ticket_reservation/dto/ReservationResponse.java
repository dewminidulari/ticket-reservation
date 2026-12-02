package com.example.ticket_reservation.dto;

import com.example.ticket_reservation.model.ReservationStatus;

import java.time.LocalDateTime;

public record ReservationResponse(

    String id,

    String reservationCode,

    String customerId,

    String eventId,

    Integer seats,

    Double totalAmount,

    ReservationStatus status,

    LocalDateTime reservationDate

) {}
