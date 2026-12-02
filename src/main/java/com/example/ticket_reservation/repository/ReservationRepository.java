package com.example.ticket_reservation.repository;

import com.example.ticket_reservation.model.Reservation;
import com.example.ticket_reservation.model.ReservationStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface ReservationRepository
        extends MongoRepository<Reservation, String> {

    List<Reservation> findByCustomerId(String customerId);

    List<Reservation> findByEventId(String eventId);

    List<Reservation> findByStatus(ReservationStatus status);

    List<Reservation> findByCustomerIdAndStatus(
            String customerId,
            ReservationStatus status
    );

    List<Reservation> findByEventIdIn(List<String> eventIds);

    boolean existsByEventIdAndStatus(
            String eventId,
            ReservationStatus status
    );

    boolean existsByCustomerIdAndStatus(
            String customerId,
            ReservationStatus status
    );

    long countByStatus(ReservationStatus status);
}