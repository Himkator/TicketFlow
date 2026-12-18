package dev.ticketflow.service;

import dev.ticketflow.Event;
import dev.ticketflow.Messaging;
import dev.ticketflow.dto.Booking;
import dev.ticketflow.dto.ReserveSeat;
import dev.ticketflow.dto.Seat;
import dev.ticketflow.error.ConflictException;
import dev.ticketflow.error.InvalidRequestException;
import dev.ticketflow.error.MissingException;
import dev.ticketflow.repository.BookingRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
    private final BookingRepository bookings;
    private final Messaging messaging;
    private final int holdSeconds;

    public BookingService(BookingRepository bookings, Messaging messaging,
                          @Value("${hold.seconds:300}") int holdSeconds) {
        this.bookings = bookings;
        this.messaging = messaging;
        this.holdSeconds = holdSeconds;
    }

    public List<Seat> seats(long concert) {
        return bookings.seats(concert);
    }

    public Booking get(UUID id) {
        return bookings.find(id).orElseThrow(() -> new MissingException("Booking not found"));
    }

    public List<Booking> history(String customer) {
        return bookings.forCustomer(customer);
    }

    @Transactional
    public Booking reserve(UUID id, ReserveSeat request) {
        if (request.customer() == null || request.customer().isBlank() || request.customer().length() > 100
                || request.concert() < 1 || request.seat() < 1) {
            throw new InvalidRequestException("Provide a customer and positive concert and seat numbers");
        }
        // Serialize retries even when the original request has not committed yet.
        bookings.lockRequest(id);
        var existing = bookings.find(id);
        if (existing.isPresent()) {
            if (!existing.get().matches(request)) {
                throw new ConflictException("Idempotency key belongs to a different request");
            }
            return existing.get();
        }
        Booking booking = bookings.claim(id, request, holdSeconds)
                .orElseThrow(() -> new ConflictException("Seat unavailable"));
        recordChange(booking, "BookingCreated");
        return booking;
    }

    @Transactional
    public void expire() {
        for (UUID id : bookings.lockExpired()) {
            finish(id, "EXPIRED", "BookingExpired");
        }
    }

    @Transactional
    public void handle(Event event) {
        if (!messaging.firstDelivery(event)) return;
        if ("ConcertCreated".equals(event.type())) {
            bookings.createSeats(event.concert(), event.amount(), event.startsAt(), event.capacity());
            return;
        }
        handlePayment(event);
    }

    private void handlePayment(Event event) {
        UUID id = event.bookingId();
        boolean paid = "PaymentSucceeded".equals(event.type());
        String status = bookings.lockStatus(id);
        if ("CONFIRMED".equals(status)) return;

        if ("PENDING".equals(status)) {
            if (bookings.expired(id)) {
                finish(id, "EXPIRED", "BookingExpired");
            } else if (paid) {
                finish(id, "CONFIRMED", "BookingConfirmed");
                return;
            } else {
                finish(id, "CANCELLED", "BookingCancelled");
            }
        }
        // A successful charge cannot revive a released hold.
        if (paid) messaging.enqueue(event.next("RefundRequested"));
    }

    private void finish(UUID id, String status, String type) {
        Booking booking = bookings.finish(id, status);
        if (!"CONFIRMED".equals(status)) bookings.releaseSeat(id);
        recordChange(booking, type);
    }

    private void recordChange(Booking booking, String type) {
        bookings.appendHistory(booking);
        messaging.enqueue(Event.of(type, booking.id(), booking.concert(), booking.seat(), booking.amount()));
    }
}
