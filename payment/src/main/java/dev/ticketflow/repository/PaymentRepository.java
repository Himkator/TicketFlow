package dev.ticketflow.repository;

import dev.ticketflow.dto.Payment;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentRepository {
    private final JdbcTemplate db;

    public PaymentRepository(JdbcTemplate db) {
        this.db = db;
    }

    public List<Payment> find(UUID id) {
        return db.query("select id, amount, status from payments where id = ?",
                (rs, i) -> new Payment(id, rs.getInt("amount"), rs.getString("status")), id);
    }

    public void create(UUID id, int amount) {
        db.update("insert into payments(id, amount, status) values (?, ?, 'PENDING') on conflict do nothing",
                id, amount);
    }

    public Optional<Integer> transition(UUID id, String from, String to) {
        return db.queryForList("""
                update payments set status = ? where id = ? and status = ? returning amount
                """, Integer.class, to, id, from).stream().findFirst();
    }
}
