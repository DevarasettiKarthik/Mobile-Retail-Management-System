package com.sailaja.mobiles.controller;

import com.sailaja.mobiles.repository.CataloguePageRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/api/admin/products")
@ConditionalOnProperty(
        name = "app.local-crud.enabled",
        havingValue = "true")
public class AdminCataloguePageController {

    private final CataloguePageRepository repository;

    public AdminCataloguePageController(
            CataloguePageRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/page")
    public ResponseEntity<CataloguePageRepository.AdminPage> page(
            @RequestParam(name = "q", defaultValue = "") String q,
            @RequestParam(name = "category", defaultValue = "all") String category,
            @RequestParam(name = "visibility", defaultValue = "all") String visibility,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "25") int size) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(repository.adminPage(
                        q, category, visibility, page, size));
    }
}