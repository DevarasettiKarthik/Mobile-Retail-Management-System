package com.sailaja.mobiles.controller;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.sailaja.mobiles.service.InstagramGiveawayService;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/instagram/webhook")
@ConditionalOnProperty(name="app.giveaway.instagram.live-enabled",havingValue="true")
public class MetaInstagramWebhookController {
    private final ObjectMapper json;
    private final InstagramGiveawayService service;
    private final String verifyToken;
    private final byte[] appSecret;
    public MetaInstagramWebhookController(ObjectMapper json,InstagramGiveawayService service,
        @Value("${META_WEBHOOK_VERIFY_TOKEN}") String verifyToken,@Value("${META_APP_SECRET}") String appSecret){
        if(verifyToken.length()<24||appSecret.isBlank())throw new IllegalArgumentException("Configure Meta webhook secrets");
        this.json=json;this.service=service;this.verifyToken=verifyToken;
        this.appSecret=appSecret.getBytes(StandardCharsets.UTF_8);
    }
    @GetMapping(produces=MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> challenge(
        @RequestParam(value="hub.mode",required=false) String mode,
        @RequestParam(value="hub.verify_token",required=false) String token,
        @RequestParam(value="hub.challenge",required=false) String challenge){
        if(!"subscribe".equals(mode)||token==null||challenge==null||
            !MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8),verifyToken.getBytes(StandardCharsets.UTF_8)))
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Forbidden");
        return ResponseEntity.ok(challenge);
    }
    private boolean authentic(byte[] body,String signature){
        if(signature==null||!signature.matches("sha256=[0-9a-fA-F]{64}"))return false;
        try {
            Mac mac=Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(appSecret,"HmacSHA256"));
            return MessageDigest.isEqual(mac.doFinal(body),HexFormat.of().parseHex(signature.substring(7)));
        }catch(GeneralSecurityException|IllegalArgumentException e){return false;}
    }
    @PostMapping(consumes=MediaType.APPLICATION_JSON_VALUE,produces=MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> event(@RequestHeader(value="X-Hub-Signature-256",required=false) String signature,
        @RequestBody byte[] body){
        // Reverse proxy must enforce a body limit before request buffering, too.
        if(body.length>1_048_576)return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body("Too large");
        if(!authentic(body,signature))return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Forbidden");
        JsonNode root;
        try{root=json.readTree(body);}catch(Exception e){return ResponseEntity.badRequest().body("Invalid JSON");}
        if(root==null||!"instagram".equals(root.path("object").asText()))return ResponseEntity.ok("OK");
        for(JsonNode entry:root.path("entry")){
            String owner=entry.path("id").asText();
            for(JsonNode change:entry.path("changes")){
                if(!"comments".equals(change.path("field").asText()))continue;
                JsonNode v=change.path("value");
                service.acceptComment(owner,v.path("media").path("id").asText(),
                    v.path("from").path("id").asText(),v.path("from").path("username").asText(),
                    v.path("id").asText(),v.path("text").asText());
            }
        }
        // Queue was persisted before success. Repeated delivery is deduplicated by the DB.
        return ResponseEntity.ok("OK");
    }
}
