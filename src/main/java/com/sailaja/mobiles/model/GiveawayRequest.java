package com.sailaja.mobiles.model;

import java.time.LocalDate;

public record GiveawayRequest(
        String title,
        String prize,
        String description,
        String participationInstructions,
        String imageUrl,
        LocalDate startDate,
        LocalDate endDate,
        String status,
        String winnerAnnouncement
) {}