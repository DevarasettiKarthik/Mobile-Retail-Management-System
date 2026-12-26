package com.sailaja.mobiles.controller;

import com.sailaja.mobiles.service.InstagramGiveawayService;
import com.sailaja.mobiles.service.InstagramGiveawayService.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/giveaway-instagram")
@ConditionalOnProperty(name="app.local-crud.enabled",havingValue="true")
public class AdminInstagramGiveawayController {
    private final InstagramGiveawayService service;
    public AdminInstagramGiveawayController(InstagramGiveawayService service){this.service=service;}
    public record BindRequest(String mediaId){}
    public record TestRequest(String accountId){}
    @GetMapping("/{id}")
    public ResponseEntity<Info> info(@PathVariable("id") int id){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.info(id));
    }
    @PostMapping("/{id}/bind")
    public ResponseEntity<Info> bind(@PathVariable("id") int id,@RequestBody BindRequest r){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.bind(id,r.mediaId()));
    }
    @PostMapping("/{id}/test-invite")
    public ResponseEntity<Link> test(@PathVariable("id") int id,@RequestBody TestRequest r){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.testInvitation(id,r.accountId()));
    }
}
