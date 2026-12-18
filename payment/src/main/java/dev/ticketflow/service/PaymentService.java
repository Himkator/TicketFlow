package dev.ticketflow.service;

import dev.ticketflow.Event;
import dev.ticketflow.Messaging;
import dev.ticketflow.dto.Payment;
import dev.ticketflow.repository.PaymentRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import dev.ticketflow.error.ConflictException;

@Service
public class PaymentService {
    private final PaymentRepository payments;
    private final Messaging messaging;

    public PaymentService(PaymentRepository payments, Messaging messaging) {
        this.payments = payments;
        this.messaging = messaging;
    }

    public List<Payment> lookup(UUID id) {
        return payments.find(id);
    }

    @Transactional
    public String decide(UUID id, boolean success) {
        String status = success ? "PAID" : "FAILED";
        int amount = payments.transition(id, "PENDING", status)
                .orElseThrow(() -> new ConflictException("Payment unavailable or already decided"));
        String type = success ? "PaymentSucceeded" : "PaymentFailed";
        messaging.enqueue(Event.of(type, id, 0, 0, amount));
        return status;
    }

    @Transactional
    public void handle(Event event) {
        if (!messaging.firstDelivery(event)) return;
        UUID id = event.bookingId();
        switch (event.type()) {
            case "BookingCreated" -> payments.create(id, event.amount());
            case "BookingExpired" -> payments.transition(id, "PENDING", "VOID");
            case "RefundRequested" -> {
                if (payments.transition(id, "PAID", "REFUNDED").isPresent()) {
                    messaging.enqueue(event.next("PaymentRefunded"));
                }
            }
            default -> throw new IllegalArgumentException("Unexpected payment event");
        }
    }
}
