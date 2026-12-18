package dev.ticketflow.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.UUID;

public record Booking(UUID id, long concert, int seat, String customer, int amount, String status,
                      @JsonProperty("expires_at") Instant expiresAt,
                      @JsonProperty("created_at") Instant createdAt) {
    public boolean matches(ReserveSeat request) {
        return concert == request.concert() && seat == request.seat() && customer.equals(request.customer());
    }
}
