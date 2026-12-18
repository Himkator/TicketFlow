package dev.ticketflow.messaging;

import dev.ticketflow.Messaging;
import dev.ticketflow.config.KafkaConfig;
import dev.ticketflow.service.PaymentService;
import java.util.Set;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class PaymentConsumer {
    private static final Set<String> TYPES = Set.of("BookingCreated", "BookingExpired", "RefundRequested");

    private final Messaging messaging;
    private final PaymentService service;

    public PaymentConsumer(Messaging messaging, PaymentService service) {
        this.messaging = messaging;
        this.service = service;
    }

    @KafkaListener(topics = KafkaConfig.TOPIC, groupId = "payments")
    public void consume(String payload) {
        var event = messaging.decode(payload);
        if (TYPES.contains(event.type())) {
            service.handle(event);
        }
    }
}
