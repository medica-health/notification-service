package com.cdac.notification.security;

import com.cdac.notification.common.ApiResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * 401 and 403 responses from the security filter chain, written as the standard envelope.
 * An expired token answers {@code "Token expired"}: the BFF uses that message to refresh once and retry.
 */
public final class JsonErrorHandlers {

    private JsonErrorHandlers() {
    }

    public static AuthenticationEntryPoint unauthorized(ObjectMapper mapper) {
        return (request, response, ex) -> {
            boolean expired = ex instanceof InvalidBearerTokenException
                    && ex.getMessage() != null && ex.getMessage().toLowerCase(Locale.ROOT).contains("expired");
            write(mapper, response, HttpStatus.UNAUTHORIZED, expired ? "Token expired" : "Authentication required");
        };
    }

    public static AccessDeniedHandler forbidden(ObjectMapper mapper) {
        return (request, response, ex) ->
                write(mapper, response, HttpStatus.FORBIDDEN, "You do not have permission to perform this action");
    }

    private static void write(ObjectMapper mapper, HttpServletResponse response, HttpStatus status, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        mapper.writeValue(response.getOutputStream(), ApiResponse.error(message, null));
    }
}
