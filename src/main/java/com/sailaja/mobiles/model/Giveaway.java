package com.sailaja.mobiles.model;

import java.time.LocalDate;

public record Giveaway(
        Integer giveawayId,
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