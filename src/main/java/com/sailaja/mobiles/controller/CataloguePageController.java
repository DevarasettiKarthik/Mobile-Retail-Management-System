package com.sailaja.mobiles.controller;

import com.sailaja.mobiles.repository.CataloguePageRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
public class CataloguePageController {

    private final CataloguePageRepository repository;

    public CataloguePageController(
            CataloguePageRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/page")
    public ResponseEntity<CataloguePageRepository.Page> page(
            @RequestParam(name = "q", defaultValue = "") String q,
            @RequestParam(name = "category", defaultValue = "all") String category,
            @RequestParam(name = "brand", defaultValue = "all") String brand,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @RequestParam(name = "sort", defaultValue = "default") String sort,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "12") int size) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl
                        .maxAge(0, TimeUnit.SECONDS)
                        .sMaxAge(15, TimeUnit.SECONDS)
                        .cachePublic())
                .body(repository.publicPage(
                        q, category, brand,
                        maxPrice, sort, page, size));
    }

    @GetMapping("/brands")
    public ResponseEntity<List<String>> brands() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl
                        .maxAge(0, TimeUnit.SECONDS)
                        .sMaxAge(30, TimeUnit.SECONDS)
                        .cachePublic())
                .body(repository.publicBrands());
    }
}