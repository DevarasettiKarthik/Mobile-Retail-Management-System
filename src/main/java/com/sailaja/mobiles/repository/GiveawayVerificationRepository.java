package com.sailaja.mobiles.repository;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** A durable, bounded mail queue stored on each entry. No raw verification token in MySQL. */
@Repository
public class GiveawayVerificationRepository {
    private final JdbcTemplate jdbc;
    public GiveawayVerificationRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record MailJob(long entryId, int giveawayId, String entryCode, String email,
                          int generation, int attempts, String lease) {}
    public record TokenEntry(long entryId, int giveawayId, String entryCode) {}

    public Optional<TokenEntry> byTokenHash(byte[] hash) {
        return jdbc.query("""
                SELECT entry_id,giveaway_id,entry_code FROM giveaway_entries
                WHERE verification_token_hash=? AND email_verified_at IS NULL AND instagram_user_id IS NOT NULL
                    AND verification_expires_at > CURRENT_TIMESTAMP(6)
                """, (rs,n)->new TokenEntry(rs.getLong(1),rs.getInt(2),rs.getString(3)),hash)
            .stream().findFirst();
    }

    public int markVerified(long id, byte[] hash) {
        return jdbc.update("""
                UPDATE giveaway_entries SET email_verified_at=CURRENT_TIMESTAMP(6),
                    verification_token_hash=NULL, verification_expires_at=NULL,
                    verification_next_attempt_at=NULL, verification_lease=NULL
                WHERE entry_id=? AND verification_token_hash=? AND email_verified_at IS NULL AND instagram_user_id IS NOT NULL
                    AND verification_expires_at > CURRENT_TIMESTAMP(6)
                """,id,hash);
    }

    // Caller holds the shared campaign lock. A resend never changes the original name/email.
    public int requestResend(int campaignId, String email,String instagramUserId) {
        return jdbc.update("""
                UPDATE giveaway_entries SET verification_generation=verification_generation+1,
                    verification_requests=verification_requests+1,
                    verification_requested_at=CURRENT_TIMESTAMP(6),
                    verification_next_attempt_at=CURRENT_TIMESTAMP(6),
                    verification_attempts=0,verification_lease=NULL,
                    verification_token_hash=NULL,verification_expires_at=NULL
                WHERE giveaway_id=? AND email=? AND instagram_user_id=? AND email_verified_at IS NULL
                  AND verification_requests<5
                  AND (verification_requested_at IS NULL OR
                       verification_requested_at <= TIMESTAMPADD(MINUTE,-5,CURRENT_TIMESTAMP(6)))
                  AND (verification_lease IS NULL OR
                       verification_next_attempt_at <= CURRENT_TIMESTAMP(6))
                """,campaignId,email,instagramUserId);
    }

    // The transaction ends BEFORE contacting SMTP. Multiple workers may safely claim different rows.
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Optional<MailJob> claim(Function<MailJob,byte[]> hashForJob) {
        Optional<MailJob> selected=jdbc.query("""
                SELECT entry_id,giveaway_id,entry_code,email,verification_generation,verification_attempts
                FROM giveaway_entries
                WHERE email_verified_at IS NULL AND instagram_user_id IS NOT NULL AND verification_next_attempt_at <= CURRENT_TIMESTAMP(6)
                  AND verification_attempts<5 AND verification_generation>0
                ORDER BY verification_next_attempt_at, entry_id
                LIMIT 1 FOR UPDATE SKIP LOCKED
                """,(rs,n)->new MailJob(rs.getLong(1),rs.getInt(2),rs.getString(3),rs.getString(4),
                        rs.getInt(5),rs.getInt(6)+1,UUID.randomUUID().toString())).stream().findFirst();
        if(selected.isEmpty()) return selected;
        MailJob job=selected.get();
        jdbc.update("""
                UPDATE giveaway_entries SET verification_attempts=?,verification_lease=?,
                  verification_next_attempt_at=TIMESTAMPADD(MINUTE,2,CURRENT_TIMESTAMP(6)),
                  verification_token_hash=?,
                  verification_expires_at=COALESCE(verification_expires_at,
                      TIMESTAMPADD(HOUR,24,CURRENT_TIMESTAMP(6)))
                WHERE entry_id=?
                """,job.attempts(),job.lease(),hashForJob.apply(job),job.entryId());
        return selected;
    }

    public void finished(MailJob job) {
        jdbc.update("""
                UPDATE giveaway_entries SET verification_next_attempt_at=NULL,verification_lease=NULL
                WHERE entry_id=? AND verification_lease=?
                """,job.entryId(),job.lease());
    }

    // Retrying after an uncertain SMTP result reuses the same generation/token.
    public void retry(MailJob job) {
        if(job.attempts()>=5) { finished(job); return; }
        int seconds=Math.min(300,15 << job.attempts());
        jdbc.update("""
                UPDATE giveaway_entries SET
                   verification_next_attempt_at=TIMESTAMPADD(SECOND,?,CURRENT_TIMESTAMP(6)),
                   verification_lease=NULL
                WHERE entry_id=? AND verification_lease=?
                """,seconds,job.entryId(),job.lease());
    }
}
