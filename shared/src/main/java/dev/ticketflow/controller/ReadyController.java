package dev.ticketflow.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReadyController {
    private final JdbcTemplate db;

    public ReadyController(JdbcTemplate db) {
        this.db = db;
    }

    @GetMapping("/ready")
    public String ready() {
        return db.queryForObject("select current_user", String.class);
    }
}
