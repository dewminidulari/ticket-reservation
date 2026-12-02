
package com.example.ticket_reservation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(

    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 50)
    String username,

    @NotBlank(message = "Password is required")
    @Size(min = 6, max = 100)
    String password,

    @NotBlank(message = "Full name is required")
    String fullName

) {}
