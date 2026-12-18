package dev.ticketflow.messaging;

import dev.ticketflow.Messaging;
import dev.ticketflow.config.KafkaConfig;
import dev.ticketflow.service.NotificationService;
import java.util.Set;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationConsumer {
    private static final Set<String> TYPES = Set.of("BookingConfirmed", "BookingCancelled", "BookingExpired", "PaymentRefunded");

    private final Messaging messaging;
    private final NotificationService service;

    public NotificationConsumer(Messaging messaging, NotificationService service) {
        this.messaging = messaging;
        this.service = service;
    }

    @KafkaListener(topics = KafkaConfig.TOPIC, groupId = "notifications")
    public void consume(String payload) {
        var event = messaging.decode(payload);
        if (TYPES.contains(event.type())) {
            service.handle(event);
        }
    }
}
