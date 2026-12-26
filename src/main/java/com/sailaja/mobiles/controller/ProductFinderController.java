package com.sailaja.mobiles.controller;

import com.sailaja.mobiles.service.ProductFinderService;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * Uses the existing, explicitly public GET path. The discriminating query
 * parameter makes these mappings more specific than the existing catalogue
 * list mapping. Existing wishlist, compatibility and admin callers do not
 * pass "view", so their response contracts remain unchanged.
 */
@RestController
@RequestMapping("/api/customer-tools")
public class ProductFinderController {
    private final ProductFinderService service;
    public ProductFinderController(ProductFinderService service){this.service=service;}

    @GetMapping(value="/catalogue",params="view=brands")
    public ResponseEntity<?> brands(@RequestParam(name="group")String group,
            @RequestParam(name="category",defaultValue="all")String category){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.brands(group,category));
    }
    @GetMapping(value="/catalogue",params="view=finder")
    public ResponseEntity<?> find(@RequestParam(name="group")String group,
            @RequestParam(name="category",defaultValue="all")String category,
            @RequestParam(name="maxPrice")BigDecimal maxPrice,
            @RequestParam(name="brand",defaultValue="")String brand,
            @RequestParam(name="q",defaultValue="")String q,
            @RequestParam(name="priority",defaultValue="daily")String priority,
            @RequestParam(name="page",defaultValue="0")int page,
            @RequestParam(name="size",defaultValue="12")int size){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
            service.find(group,category,maxPrice,brand,q,priority,page,size));
    }
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<?> failure(ResponseStatusException ex){
        return ResponseEntity.status(ex.getStatusCode()).cacheControl(CacheControl.noStore())
            .body(Map.of("message",ex.getReason()==null?"Search failed.":ex.getReason()));
    }
}
