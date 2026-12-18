package dev.ticketflow.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.UUID;

public record Notification(@JsonProperty("event_id") UUID eventId,
                           @JsonProperty("booking_id") UUID bookingId,
                           String message,
                           @JsonProperty("created_at") Instant createdAt) {}
