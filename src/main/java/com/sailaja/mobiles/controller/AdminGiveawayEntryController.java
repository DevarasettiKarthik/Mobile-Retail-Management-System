package com.sailaja.mobiles.controller;

import com.sailaja.mobiles.repository.GiveawayEntryRepository.*;
import com.sailaja.mobiles.service.GiveawayEntryService;
import com.sailaja.mobiles.service.GiveawayEntryService.AdminCampaign;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/giveaway-entries")
@ConditionalOnProperty(name="app.local-crud.enabled", havingValue="true")
public class AdminGiveawayEntryController {
    private final GiveawayEntryService service;
    public AdminGiveawayEntryController(GiveawayEntryService service) { this.service = service; }

    @GetMapping("/{id}")
    public ResponseEntity<AdminCampaign> campaign(@PathVariable("id") int id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.adminCampaign(id));
    }
    @GetMapping("/{id}/participants")
    public ResponseEntity<EntryPage> entries(@PathVariable("id") int id,
            @RequestParam(name="page",defaultValue="0") int page,
            @RequestParam(name="size",defaultValue="25") int size) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.entries(id,page,size));
    }
    @PostMapping("/{id}/draw")
    public ResponseEntity<Winner> draw(@PathVariable("id") int id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.draw(id));
    }
}
