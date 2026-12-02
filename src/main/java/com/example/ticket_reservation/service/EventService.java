package com.example.ticket_reservation.service;

import com.example.ticket_reservation.dto.EventRequest;
import com.example.ticket_reservation.dto.EventResponse;
import com.example.ticket_reservation.exception.ApiException;
import com.example.ticket_reservation.model.AppUser;
import com.example.ticket_reservation.model.Event;
import com.example.ticket_reservation.model.ReservationStatus;
import com.example.ticket_reservation.model.Role;
import com.example.ticket_reservation.repository.EventRepository;
import com.example.ticket_reservation.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EventService {

    private final EventRepository eventRepository;
    private final ReservationRepository reservationRepository;
    private final AuthService authService;
    private final MongoTemplate mongoTemplate;

    public List<EventResponse> getAllEvents(String search) {
        List<Event> events = (search != null && !search.isBlank())
                ? eventRepository.findByNameContainingIgnoreCase(search)
                : eventRepository.findAll();

        return events.stream().map(this::toResponse).toList();
    }

    public EventResponse getEventById(String id) {
        return toResponse(getEventEntityById(id));
    }

    public EventResponse createEvent(EventRequest request, String username) {
        AppUser organizer = authService.getUserEntityByUsername(username);

        Event event = Event.builder()
                .name(request.name())
                .description(request.description())
                .venue(request.venue())
                .eventDate(request.eventDate())
                .totalSeats(request.totalSeats())
                .availableSeats(request.totalSeats())
                .ticketPrice(request.ticketPrice())
                .organizerId(organizer.getId())
                .createdAt(LocalDateTime.now())
                .build();

        return toResponse(eventRepository.save(event));
    }

    public EventResponse updateEvent(String id, EventRequest request, String username) {
        Event event = getEventEntityById(id);
        AppUser currentUser = authService.getUserEntityByUsername(username);

        // ORGANIZER can only edit own events; ADMIN can edit any
        if (currentUser.getRole() != Role.ADMIN && !event.getOrganizerId().equals(currentUser.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only update your own events");
        }

        int bookedSeats = event.getTotalSeats() - event.getAvailableSeats();
        if (request.totalSeats() < bookedSeats) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Total seats cannot be less than already booked seats (" + bookedSeats + ")");
        }

        event.setName(request.name());
        event.setDescription(request.description());
        event.setVenue(request.venue());
        event.setEventDate(request.eventDate());
        event.setTotalSeats(request.totalSeats());
        event.setAvailableSeats(request.totalSeats() - bookedSeats);
        event.setTicketPrice(request.ticketPrice());

        return toResponse(eventRepository.save(event));
    }

    public void deleteEvent(String id) {
        Event event = getEventEntityById(id);

        if (reservationRepository.existsByEventIdAndStatus(id, ReservationStatus.CONFIRMED)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Cannot delete event with active confirmed reservations");
        }

        eventRepository.delete(event);
    }

    /**
     * Atomic seat reservation using MongoTemplate to prevent double-booking.
     */
    public Event takeSeatsAtomically(String eventId, int seats) {
        Query query = new Query(Criteria.where("_id").is(eventId)
                .and("availableSeats").gte(seats));
        Update update = new Update().inc("availableSeats", -seats);

        Event updatedEvent = mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().returnNew(true),
                Event.class
        );

        if (updatedEvent == null) {
            if (!eventRepository.existsById(eventId)) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Event not found: " + eventId);
            }
            throw new ApiException(HttpStatus.CONFLICT, "Not enough available seats for this event");
        }

        return updatedEvent;
    }

    /**
     * Atomic seat release when a reservation is cancelled.
     */
    public void releaseSeatsAtomically(String eventId, int seats) {
        Query query = new Query(Criteria.where("_id").is(eventId));
        Update update = new Update().inc("availableSeats", seats);
        mongoTemplate.findAndModify(query, update, Event.class);
    }

    public Event getEventEntityById(String id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Event not found: " + id));
    }

    private EventResponse toResponse(Event event) {
        return new EventResponse(
                event.getId(),
                event.getName(),
                event.getDescription(),
                event.getVenue(),
                event.getEventDate(),
                event.getTotalSeats(),
                event.getAvailableSeats(),
                event.getTicketPrice(),
                event.getOrganizerId()
        );
    }
}