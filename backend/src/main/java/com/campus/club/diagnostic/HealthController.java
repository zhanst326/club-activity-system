
package com.campus.club.diagnostic;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final JdbcTemplate jdbcTemplate;

    public HealthController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public Map<String, Object> health() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", "UP");
        result.put("application", "club-activity");
        result.put("message", "Backend is running");
        return result;
    }

    @GetMapping("/database")
    public Map<String, Object> databaseHealth() {
        Map<String, Object> result = new LinkedHashMap<>();

        result.put("status", "UP");
        result.put("connectionTest",
                jdbcTemplate.queryForObject("SELECT 1", Integer.class));
        result.put("database",
                jdbcTemplate.queryForObject("SELECT DATABASE()", String.class));
        result.put("version",
                jdbcTemplate.queryForObject("SELECT VERSION()", String.class));
        result.put("user",
                jdbcTemplate.queryForObject("SELECT CURRENT_USER()", String.class));

        return result;
    }
}
