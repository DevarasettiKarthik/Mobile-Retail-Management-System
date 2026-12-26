package com.sailaja.mobiles.service;

import com.sailaja.mobiles.model.Giveaway;
import com.sailaja.mobiles.model.GiveawayRequest;
import com.sailaja.mobiles.repository.GiveawayRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GiveawayService {

    private static final ZoneId STORE_ZONE = ZoneId.of("Asia/Kolkata");

    private static final Set<String> VALID_STATUSES =
            Set.of("DRAFT", "PUBLISHED", "COMPLETED");

    private final GiveawayRepository repository;
    private final InstagramGiveawayService instagram;

    public GiveawayService(GiveawayRepository repository,
                           InstagramGiveawayService instagram) {
        this.repository = repository;
        this.instagram = instagram;
    }

    // Customer: never advertise campaigns belonging to a disabled or different
    // Instagram mode/account. Admin can still access all historical campaigns.
    public List<Giveaway> getPublicGiveaways() {
        return repository.findPublic(LocalDate.now(STORE_ZONE))
                .stream()
                .filter(g -> instagram.campaignAllowed(g.giveawayId()))
                .toList();
    }

    // Admin: see all giveaways.
    public List<Giveaway> getAllGiveaways() {
        return repository.findAll();
    }

    public Optional<Giveaway> getGiveawayById(int id) {
        return repository.findById(id);
    }

    // Add a new giveaway (always draft).
    @Transactional
    public Giveaway addGiveaway(GiveawayRequest request) {

        GiveawayRequest validated = validate(request, true);
        int id = repository.insert(validated);

        return repository.findById(id).orElseThrow();
    }

    // Editing must not invalidate accepted entries or undo a completed draw.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Giveaway updateGiveaway(int id, GiveawayRequest request) {
        Giveaway current = repository.findByIdForUpdate(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Giveaway not found"));
        if (repository.hasDraw(id) || "COMPLETED".equals(current.status())
                || (current.winnerAnnouncement() != null && !current.winnerAnnouncement().isBlank())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Completed giveaways cannot be reopened");
        }
        if (repository.hasEntries(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Entrants already registered. Rules and dates are locked.");
        }
        GiveawayRequest validated = validate(request, false);
        if ("COMPLETED".equals(validated.status()) || validated.winnerAnnouncement() != null) {
            throw badRequest("Use the Participants page to draw the winner");
        }
        repository.update(id, validated);
        return repository.findById(id).orElseThrow();
    }

    // Archive after the draw, or hide an empty campaign. Never delete history.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean hideGiveaway(int id) {
        var campaign=repository.findByIdForUpdate(id);
        if (campaign.isEmpty()) return false;
        if (repository.hasEntries(id) && !repository.hasDraw(id)
            && (!LocalDate.now(STORE_ZONE).isAfter(campaign.get().endDate()) ||
                repository.hasVerifiedEntries(id))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An entered campaign must finish and select its eligible winner before archiving");
        } // Expired campaigns with zero verified entries can be archived without a draw.
        repository.makeDraft(id);
        return true;
    }

    private GiveawayRequest validate(GiveawayRequest request, boolean creating) {

        if (request == null) {
            throw badRequest("Giveaway details are required");
        }

        String title = requiredText(request.title(), 150, "Title");
        String prize = requiredText(request.prize(), 200, "Prize");

        String description = optionalText(
                request.description(), 4000, "Description");

        String instructions = optionalText(
                request.participationInstructions(), 4000,
                "Participation instructions");

        String imageUrl = optionalText(
                request.imageUrl(), 255, "Image URL");

        String winner = optionalText(
                request.winnerAnnouncement(), 500, "Winner announcement");

        LocalDate start = request.startDate();
        LocalDate end = request.endDate();

        if (start == null || end == null) {
            throw badRequest("Start date and end date are required");
        }

        if (start.isBefore(LocalDate.of(1000, 1, 1)) ||
                end.isAfter(LocalDate.of(9999, 12, 31))) {
            throw badRequest("Dates are outside the supported range");
        }

        if (end.isBefore(start)) {
            throw badRequest("End date cannot be before start date");
        }

        if (imageUrl != null &&
                (!imageUrl.matches(
                        "(?:\\./)?IMAGES/[A-Za-z0-9][A-Za-z0-9._-]*\\.(?i:jpg|jpeg|png|webp)")
                        || imageUrl.contains(".."))) {

            throw badRequest(
                    "Use an image path such as ./IMAGES/giveaway.jpg");
        }

        String status = request.status();

        if (creating && (status == null || status.isBlank())) {
            status = "DRAFT";
        } else if (status != null) {
            status = status.strip().toUpperCase(Locale.ROOT);
        }

        if (status == null || !VALID_STATUSES.contains(status)) {
            throw badRequest("Status must be DRAFT, PUBLISHED or COMPLETED");
        }

        if (creating && (!"DRAFT".equals(status) || winner != null)) {
            throw badRequest("New giveaways must be saved as drafts without a winner");
        }

        LocalDate today = LocalDate.now(STORE_ZONE);

        if ("PUBLISHED".equals(status)) {

            if (end.isBefore(today)) {
                throw badRequest("Cannot publish a giveaway that has ended");
            }

            if (instructions == null) {
                throw badRequest("Participation instructions are required before publishing");
            }

            if (winner != null) {
                throw badRequest("Clear the winner announcement before publishing");
            }
        }

        if ("COMPLETED".equals(status) && today.isBefore(end)) {
            throw badRequest("Cannot complete a giveaway before its end date");
        }

        return new GiveawayRequest(
                title, prize, description, instructions, imageUrl,
                start, end, status, winner
        );
    }

    private String requiredText(String value, int maxLength, String field) {

        String text = optionalText(value, maxLength, field);

        if (text == null) {
            throw badRequest(field + " is required");
        }

        return text;
    }

    private String optionalText(String value, int maxLength, String field) {

        if (value == null || value.isBlank()) {
            return null;
        }

        String text = value.strip();

        if (text.length() > maxLength) {
            throw badRequest(field + " must not exceed " + maxLength + " characters");
        }

        return text;
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
