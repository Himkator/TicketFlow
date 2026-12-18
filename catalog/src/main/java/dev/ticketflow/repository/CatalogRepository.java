package dev.ticketflow.repository;

import dev.ticketflow.dto.Concert;
import dev.ticketflow.dto.CreateConcert;
import java.sql.Timestamp;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Repository;

@Repository
public class CatalogRepository {
    private static final Logger log = LoggerFactory.getLogger(CatalogRepository.class);
    private static final String UPCOMING = """
            select id, title, venue, starts_at, price, capacity
            from concerts where starts_at > now() order by starts_at
            """;
    private static final RowMapper<Concert> MAPPER = (rs, i) -> new Concert(
            rs.getLong("id"), rs.getString("title"), rs.getString("venue"),
            rs.getTimestamp("starts_at").toInstant(), rs.getInt("price"), rs.getInt("capacity"));

    private final JdbcTemplate primary;
    private final JdbcTemplate replica;

    public CatalogRepository(JdbcTemplate primary, @Value("${replica.url}") String url,
                             @Value("${spring.datasource.username}") String username,
                             @Value("${spring.datasource.password}") String password) {
        this.primary = primary;
        this.replica = new JdbcTemplate(new DriverManagerDataSource(url, username, password));
    }

    public List<Concert> upcoming() {
        try {
            return replica.query(UPCOMING, MAPPER);
        } catch (DataAccessException ex) {
            log.warn("Replica unavailable, reading primary: {}", ex.getMessage());
            return primary.query(UPCOMING, MAPPER);
        }
    }

    public long insert(CreateConcert request) {
        return primary.queryForObject("""
                insert into concerts(title, venue, starts_at, price, capacity)
                values (?, ?, ?, ?, ?) returning id
                """, Long.class, request.title(), request.venue(), Timestamp.from(request.startsAt()),
                request.price(), request.capacity());
    }
}
