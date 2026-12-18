package dev.ticketflow.dto;

import java.time.Instant;

public record CreateConcert(String title, String venue, Instant startsAt, int price, int capacity) {}
