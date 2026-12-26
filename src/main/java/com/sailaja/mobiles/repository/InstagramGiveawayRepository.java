package com.sailaja.mobiles.repository;

import java.util.Optional;
import java.util.List;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

@Repository
public class InstagramGiveawayRepository {
    private final JdbcTemplate jdbc;
    public InstagramGiveawayRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public record Binding(int giveawayId,String ownerIgId,String mediaId,String mode){}
    public record Invite(int giveawayId,String instagramUserId,String nonce,String username,String commentId,String status,Instant createdAt){}
    public record DeliveryCount(String status,long count){}
    private static final RowMapper<Binding> BINDING=(r,n)->new Binding(r.getInt("giveaway_id"),r.getString("owner_ig_id"),r.getString("media_id"),r.getString("mode"));
    private static final RowMapper<Invite> INVITE=(r,n)->new Invite(r.getInt("giveaway_id"),r.getString("instagram_user_id"),r.getString("invite_nonce"),r.getString("instagram_username"),r.getString("comment_id"),r.getString("dm_status"),r.getTimestamp("created_at").toInstant());

    public Optional<Binding> binding(int id){
        return jdbc.query("SELECT * FROM giveaway_instagram_campaigns WHERE giveaway_id=?",BINDING,id).stream().findFirst();
    }
    public Optional<Binding> bindingByMedia(String owner,String media){
        return jdbc.query("SELECT * FROM giveaway_instagram_campaigns WHERE owner_ig_id=? AND media_id=?",BINDING,owner,media).stream().findFirst();
    }
    public void bind(int id,String owner,String media,String mode){
        jdbc.update("INSERT INTO giveaway_instagram_campaigns(giveaway_id,owner_ig_id,media_id,mode) VALUES(?,?,?,?)",id,owner,media,mode);
    }
    public Optional<Invite> byUser(int id,String user){
        return jdbc.query("SELECT * FROM giveaway_instagram_invites WHERE giveaway_id=? AND instagram_user_id=?",INVITE,id,user).stream().findFirst();
    }
    public Optional<Invite> byHash(int id,byte[] hash){
        return jdbc.query("SELECT * FROM giveaway_instagram_invites WHERE giveaway_id=? AND token_hash=?",INVITE,id,hash).stream().findFirst();
    }
    public void issue(int id,String user,String nonce,byte[] hash,String username,String comment,String status){
        // A concurrent repeat comment does not rotate the link or enqueue another DM.
        jdbc.update("""
            INSERT INTO giveaway_instagram_invites(giveaway_id,instagram_user_id,invite_nonce,token_hash,instagram_username,comment_id,dm_status)
            VALUES (?,?,?,?,?,?,?)
            ON DUPLICATE KEY UPDATE invite_nonce=invite_nonce
            """,id,user,nonce,hash,username,comment,status);
    }
    public List<DeliveryCount> deliveryCounts(int id){
        return jdbc.query("SELECT dm_status,COUNT(*) FROM giveaway_instagram_invites WHERE giveaway_id=? GROUP BY dm_status",
            (r,n)->new DeliveryCount(r.getString(1),r.getLong(2)),id);
    }
    // DB-global gate (one professional account), not per app instance. Claim before network I/O.
    // A claimed message that crashes or times out is not automatically retried: the provider may
    // already have sent its one permitted private reply. Operator must reconcile UNKNOWN/SENDING.
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Optional<Invite> claim(String owner){
        jdbc.update("INSERT INTO giveaway_ig_rate_gate(owner_ig_id) VALUES(?) ON DUPLICATE KEY UPDATE owner_ig_id=owner_ig_id",owner);
        Boolean due=jdbc.queryForObject("SELECT (next_allowed_at<=CURRENT_TIMESTAMP(6)) FROM giveaway_ig_rate_gate WHERE owner_ig_id=? FOR UPDATE",Boolean.class,owner);
        if(!Boolean.TRUE.equals(due))return Optional.empty();
        var job=jdbc.query("""
            SELECT i.* FROM giveaway_instagram_invites i
              JOIN giveaway_instagram_campaigns c ON c.giveaway_id=i.giveaway_id
            WHERE c.owner_ig_id=? AND c.mode='LIVE' AND i.dm_status='QUEUED'
            ORDER BY i.created_at,i.giveaway_id,i.instagram_user_id
            LIMIT 1 FOR UPDATE SKIP LOCKED
            """,INVITE,owner).stream().findFirst();
        if(job.isEmpty())return job;
        Invite invite=job.get();
        jdbc.update("UPDATE giveaway_instagram_invites SET dm_status='SENDING',claimed_at=CURRENT_TIMESTAMP(6) WHERE giveaway_id=? AND instagram_user_id=?",
            invite.giveawayId(),invite.instagramUserId());
        // At most 600 attempts/hour here, below Meta's published cap. Other integrations also consume quota.
        jdbc.update("UPDATE giveaway_ig_rate_gate SET next_allowed_at=TIMESTAMPADD(SECOND,6,CURRENT_TIMESTAMP(6)) WHERE owner_ig_id=?",owner);
        return job;
    }
    public void finish(Invite i,String status){
        jdbc.update("UPDATE giveaway_instagram_invites SET dm_status=? WHERE giveaway_id=? AND instagram_user_id=? AND dm_status='SENDING'",
            status,i.giveawayId(),i.instagramUserId());
    }
}
