package dev.ticketflow.repository;

import dev.ticketflow.dto.Notification;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationRepository {
    private final JdbcTemplate db;

    public NotificationRepository(JdbcTemplate db) {
        this.db = db;
    }

    public List<Notification> findByBooking(UUID id) {
        return db.query("""
                select event_id, message, created_at from notifications
                where booking_id = ? order by created_at
                """, (rs, i) -> new Notification(rs.getObject("event_id", UUID.class), id,
                rs.getString("message"), rs.getTimestamp("created_at").toInstant()), id);
    }

    public void save(UUID eventId, UUID bookingId, String message) {
        db.update("insert into notifications(event_id, booking_id, message) values (?, ?, ?)",
                eventId, bookingId, message);
    }
}
