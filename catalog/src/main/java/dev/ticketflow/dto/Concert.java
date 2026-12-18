package dev.ticketflow.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

public record Concert(long id, String title, String venue,
                      @JsonProperty("starts_at") Instant startsAt, int price, int capacity) {}
