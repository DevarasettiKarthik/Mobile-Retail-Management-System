
package com.sailaja.mobiles.controller;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DatabaseController
{
    private final JdbcTemplate jdbcTemplate;

    public DatabaseController(JdbcTemplate jdbcTemplate)
    {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/api/database-check")
    public Map<String, Object> checkDatabase()
    {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM products",
                Integer.class
        );

        return Map.of(
                "database", "sailaja_mobiles",
                "status", "CONNECTED",
                "totalProducts", count
        );
    }

    @GetMapping("/api/database/products")
    public List<Map<String, Object>> getProducts()
    {
        return jdbcTemplate.queryForList(
                "SELECT * FROM products " +
                        "WHERE is_active = TRUE ORDER BY product_id"
        );
    }
}
