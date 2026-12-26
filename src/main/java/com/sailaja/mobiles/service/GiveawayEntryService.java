package com.sailaja.mobiles.service;

import com.sailaja.mobiles.model.Giveaway;
import com.sailaja.mobiles.repository.GiveawayEntryRepository;
import com.sailaja.mobiles.repository.GiveawayEntryRepository.*;
import com.sailaja.mobiles.repository.GiveawayVerificationRepository;
import org.springframework.beans.factory.annotation.Value;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GiveawayEntryService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final Pattern EMAIL = Pattern.compile(
        "[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]{1,64}@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+");
    private final GiveawayEntryRepository repo;
    private final GiveawayVerificationRepository verification;
    private final boolean emailEnabled;
    private final InstagramGiveawayService instagram;
    private final SecureRandom random = new SecureRandom();
    public GiveawayEntryService(GiveawayEntryRepository repo, GiveawayVerificationRepository verification, InstagramGiveawayService instagram,
            @Value("${app.giveaway.email.enabled:false}") boolean emailEnabled) {
        this.repo=repo; this.verification=verification; this.instagram=instagram; this.emailEnabled=emailEnabled;
    }

    public record Registration(int giveawayId, String fullName, String email, boolean acceptedRules,String inviteToken) {}
    public record Receipt(String entryCode) {}
    public record RegistrationAccepted(String state) {}
    public record ResendRequest(int giveawayId, String email,String inviteToken) {}
    public record VerificationRequest(String token) {}
    public record InvitationRequest(int giveawayId, String inviteToken) {}
    public record InvitationAccount(String instagramUserId, String instagramUsername) {}

    public record PublicCampaign(int giveawayId, String title, String prize, String description,
        String rules, String imageUrl, LocalDate startDate, LocalDate endDate,
        boolean open, String state, String winningEntryCode) {}
    public record AdminCampaign(Giveaway campaign, long totalEntries, long verifiedEntries, long pendingEntries, long linkedEntries, long eligibleEntries, boolean drawAllowed, Winner winner) {}

    private LocalDate today() { return LocalDate.now(ZONE); }
    private boolean open(Giveaway g, LocalDate date) {
        return "PUBLISHED".equals(g.status()) && !date.isBefore(g.startDate()) && !date.isAfter(g.endDate());
    }
    private ResponseStatusException missing() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "Giveaway not found"); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    private ResponseStatusException invalid(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }

    @Transactional(readOnly = true)
    public PublicCampaign publicCampaign(int id) {
        Giveaway g = repo.campaign(id).orElseThrow(this::missing);
        // Do not disclose old test campaigns (even by a remembered direct URL)
        // or any campaign without a matching binding in the current mode.
        if ("DRAFT".equals(g.status()) || !instagram.campaignAllowed(id)) throw missing();
        LocalDate now = today();
        boolean scheduledOpen=open(g,now);
        boolean accepting = scheduledOpen && emailEnabled;
        String state = accepting ? "OPEN" : "COMPLETED".equals(g.status()) ? "COMPLETED" :
            now.isBefore(g.startDate()) ? "UPCOMING" : scheduledOpen ? "PAUSED" : "CLOSED";
        String winningCode = "COMPLETED".equals(g.status()) ?
            repo.winner(id).map(Winner::entryCode).orElse(null) : null;
        return new PublicCampaign(id,g.title(),g.prize(),g.description(),g.participationInstructions(),
            g.imageUrl(),g.startDate(),g.endDate(),accepting,state,winningCode);
    }

    // Resolve only the identity attached to this invitation. No admin session,
    // caller-supplied Instagram ID, email lookup, or participant list is used.
    @Transactional(readOnly = true)
    public InvitationAccount invitationAccount(InvitationRequest request) {
        if (request == null || request.giveawayId() <= 0)
            throw invalid("Invalid invitation");
        var invite = instagram.requireInvite(request.giveawayId(), request.inviteToken());
        Giveaway g = repo.campaign(request.giveawayId()).orElseThrow(this::missing);
        if (!open(g,today())) throw conflict("Registration is closed");
        requireEmail();
        return new InvitationAccount(invite.instagramUserId(), invite.username());
    }

    // READ_COMMITTED avoids a stale pre-lock snapshot. Shared campaign locks are held until insert completes.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RegistrationAccepted register(Registration request) {
        requireEmail();
        if (request == null || request.giveawayId() <= 0 || !request.acceptedRules()
                || request.fullName() == null || request.email() == null) throw invalid("Complete the registration");
        String name = request.fullName().strip();
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        if (name.isEmpty() || name.length() > 100 || name.codePoints().anyMatch(Character::isISOControl)
                || email.length() > 254 || email.contains("..") || !EMAIL.matcher(email).matches()
                || email.startsWith(".") || email.contains(".@")) throw invalid("Check your name and email");
        Giveaway g = repo.lockForEntry(request.giveawayId()).orElseThrow(this::missing);
        if (!open(g,today())) throw conflict("Registration is closed");
        var invite=instagram.requireInvite(g.giveawayId(),request.inviteToken());
        String code = UUID.randomUUID().toString();
        try {
            repo.add(g.giveawayId(), code, name, email,invite.instagramUserId());
        } catch (DuplicateKeyException e) {
            throw conflict("Email or Instagram account already registered");
        }
        return new RegistrationAccepted("PENDING_VERIFICATION");
    }

    private void requireEmail() {
        if(!emailEnabled) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Email verification is unavailable");
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public RegistrationAccepted resend(ResendRequest request) {
        requireEmail();
        if(request==null||request.giveawayId()<=0||request.email()==null) throw invalid("Check the email");
        String email=request.email().strip().toLowerCase(Locale.ROOT);
        if(email.length()>254||!EMAIL.matcher(email).matches()) throw invalid("Check the email");
        Giveaway g=repo.lockForEntry(request.giveawayId()).orElseThrow(this::missing);
        if(!open(g,today())) throw conflict("Registration is closed");
        // Same result for unknown, verified, cooldown-limited or queued addresses.
        var invite=instagram.requireInvite(g.giveawayId(),request.inviteToken());
        verification.requestResend(g.giveawayId(),email,invite.instagramUserId());
        return new RegistrationAccepted("REQUEST_RECEIVED");
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Receipt verify(VerificationRequest request) {
        if(request==null||request.token()==null||!request.token().matches("[A-Za-z0-9_-]{43}"))
            throw invalid("Verification link is invalid or expired");
        byte[] hash=GiveawayVerificationTokens.hash(request.token());
        var entry=verification.byTokenHash(hash).orElseThrow(()->invalid("Verification link is invalid, expired or already used"));
        Giveaway g=repo.lockForEntry(entry.giveawayId()).orElseThrow(this::missing);
        if(!open(g,today())) throw conflict("Registration is closed");
        if(!instagram.campaignAllowed(entry.giveawayId()))throw invalid("This entry is not linked to an active Instagram invitation");
        if(verification.markVerified(entry.entryId(),hash)!=1) throw invalid("Verification link is invalid, expired or already used");
        return new Receipt(entry.entryCode());
    }

    @Transactional(readOnly = true)
    public AdminCampaign adminCampaign(int id) {
        Giveaway g = repo.campaign(id).orElseThrow(this::missing);
        long count = repo.count(id);
        long verified=repo.countVerified(id);
        long linked=repo.countLinked(id);
        long eligible=repo.countEligible(id);
        // Counts are informational; concurrent registrations may change them between queries.
        count=Math.max(count,verified);
        Winner w = repo.winner(id).orElse(null);
        return new AdminCampaign(g,count,verified,count-verified,linked,eligible,"PUBLISHED".equals(g.status()) && instagram.campaignAllowed(id)&&
            today().isAfter(g.endDate()) && eligible > 0 && w == null,w);
    }

    @Transactional(readOnly = true)
    public EntryPage entries(int id, int page, int size) {
        if (page < 0 || page > 1000000 || size < 1 || size > 100) throw invalid("Invalid page");
        repo.campaign(id).orElseThrow(this::missing);
        return repo.page(id,page,size);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Winner draw(int id) {
        Giveaway g = repo.lockForDraw(id).orElseThrow(this::missing);
        // Retried requests return the original winner. There is never a second draw.
        Winner existing = repo.winner(id).orElse(null);
        if (existing != null) return existing;
        if (!"PUBLISHED".equals(g.status()) || !today().isAfter(g.endDate()))
            throw conflict("Draw is allowed only after the giveaway end date");
        if(!instagram.campaignAllowed(id))throw conflict("Campaign has no matching Instagram binding");
        long count = repo.countEligible(id);
        if (count == 0) throw conflict("No verified linked entries to draw");
        Entry selected = repo.atOffset(id, random.nextLong(count));
        repo.recordWinner(id,selected,count);
        return repo.winner(id).orElseThrow();
    }
}
