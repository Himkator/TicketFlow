package dev.ticketflow.service;

import dev.ticketflow.Event;
import dev.ticketflow.Messaging;
import dev.ticketflow.dto.Notification;
import dev.ticketflow.repository.NotificationRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
    private final NotificationRepository notifications;
    private final Messaging messaging;

    public NotificationService(NotificationRepository notifications, Messaging messaging) {
        this.notifications = notifications;
        this.messaging = messaging;
    }

    public List<Notification> lookup(UUID bookingId) {
        return notifications.findByBooking(bookingId);
    }

    @Transactional
    public void handle(Event event) {
        if (!messaging.firstDelivery(event)) return;
        String message = event.type().equals("BookingConfirmed")
                ? "Ticket %s / concert %d / seat %d".formatted(event.bookingId(), event.concert(), event.seat())
                : event.type();
        notifications.save(event.eventId(), event.bookingId(), message);
    }
}
