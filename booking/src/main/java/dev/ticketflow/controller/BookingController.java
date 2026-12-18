package dev.ticketflow.controller;

import dev.ticketflow.dto.Booking;
import dev.ticketflow.dto.ReserveSeat;
import dev.ticketflow.dto.Seat;
import dev.ticketflow.service.BookingService;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
public class BookingController {
    private final BookingService service;

    public BookingController(BookingService service) {
        this.service = service;
    }

    @GetMapping("/events/{concert}/seats")
    public List<Seat> seats(@PathVariable long concert) {
        return service.seats(concert);
    }

    @GetMapping("/bookings/{id}")
    public Booking get(@PathVariable UUID id) {
        return service.get(id);
    }

    @GetMapping("/customers/{customer}/bookings")
    public List<Booking> history(@PathVariable String customer) {
        return service.history(customer);
    }

    @PostMapping("/bookings")
    public Booking reserve(@RequestHeader("Idempotency-Key") UUID id, @RequestBody ReserveSeat request) {
        return service.reserve(id, request);
    }
}
