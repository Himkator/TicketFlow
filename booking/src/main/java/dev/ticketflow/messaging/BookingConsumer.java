package dev.ticketflow.messaging;

import dev.ticketflow.Messaging;
import dev.ticketflow.config.KafkaConfig;
import dev.ticketflow.service.BookingService;
import java.util.Set;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class BookingConsumer {
    private static final Set<String> TYPES = Set.of("ConcertCreated", "PaymentSucceeded", "PaymentFailed");

    private final Messaging messaging;
    private final BookingService service;

    public BookingConsumer(Messaging messaging, BookingService service) {
        this.messaging = messaging;
        this.service = service;
    }

    @KafkaListener(topics = KafkaConfig.TOPIC, groupId = "bookings")
    public void consume(String payload) {
        var event = messaging.decode(payload);
        if (TYPES.contains(event.type())) {
            service.handle(event);
        }
    }
}
