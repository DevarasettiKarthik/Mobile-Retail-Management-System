package com.sailaja.mobiles.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import com.sailaja.mobiles.repository.GiveawayVerificationRepository.MailJob;

public final class GiveawayVerificationTokens {
    private final byte[] key;
    public GiveawayVerificationTokens(String secret) {
        try { key=Base64.getDecoder().decode(secret); }
        catch(IllegalArgumentException e) { throw new IllegalArgumentException("GIVEAWAY_TOKEN_SECRET must be valid Base64"); }
        if(key.length<32) throw new IllegalArgumentException("Use a randomly generated secret of at least 32 bytes");
    }
    public String token(MailJob job) {
        try {
            Mac mac=Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key,"HmacSHA256"));
            byte[] result=mac.doFinal(("sailaja-email-v1:"+job.entryCode()+":"+job.generation())
                .getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(result);
        } catch(GeneralSecurityException e) { throw new IllegalStateException("Token generation failed",e); }
    }
    public static byte[] hash(String token) {
        try { return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)); }
        catch(GeneralSecurityException e) { throw new IllegalStateException("Token hashing failed",e); }
    }
}
