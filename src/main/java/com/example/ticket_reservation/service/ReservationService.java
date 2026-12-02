package com.example.ticket_reservation.service;

import com.example.ticket_reservation.dto.ReservationRequest;
import com.example.ticket_reservation.dto.ReservationResponse;
import com.example.ticket_reservation.dto.ReservationUpdateRequest;
import com.example.ticket_reservation.exception.ApiException;
import com.example.ticket_reservation.model.*;
import com.example.ticket_reservation.repository.EventRepository;
import com.example.ticket_reservation.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final EventRepository eventRepository;
    private final EventService eventService;
    private final AuthService authService;

    public ReservationResponse createReservation(ReservationRequest request, String username) {
        AppUser customer = authService.getUserEntityByUsername(username);
        Event existingEvent = eventService.getEventEntityById(request.eventId());

        if (existingEvent.getEventDate().isBefore(LocalDateTime.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot book tickets for a past event");
        }

        // Atomically decrement seats
        Event updatedEvent = eventService.takeSeatsAtomically(request.eventId(), request.seats());

        String code = "TKT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        double totalAmount = updatedEvent.getTicketPrice() * request.seats();

        Reservation reservation = Reservation.builder()
                .reservationCode(code)
                .customerId(customer.getId())
                .eventId(updatedEvent.getId())
                .seats(request.seats())
                .totalAmount(totalAmount)
                .status(ReservationStatus.CONFIRMED)
                .reservationDate(LocalDateTime.now())
                .build();

        return toResponse(reservationRepository.save(reservation));
    }

    public ReservationResponse updateReservation(String id, ReservationUpdateRequest request, String username) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reservation not found: " + id));

        AppUser currentUser = authService.getUserEntityByUsername(username);

        if (currentUser.getRole() != Role.ADMIN && !reservation.getCustomerId().equals(currentUser.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only update your own reservations");
        }

        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, "Cannot update a cancelled reservation");
        }

        int oldSeats = reservation.getSeats();
        int newSeats = request.seats();
        int diff = newSeats - oldSeats;

        Event event = eventService.getEventEntityById(reservation.getEventId());

        if (diff > 0) {
            event = eventService.takeSeatsAtomically(reservation.getEventId(), diff);
        } else if (diff < 0) {
            eventService.releaseSeatsAtomically(reservation.getEventId(), -diff);
            event = eventService.getEventEntityById(reservation.getEventId());
        }

        reservation.setSeats(newSeats);
        reservation.setTotalAmount(event.getTicketPrice() * newSeats);

        return toResponse(reservationRepository.save(reservation));
    }

    public List<ReservationResponse> getMyReservations(String username) {
        AppUser customer = authService.getUserEntityByUsername(username);
        return reservationRepository.findByCustomerId(customer.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    public List<ReservationResponse> getAllOrOrganizerReservations(String username) {
        AppUser user = authService.getUserEntityByUsername(username);

        if (user.getRole() == Role.ADMIN) {
            return reservationRepository.findAll().stream()
                    .map(this::toResponse)
                    .toList();
        }

        // ORGANIZER views reservations only for their own events
        List<String> organizerEventIds = eventRepository.findByOrganizerId(user.getId()).stream()
                .map(Event::getId)
                .toList();

        return reservationRepository.findByEventIdIn(organizerEventIds).stream()
                .map(this::toResponse)
                .toList();
    }

    public ReservationResponse cancelReservation(String id, String username) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reservation not found: " + id));

        AppUser currentUser = authService.getUserEntityByUsername(username);

        // CUSTOMER can only cancel own reservation; ADMIN can cancel any
        if (currentUser.getRole() != Role.ADMIN && !reservation.getCustomerId().equals(currentUser.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only cancel your own reservations");
        }

        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, "Reservation is already cancelled");
        }

        reservation.setStatus(ReservationStatus.CANCELLED);
        Reservation saved = reservationRepository.save(reservation);

        // Release seats back to the event atomically
        eventService.releaseSeatsAtomically(reservation.getEventId(), reservation.getSeats());

        return toResponse(saved);
    }

    private ReservationResponse toResponse(Reservation r) {
        return new ReservationResponse(
                r.getId(),
                r.getReservationCode(),
                r.getCustomerId(),
                r.getEventId(),
                r.getSeats(),
                r.getTotalAmount(),
                r.getStatus(),
                r.getReservationDate()
        );
    }
}