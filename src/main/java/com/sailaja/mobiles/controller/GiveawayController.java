package com.sailaja.mobiles.controller;

import com.sailaja.mobiles.model.Giveaway;
import com.sailaja.mobiles.service.GiveawayService;

import java.util.List;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/giveaways")
public class GiveawayController {

    private final GiveawayService service;

    public GiveawayController(GiveawayService service) {
        this.service = service;
    }

    @GetMapping
    public List<Giveaway> getPublicGiveaways() {
        return service.getPublicGiveaways();
    }
}