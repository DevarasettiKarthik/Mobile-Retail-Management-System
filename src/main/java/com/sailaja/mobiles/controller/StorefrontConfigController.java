package com.sailaja.mobiles.controller;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StorefrontConfigController {
    @Value("${app.catalogue.source:json}") private String source;
    @Value("${app.giveaway.public-enabled:true}") private boolean giveaways;

    @GetMapping("/api/storefront-config")
    public ResponseEntity<Map<String, Object>> config() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(Map.of("catalogueSource", source, "giveawaysEnabled", giveaways));
    }
}
