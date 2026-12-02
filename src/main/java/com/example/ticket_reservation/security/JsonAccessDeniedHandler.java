
package com.example.ticket_reservation.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class JsonAccessDeniedHandler
        implements AccessDeniedHandler {

    private final ErrorResponseWriter errorWriter;

    public JsonAccessDeniedHandler(
            ErrorResponseWriter errorWriter
    ) {
        this.errorWriter = errorWriter;
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException exception
    ) throws IOException, ServletException {

        errorWriter.write(
            response,
            HttpServletResponse.SC_FORBIDDEN,
            "You do not have permission to access this resource"
        );
    }
}
