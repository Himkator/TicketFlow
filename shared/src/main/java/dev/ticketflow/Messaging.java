package dev.ticketflow;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class Messaging {
    private final JdbcTemplate db;
    private final ObjectMapper json;

    public Messaging(JdbcTemplate db, ObjectMapper json) {
        this.db = db;
        this.json = json;
    }

    // Both writes must participate in the caller's business transaction.
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(Event event) {
        try {
            db.update("insert into outbox(message) values (?)", json.writeValueAsString(event));
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Cannot encode event", ex);
        }
    }

    public Event decode(String payload) {
        try {
            Event event = json.readValue(payload, Event.class);
            if (event == null || event.version() != 1 || event.eventId() == null || event.type() == null) {
                throw new IllegalArgumentException("Invalid event or unsupported version");
            }
            return event;
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Invalid JSON event", ex);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public boolean firstDelivery(Event event) {
        return db.update("insert into inbox(event_id) values (?) on conflict do nothing", event.eventId()) == 1;
    }
}
