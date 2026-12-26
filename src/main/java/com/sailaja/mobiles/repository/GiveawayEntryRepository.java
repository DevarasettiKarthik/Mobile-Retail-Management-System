package com.sailaja.mobiles.repository;

import com.sailaja.mobiles.model.Giveaway;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class GiveawayEntryRepository {
    private final JdbcTemplate jdbc;
    public GiveawayEntryRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record Entry(long entryId, String entryCode, String fullName, String email, Instant registeredAt, boolean verified, String instagramUserId, String instagramUsername) {}
    public record Winner(String entryCode, String fullName, String email, long eligibleCount, Instant drawnAt, String instagramUserId, String instagramUsername, String commentId) {}
    public record EntryPage(List<Entry> items, int page, long totalElements, long totalPages) {}

    private static final RowMapper<Giveaway> CAMPAIGN = (rs,n) -> new Giveaway(
        rs.getInt("giveaway_id"), rs.getString("title"), rs.getString("prize"),
        rs.getString("description"), rs.getString("participation_instructions"),
        rs.getString("image_url"), rs.getDate("start_date").toLocalDate(),
        rs.getDate("end_date").toLocalDate(), rs.getString("status"), rs.getString("winner_announcement"));

    private static final RowMapper<Entry> ENTRY = (rs,n) -> new Entry(
        rs.getLong("entry_id"), rs.getString("entry_code"), rs.getString("full_name"),
        rs.getString("email"), rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("email_verified_at") != null, rs.getString("instagram_user_id"), rs.getString("instagram_username"));

    public Optional<Giveaway> campaign(int id) {
        return jdbc.query("SELECT * FROM giveaways WHERE giveaway_id = ?", CAMPAIGN, id).stream().findFirst();
    }

    // Shared row lock allows concurrent registrations, but prevents draw/edit racing with them.
    // MySQL 8 syntax; always call inside a transaction.
    public Optional<Giveaway> lockForEntry(int id) {
        return jdbc.query("SELECT * FROM giveaways WHERE giveaway_id = ? FOR SHARE", CAMPAIGN, id).stream().findFirst();
    }

    public Optional<Giveaway> lockForDraw(int id) {
        return jdbc.query("SELECT * FROM giveaways WHERE giveaway_id = ? FOR UPDATE", CAMPAIGN, id).stream().findFirst();
    }

    public void add(int id, String code, String name, String email, String instagramUserId) {
        jdbc.update("""
            INSERT INTO giveaway_entries(giveaway_id, entry_code, full_name, email, instagram_user_id,
                verification_generation, verification_requests, verification_requested_at, verification_next_attempt_at)
            VALUES (?,?,?,?,?,1,1,CURRENT_TIMESTAMP(6),CURRENT_TIMESTAMP(6))
            """, id, code, name, email, instagramUserId);
    }

    public long count(int id) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM giveaway_entries WHERE giveaway_id = ?", Long.class, id);
        return n == null ? 0 : n;
    }

    public long countVerified(int id) {
        Long n=jdbc.queryForObject("SELECT COUNT(*) FROM giveaway_entries WHERE giveaway_id=? AND email_verified_at IS NOT NULL",Long.class,id);
        return n==null?0:n;
    }

    public long countEligible(int id) {
        Long n=jdbc.queryForObject("SELECT COUNT(*) FROM giveaway_entries WHERE giveaway_id=? AND email_verified_at IS NOT NULL AND instagram_user_id IS NOT NULL",Long.class,id);
        return n==null?0:n;
    }
    public long countLinked(int id) {
        Long n=jdbc.queryForObject("SELECT COUNT(*) FROM giveaway_entries WHERE giveaway_id=? AND instagram_user_id IS NOT NULL",Long.class,id);
        return n==null?0:n;
    }

    public EntryPage page(int id, int requestedPage, int size) {
        long total = count(id);
        long pages = total / size + (total % size == 0 ? 0 : 1);
        int actual = (int) Math.min(requestedPage, Math.max(0, pages - 1));
        List<Entry> entries = jdbc.query("""
            SELECT e.entry_id,e.entry_code,e.full_name,e.email,e.created_at,e.email_verified_at,e.instagram_user_id,i.instagram_username
              FROM giveaway_entries e LEFT JOIN giveaway_instagram_invites i
              ON i.giveaway_id=e.giveaway_id AND i.instagram_user_id=e.instagram_user_id
              WHERE e.giveaway_id=?
              ORDER BY e.entry_id DESC LIMIT ? OFFSET ?
            """, ENTRY, id, size, (long)actual * size);
        return new EntryPage(entries, actual, total, pages);
    }

    public Entry atOffset(int id, long offset) {
        return jdbc.queryForObject("""
            SELECT e.entry_id,e.entry_code,e.full_name,e.email,e.created_at,e.email_verified_at,e.instagram_user_id,i.instagram_username
              FROM giveaway_entries e JOIN giveaway_instagram_invites i
              ON i.giveaway_id=e.giveaway_id AND i.instagram_user_id=e.instagram_user_id
              WHERE e.giveaway_id=? AND e.email_verified_at IS NOT NULL
              ORDER BY e.entry_id LIMIT 1 OFFSET ?
            """, ENTRY, id, offset);
    }

    public Optional<Winner> winner(int id) {
        return jdbc.query("""
             SELECT e.entry_code,e.full_name,e.email,d.eligible_count,d.drawn_at,e.instagram_user_id,i.instagram_username,i.comment_id
             FROM giveaway_draws d JOIN giveaway_entries e
             ON e.giveaway_id = d.giveaway_id AND e.entry_id = d.entry_id
             LEFT JOIN giveaway_instagram_invites i ON i.giveaway_id=e.giveaway_id AND i.instagram_user_id=e.instagram_user_id
             WHERE d.giveaway_id = ?
             """, (rs,n) -> new Winner(rs.getString("entry_code"), rs.getString("full_name"),
                 rs.getString("email"), rs.getLong("eligible_count"), rs.getTimestamp("drawn_at").toInstant(),rs.getString("instagram_user_id"),rs.getString("instagram_username"),rs.getString("comment_id")),
             id).stream().findFirst();
    }

    public void recordWinner(int id, Entry entry, long count) {
        jdbc.update("INSERT INTO giveaway_draws(giveaway_id, entry_id, eligible_count) VALUES (?,?,?)",
            id, entry.entryId(), count);
        // Only an anonymous entry reference is published on the homepage.
        jdbc.update("UPDATE giveaways SET status = 'COMPLETED', winner_announcement = ? WHERE giveaway_id = ?",
            "Winning entry reference: " + entry.entryCode(), id);
    }
}
