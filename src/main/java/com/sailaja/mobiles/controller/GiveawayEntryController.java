package com.sailaja.mobiles.controller;

import com.sailaja.mobiles.service.GiveawayEntryService;
import com.sailaja.mobiles.service.GiveawayEntryService.*;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@ConditionalOnProperty(name="app.giveaway.public-enabled", havingValue="true", matchIfMissing=true)
@RequestMapping("/api/giveaway-entries")
public class GiveawayEntryController {
    private final GiveawayEntryService service;
    private final String publicOrigin;
    public GiveawayEntryController(GiveawayEntryService service,
        @Value("${GIVEAWAY_PUBLIC_ORIGIN:http://localhost:8080}") String publicOrigin) {
        this.service = service;
        this.publicOrigin = publicOrigin;
    }
    private void checkOrigin(String origin) {
        if (!publicOrigin.equals(origin)) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Invalid origin");
    }
    @GetMapping("/campaign")
    public ResponseEntity<PublicCampaign> campaign(@RequestParam("id") int id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.publicCampaign(id));
    }
    @PostMapping(value="/invitation", consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<InvitationAccount> invitation(
            @RequestHeader(value="Origin", required=false) String origin,
            @RequestBody InvitationRequest request) {
        checkOrigin(origin);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(service.invitationAccount(request));
    }

    @PostMapping(consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RegistrationAccepted> register(@RequestHeader(value="Origin",required=false) String origin,
            @RequestBody Registration registration) {
        checkOrigin(origin);
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore()).body(service.register(registration));
    }
    @PostMapping(value="/resend",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RegistrationAccepted> resend(@RequestHeader(value="Origin",required=false) String origin,
            @RequestBody ResendRequest request) {
        checkOrigin(origin);
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore()).body(service.resend(request));
    }
    @PostMapping(value="/verify",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Receipt> verify(@RequestHeader(value="Origin",required=false) String origin,
            @RequestBody VerificationRequest request) {
        checkOrigin(origin);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.verify(request));
    }
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String,String>> handleError(ResponseStatusException ex) {
        String code="REQUEST_FAILED";
        if(ex.getStatusCode().value()==409) {
            if("Registration is closed".equals(ex.getReason())) code="GIVEAWAY_CLOSED";
            else if("Email or Instagram account already registered".equals(ex.getReason())) code="ALREADY_REGISTERED";
        }
        return ResponseEntity.status(ex.getStatusCode()).cacheControl(CacheControl.noStore()).body(Map.of("code",code));
    }
}
