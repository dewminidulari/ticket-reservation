package com.example.ticket_reservation.model;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "events")

public class Event{
    @Id
    private String id;

    private String name;

    private String description;

    private String venue;

    private LocalDateTime eventDate;

    private Integer totalSeats;

    private Integer availableSeats;

    private Double ticketPrice;

    private String organizerId;

    private LocalDateTime createdAt;
}