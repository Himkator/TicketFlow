package dev.ticketflow.repository;

import dev.ticketflow.dto.Booking;
import dev.ticketflow.dto.ReserveSeat;
import dev.ticketflow.dto.Seat;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class BookingRepository {
    private static final RowMapper<Booking> MAPPER = (rs, i) -> new Booking(
            rs.getObject("id", UUID.class), rs.getLong("concert"), rs.getInt("seat"),
            rs.getString("customer"), rs.getInt("amount"), rs.getString("status"),
            rs.getTimestamp("expires_at").toInstant(), rs.getTimestamp("created_at").toInstant());

    private final JdbcTemplate db;

    public BookingRepository(JdbcTemplate db) {
        this.db = db;
    }

    public Optional<Booking> find(UUID id) {
        return db.query("select * from bookings where id = ?", MAPPER, id).stream().findFirst();
    }

    public List<Booking> forCustomer(String customer) {
        return db.query("""
                select * from bookings where customer = ? order by created_at desc limit 100
                """, MAPPER, customer);
    }

    public List<Seat> seats(long concert) {
        return db.query("""
                select seat, price, holder is null and starts_at > now() as available
                from seats where concert = ? order by seat
                """, (rs, i) -> new Seat(rs.getInt("seat"), rs.getInt("price"),
                rs.getBoolean("available")), concert);
    }

    public void createSeats(long concert, int price, Instant startsAt, int capacity) {
        db.update("""
                insert into seats(concert, seat, price, starts_at)
                select ?, n, ?, ? from generate_series(1, ?) n on conflict do nothing
                """, concert, price, Timestamp.from(startsAt), capacity);
    }

    public void lockRequest(UUID id) {
        db.queryForList("select pg_advisory_xact_lock(?)", id.getLeastSignificantBits());
    }

    // Only the writer that successfully claims the seat can insert a booking.
    public Optional<Booking> claim(UUID id, ReserveSeat request, int seconds) {
        return db.query("""
                with claimed as (
                    update seats set holder = ?
                    where concert = ? and seat = ? and holder is null and starts_at > clock_timestamp()
                    returning concert, seat, price, starts_at
                )
                insert into bookings(id, concert, seat, customer, amount, status, expires_at)
                select ?, concert, seat, ?, price, 'PENDING',
                       least(clock_timestamp() + make_interval(secs => ?), starts_at)
                from claimed returning *
                """, MAPPER, id, request.concert(), request.seat(), id, request.customer(), seconds)
                .stream().findFirst();
    }

    public void appendHistory(Booking booking) {
        db.update("insert into history(booking_id, status) values (?, ?)", booking.id(), booking.status());
    }

    public List<UUID> lockExpired() {
        return db.queryForList("""
                select id from bookings where status = 'PENDING' and expires_at <= now()
                order by expires_at limit 100 for update skip locked
                """, UUID.class);
    }

    public String lockStatus(UUID id) {
        return db.queryForObject("select status from bookings where id = ? for update", String.class, id);
    }

    public boolean expired(UUID id) {
        return Boolean.TRUE.equals(db.queryForObject(
                "select expires_at <= clock_timestamp() from bookings where id = ?", Boolean.class, id));
    }

    public Booking finish(UUID id, String status) {
        return db.queryForObject("""
                update bookings set status = ? where id = ? and status = 'PENDING' returning *
                """, MAPPER, status, id);
    }

    public void releaseSeat(UUID id) {
        db.update("update seats set holder = null where holder = ?", id);
    }
}
