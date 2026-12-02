package com.example.ticket_reservation.config;

import com.example.ticket_reservation.model.AppUser;
import com.example.ticket_reservation.model.Event;
import com.example.ticket_reservation.model.Role;
import com.example.ticket_reservation.repository.EventRepository;
import com.example.ticket_reservation.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
public class DataLoader implements CommandLineRunner {

    private final UserRepository userRepository;
    private final EventRepository eventRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (userRepository.count() == 0) {
            AppUser admin = AppUser.builder()
                    .username("admin")
                    .password(passwordEncoder.encode("admin123"))
                    .fullName("System Administrator")
                    .role(Role.ADMIN)
                    .build();

            AppUser organizer = AppUser.builder()
                    .username("organizer")
                    .password(passwordEncoder.encode("organizer123"))
                    .fullName("Event Organizer")
                    .role(Role.ORGANIZER)
                    .build();

            AppUser customer = AppUser.builder()
                    .username("customer")
                    .password(passwordEncoder.encode("customer123"))
                    .fullName("Default Customer")
                    .role(Role.CUSTOMER)
                    .build();

            List<AppUser> savedUsers = userRepository.saveAll(List.of(admin, organizer, customer));
            AppUser savedOrganizer = savedUsers.get(1);

            if (eventRepository.count() == 0) {
                Event event1 = Event.builder()
                        .name("Kelaniya Tech Summit 2026")
                        .description("Annual Software Engineering & AI Symposium")
                        .venue("University of Kelaniya Auditorium")
                        .eventDate(LocalDateTime.of(2027, 5, 15, 9, 0))
                        .totalSeats(100)
                        .availableSeats(100)
                        .ticketPrice(1500.0)
                        .organizerId(savedOrganizer.getId())
                        .createdAt(LocalDateTime.now())
                        .build();

                Event event2 = Event.builder()
                        .name("Colombo Acoustic Night")
                        .description("Live Indie & Acoustic Music Festival")
                        .venue("Nelum Pokuna Outdoor Arena, Colombo")
                        .eventDate(LocalDateTime.of(2027, 8, 20, 19, 0))
                        .totalSeats(50)
                        .availableSeats(50)
                        .ticketPrice(2500.0)
                        .organizerId(savedOrganizer.getId())
                        .createdAt(LocalDateTime.now())
                        .build();

                eventRepository.saveAll(List.of(event1, event2));
            }
        }
    }
}