package com.pharmacy.core.web;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Phase 1 only: checks that Spring Boot can talk to MySQL.
 * Open http://localhost:8080/api/health/db in the browser.
 * This will be removed or protected when we add login in Phase 3.
 */
@RestController
public class DatabaseTestController {

    private final JdbcTemplate jdbcTemplate;

    public DatabaseTestController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/api/health/db")
    public ResponseEntity<Map<String, Object>> checkDatabase() {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            String dbName = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);
            String version = jdbcTemplate.queryForObject("SELECT VERSION()", String.class);
            result.put("status", "CONNECTED");
            result.put("database", dbName);
            result.put("mysqlVersion", version);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("status", "FAILED");
            result.put("error", e.getMessage());
            return ResponseEntity.status(500).body(result);
        }
    }
}
