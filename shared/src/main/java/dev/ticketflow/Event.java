package dev.ticketflow;

import java.time.Instant;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Event(UUID eventId, String type, int version, Instant occurredAt,
                    UUID bookingId, long concert, int seat, int amount, Integer capacity, Instant startsAt) {
    public static Event of(String type, UUID bookingId, long concert, int seat, int amount) {
        return new Event(UUID.randomUUID(), type, 1, Instant.now(), bookingId, concert, seat, amount, null, null);
    }

    public static Event concert(long id, int capacity, int price, Instant startsAt) {
        return new Event(UUID.randomUUID(), "ConcertCreated", 1, Instant.now(), null, id, 0, price, capacity, startsAt);
    }

    public Event next(String type) {
        return of(type, bookingId, concert, seat, amount);
    }
}
