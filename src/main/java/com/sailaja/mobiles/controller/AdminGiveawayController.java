package com.sailaja.mobiles.controller;

import com.sailaja.mobiles.model.Giveaway;
import com.sailaja.mobiles.model.GiveawayRequest;
import com.sailaja.mobiles.service.GiveawayService;

import java.net.URI;
import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/giveaways")
@ConditionalOnProperty(
        name = "app.local-crud.enabled",
        havingValue = "true"
)
public class AdminGiveawayController {

    private final GiveawayService service;

    public AdminGiveawayController(GiveawayService service) {
        this.service = service;
    }

    @GetMapping
    public List<Giveaway> getAllGiveaways() {
        return service.getAllGiveaways();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Giveaway> getGiveawayById(
            @PathVariable("id") int id) {
        return ResponseEntity.of(service.getGiveawayById(id));
    }

    @PostMapping
    public ResponseEntity<Giveaway> addGiveaway(
            @RequestBody GiveawayRequest request) {

        Giveaway giveaway = service.addGiveaway(request);

        return ResponseEntity.created(
                URI.create("/api/admin/giveaways/" + giveaway.giveawayId())
        ).body(giveaway);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Giveaway> updateGiveaway(
            @PathVariable("id") int id,
            @RequestBody GiveawayRequest request) {

        return ResponseEntity.ok(service.updateGiveaway(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> hideGiveaway(
            @PathVariable("id") int id) {

        if (service.hideGiveaway(id)) {
            return ResponseEntity.noContent().build();
        }

        return ResponseEntity.notFound().build();
    }
}