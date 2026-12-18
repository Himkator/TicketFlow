package dev.ticketflow.messaging;

import dev.ticketflow.Messaging;
import dev.ticketflow.config.KafkaConfig;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OutboxProducer {
    private static final Logger log = LoggerFactory.getLogger(OutboxProducer.class);
    private record Pending(long id, String message) {}

    private final JdbcTemplate db;
    private final Messaging messaging;
    private final KafkaTemplate<String,String> kafka;

    public OutboxProducer(JdbcTemplate db, Messaging messaging, KafkaTemplate<String,String> kafka) {
        this.db = db;
        this.messaging = messaging;
        this.kafka = kafka;
    }

    // A crash after acknowledgement but before commit can cause redelivery.
    @Scheduled(fixedDelay = 400)
    @Transactional(rollbackFor = Exception.class)
    public void relay() throws Exception {
        var batch = db.query("""
                select id, message from outbox where sent_at is null
                order by id limit 25 for update skip locked
                """, (rs, i) -> new Pending(rs.getLong("id"), rs.getString("message")));
        for (Pending row : batch) {
            var event = messaging.decode(row.message());
            String key = event.bookingId() == null ? "concert-" + event.concert() : event.bookingId().toString();
            kafka.send(KafkaConfig.TOPIC, key, row.message()).get(6, TimeUnit.SECONDS);
            db.update("update outbox set sent_at = now() where id = ?", row.id());
            log.info("Published {} eventId={} key={}", event.type(), event.eventId(), key);
        }
    }
}
