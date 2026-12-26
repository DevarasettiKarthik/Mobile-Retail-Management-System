package com.sailaja.mobiles.service;

import com.sailaja.mobiles.model.Giveaway;
import com.sailaja.mobiles.repository.GiveawayEntryRepository;
import com.sailaja.mobiles.repository.InstagramGiveawayRepository;
import com.sailaja.mobiles.repository.InstagramGiveawayRepository.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import java.util.List;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.server.ResponseStatusException;

@Service
public class InstagramGiveawayService {
    private final InstagramGiveawayRepository instagram;
    private final GiveawayEntryRepository entries;
    private final InstagramInviteTokens tokens;
    private final String origin,owner;
    private final boolean localTest,liveEnabled;
    public InstagramGiveawayService(InstagramGiveawayRepository instagram,GiveawayEntryRepository entries,
        @Value("${GIVEAWAY_TOKEN_SECRET}") String secret,
        @Value("${GIVEAWAY_PUBLIC_ORIGIN:http://localhost:8080}") String origin,
        @Value("${app.giveaway.instagram.local-test:false}") boolean localTest,
        @Value("${app.giveaway.instagram.live-enabled:false}") boolean liveEnabled,
        @Value("${META_IG_ACCOUNT_ID:}") String owner){
        this.instagram=instagram;this.entries=entries;this.tokens=new InstagramInviteTokens(secret);
        this.origin=origin;this.localTest=localTest;this.liveEnabled=liveEnabled;this.owner=owner;
        URI u=URI.create(origin);
        if(u.getHost()==null || u.getUserInfo()!=null || u.getQuery()!=null || u.getFragment()!=null ||
            !u.getPath().isEmpty() || (!"https".equals(u.getScheme())&&! "http://localhost:8080".equals(origin)))
            throw new IllegalArgumentException("Set an exact HTTPS origin or http://localhost:8080");
        if(localTest&&(!"http://localhost:8080".equals(origin)||liveEnabled))
            throw new IllegalArgumentException("Local invitation mode may only run on localhost, never with live mode");
        if(liveEnabled&&(!"https".equals(u.getScheme())||!validId(owner)))
            throw new IllegalArgumentException("Live Instagram requires HTTPS and META_IG_ACCOUNT_ID");
    }
    public record Info(Binding binding,boolean localTest,boolean liveEnabled,List<DeliveryCount> delivery){}
    public record Link(String url){}
    public static final String KEYWORD="Hi Sailaja Mobiles";
    private static LocalDate today(){return LocalDate.now(ZoneId.of("Asia/Kolkata"));}
    public static boolean validId(String s){return s!=null&&s.matches("[0-9]{1,64}");}
    private boolean open(Giveaway g){var d=today();return "PUBLISHED".equals(g.status())&&!d.isBefore(g.startDate())&&!d.isAfter(g.endDate());}
    private ResponseStatusException error(HttpStatus s,String m){return new ResponseStatusException(s,m);}
    public boolean bindingAllowed(Binding b){
        return localTest&&"TEST".equals(b.mode()) || liveEnabled&&"LIVE".equals(b.mode())&&owner.equals(b.ownerIgId());
    }
    public boolean campaignAllowed(int campaignId){return instagram.binding(campaignId).filter(this::bindingAllowed).isPresent();}
    public Info info(int id){
        entries.campaign(id).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Giveaway not found"));
        return new Info(instagram.binding(id).orElse(null),localTest,liveEnabled,instagram.deliveryCounts(id));
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Info bind(int id,String mediaId){
        Giveaway g=entries.lockForDraw(id).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Giveaway not found"));
        if(!localTest&&!liveEnabled)throw error(HttpStatus.SERVICE_UNAVAILABLE,"Instagram integration disabled");
        if(instagram.binding(id).isPresent())throw error(HttpStatus.CONFLICT,"Reel binding already exists");
        if(entries.count(id)>0||entries.winner(id).isPresent()||"COMPLETED".equals(g.status()))
            throw error(HttpStatus.CONFLICT,"Create a fresh campaign; existing participant history cannot be linked retroactively");
        if(!localTest&&!validId(mediaId))throw error(HttpStatus.BAD_REQUEST,"Enter the numeric media ID");
        try{instagram.bind(id,localTest?"0":owner,localTest?"test-"+id:mediaId,localTest?"TEST":"LIVE");}
        catch(DuplicateKeyException ex){throw error(HttpStatus.CONFLICT,"This Reel is already linked to another campaign");}
        return info(id);
    }
    // Only called under the shared campaign lock. Stable token for repeated comments.
    private Invite issue(int id,String user,String username,String comment,String status){
        String nonce=UUID.randomUUID().toString();
        byte[] hash=GiveawayVerificationTokens.hash(tokens.token(id,nonce));
        instagram.issue(id,user,nonce,hash,username,comment,status);
        return instagram.byUser(id,user).orElseThrow(()->error(HttpStatus.CONFLICT,"Could not issue invitation"));
    }
    public String link(Invite i){
        return origin+"/giveaway.html?id="+i.giveawayId()+"#invite="+tokens.token(i.giveawayId(),i.nonce());
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Link testInvitation(int id,String syntheticId){
        if(!localTest)throw error(HttpStatus.NOT_FOUND,"Local test disabled");
        if(!validId(syntheticId))throw error(HttpStatus.BAD_REQUEST,"Use a numeric test account ID");
        Giveaway g=entries.lockForEntry(id).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Giveaway not found"));
        if(!open(g)||!campaignAllowed(id))throw error(HttpStatus.CONFLICT,"Publish a new, linked and open test campaign first");
        return new Link(link(issue(id,syntheticId,"test_"+syntheticId.substring(0,Math.min(20,syntheticId.length())),null,"TEST")));
    }
    // Only the HMAC-authenticated Meta webhook calls this method. No customer-provided account IDs.
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void acceptComment(String ownerId,String media,String commenter,String username,String comment,String text){
        if(!liveEnabled||!owner.equals(ownerId)||!validId(media)||!validId(commenter)||!validId(comment)||
            owner.equals(commenter)||text==null||!KEYWORD.equalsIgnoreCase(text.strip()))return;
        var binding=instagram.bindingByMedia(ownerId,media).orElse(null);
        if(binding==null||!bindingAllowed(binding))return;
        Giveaway g=entries.lockForEntry(binding.giveawayId()).orElse(null);
        if(g==null||!open(g))return;
        String handle=username!=null&&username.matches("[A-Za-z0-9._]{1,64}")?username:null;
        issue(g.giveawayId(),commenter,handle,comment,"QUEUED");
    }
    public Invite requireInvite(int id,String token){
        if(!campaignAllowed(id)||token==null||!token.matches("[A-Za-z0-9_-]{43}"))
            throw error(HttpStatus.FORBIDDEN,"Personal Instagram invitation required");
        return instagram.byHash(id,GiveawayVerificationTokens.hash(token))
            .orElseThrow(()->error(HttpStatus.FORBIDDEN,"Personal Instagram invitation required"));
    }
}
