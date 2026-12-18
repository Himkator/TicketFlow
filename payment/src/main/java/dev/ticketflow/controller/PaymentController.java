package dev.ticketflow.controller;

import dev.ticketflow.dto.Payment;
import dev.ticketflow.service.PaymentService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/payments")
public class PaymentController {
    private final PaymentService service;

    public PaymentController(PaymentService service) {
        this.service = service;
    }

    @GetMapping("/{id}")
    public List<Payment> lookup(@PathVariable UUID id) {
        return service.lookup(id);
    }

    @PostMapping("/{id}")
    public Map<String, String> decide(@PathVariable UUID id, @RequestParam boolean success) {
        return Map.of("status", service.decide(id, success));
    }
}
