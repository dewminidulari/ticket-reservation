package com.example.ticket_reservation.dto;

import com.example.ticket_reservation.model.Role;

public record UserUpdateRequest(
        String fullName,
        Role role,
        String password
) {}