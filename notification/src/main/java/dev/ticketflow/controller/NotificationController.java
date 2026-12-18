package dev.ticketflow.controller;

import dev.ticketflow.dto.Notification;
import dev.ticketflow.service.NotificationService;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
public class NotificationController {
    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping("/notifications/{id}")
    public List<Notification> lookup(@PathVariable UUID id) {
        return service.lookup(id);
    }
}
