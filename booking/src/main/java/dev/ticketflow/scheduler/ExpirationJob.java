package dev.ticketflow.scheduler;

import dev.ticketflow.service.BookingService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ExpirationJob {
    private final BookingService service;

    public ExpirationJob(BookingService service) {
        this.service = service;
    }

    @Scheduled(fixedDelay = 2000)
    public void releaseExpiredHolds() {
        service.expire();
    }
}
