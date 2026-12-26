
package com.sailaja.mobiles.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
public class HealthController
{
    @GetMapping("/api/health")
    public Map<String, String> checkHealth()
    {
        return Map.of(
                "status", "UP",
                "message", "Sailaja Mobiles backend is running"
        );
    }
}
