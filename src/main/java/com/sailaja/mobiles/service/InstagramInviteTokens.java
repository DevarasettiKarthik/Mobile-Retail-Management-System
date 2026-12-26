package com.sailaja.mobiles.service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;

/** Different HMAC domain from email verification. Never log raw invitation URLs. */
public class InstagramInviteTokens {
    private final byte[] key;
    public InstagramInviteTokens(String secret) {
        key=Base64.getDecoder().decode(secret);
        if(key.length<32)throw new IllegalArgumentException("GIVEAWAY_TOKEN_SECRET must contain at least 32 random bytes");
    }
    public String token(int campaignId,String nonce) {
        try {
            Mac mac=Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key,"HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(
                ("sailaja-instagram-invite-v1:"+campaignId+":"+nonce).getBytes(StandardCharsets.UTF_8)));
        } catch(GeneralSecurityException e){throw new IllegalStateException("Could not generate invitation",e);}
    }
}
