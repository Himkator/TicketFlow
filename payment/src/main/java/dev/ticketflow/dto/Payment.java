package dev.ticketflow.dto;

import java.util.UUID;

public record Payment(UUID id, int amount, String status) {}
