package dev.ticketflow.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.ticketflow.dto.Concert;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class CatalogCache {
    private static final Logger log = LoggerFactory.getLogger(CatalogCache.class);
    private static final String KEY = "ticketflow:concerts";

    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    public CatalogCache(StringRedisTemplate redis, ObjectMapper json) {
        this.redis = redis;
        this.json = json;
    }

    public Optional<List<Concert>> read() {
        try {
            String value = redis.opsForValue().get(KEY);
            if (value != null) {
                return Optional.of(json.readValue(value, new TypeReference<List<Concert>>() {}));
            }
        } catch (DataAccessException | JsonProcessingException ex) {
            log.warn("Catalog cache read failed: {}", ex.getMessage());
        }
        return Optional.empty();
    }

    public void write(List<Concert> concerts) {
        try {
            redis.opsForValue().set(KEY, json.writeValueAsString(concerts), Duration.ofSeconds(10));
        } catch (DataAccessException | JsonProcessingException ex) {
            log.warn("Catalog cache write failed: {}", ex.getMessage());
        }
    }
}
