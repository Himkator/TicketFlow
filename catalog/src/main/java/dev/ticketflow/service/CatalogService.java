package dev.ticketflow.service;

import dev.ticketflow.Event;
import dev.ticketflow.Messaging;
import dev.ticketflow.cache.CatalogCache;
import dev.ticketflow.dto.Concert;
import dev.ticketflow.dto.CreateConcert;
import dev.ticketflow.error.InvalidRequestException;
import dev.ticketflow.repository.CatalogRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {
    private final CatalogRepository concerts;
    private final CatalogCache cache;
    private final Messaging messaging;

    public CatalogService(CatalogRepository concerts, CatalogCache cache, Messaging messaging) {
        this.concerts = concerts;
        this.cache = cache;
        this.messaging = messaging;
    }

    public List<Concert> listUpcoming() {
        return cache.read().orElseGet(() -> {
            List<Concert> result = concerts.upcoming();
            cache.write(result);
            return result;
        });
    }

    @Transactional
    public long create(CreateConcert request) {
        if (request.title() == null || request.title().isBlank()
                || request.venue() == null || request.venue().isBlank()) {
            throw new InvalidRequestException("Title and venue are required");
        }
        if (request.startsAt() == null || !request.startsAt().isAfter(Instant.now())) {
            throw new InvalidRequestException("Choose a future start time");
        }
        if (request.price() < 1 || request.capacity() < 1 || request.capacity() > 10000) {
            throw new InvalidRequestException("Use a positive price and capacity between 1 and 10000");
        }
        long id = concerts.insert(request);
        messaging.enqueue(Event.concert(id, request.capacity(), request.price(), request.startsAt()));
        return id;
    }
}
