package dev.ticketflow.controller;

import dev.ticketflow.dto.Concert;
import dev.ticketflow.dto.CreateConcert;
import dev.ticketflow.service.CatalogService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/events")
public class CatalogController {
    private final CatalogService service;

    public CatalogController(CatalogService service) {
        this.service = service;
    }

    @GetMapping
    public List<Concert> events() {
        return service.listUpcoming();
    }

    @PostMapping
    public Map<String, Long> create(@RequestBody CreateConcert request) {
        return Map.of("id", service.create(request));
    }
}
