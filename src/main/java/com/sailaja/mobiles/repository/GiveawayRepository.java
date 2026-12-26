package com.sailaja.mobiles.repository;

import com.sailaja.mobiles.model.Giveaway;
import com.sailaja.mobiles.model.GiveawayRequest;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class GiveawayRepository {

    private final JdbcTemplate jdbcTemplate;

    public GiveawayRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final RowMapper<Giveaway> GIVEAWAY_MAPPER =
            (rs, rowNum) -> new Giveaway(
                    rs.getInt("giveaway_id"),
                    rs.getString("title"),
                    rs.getString("prize"),
                    rs.getString("description"),
                    rs.getString("participation_instructions"),
                    rs.getString("image_url"),
                    rs.getDate("start_date").toLocalDate(),
                    rs.getDate("end_date").toLocalDate(),
                    rs.getString("status"),
                    rs.getString("winner_announcement")
            );

    // Admin: read all giveaways.
    public List<Giveaway> findAll() {
        return jdbcTemplate.query(
                "SELECT * FROM giveaways ORDER BY giveaway_id DESC",
                GIVEAWAY_MAPPER
        );
    }

    // Customer: read current published giveaways and completed announcements.
    public List<Giveaway> findPublic(LocalDate today) {
        Date date = Date.valueOf(today);

        return jdbcTemplate.query("""
                SELECT giveaway_id, title, prize, description,
                       participation_instructions, image_url,
                       start_date, end_date, status,
                       CASE WHEN status = 'COMPLETED'
                            THEN winner_announcement
                            ELSE NULL END AS winner_announcement
                FROM giveaways
                WHERE (
                    status = 'PUBLISHED'
                    AND start_date <= ?
                    AND end_date >= ?
                ) OR (
                    status = 'COMPLETED'
                    AND end_date <= ?
                    AND winner_announcement IS NOT NULL
                    AND TRIM(winner_announcement) <> ''
                )
                ORDER BY giveaway_id DESC
                """,
                GIVEAWAY_MAPPER, date, date, date
        );
    }

    // Find a giveaway by its ID.
    public Optional<Giveaway> findById(int id) {
        return jdbcTemplate.query(
                "SELECT * FROM giveaways WHERE giveaway_id = ?",
                GIVEAWAY_MAPPER,
                id
        ).stream().findFirst();
    }

    // Acquire the same campaign-row lock used by the registration and draw service.
    public Optional<Giveaway> findByIdForUpdate(int id) {
        return jdbcTemplate.query(
                "SELECT * FROM giveaways WHERE giveaway_id = ? FOR UPDATE",
                GIVEAWAY_MAPPER, id).stream().findFirst();
    }

    public boolean hasEntries(int id) {
        Long n = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM giveaway_entries WHERE giveaway_id = ?", Long.class, id);
        return n != null && n > 0;
    }

    public boolean hasVerifiedEntries(int id) {
        Long n=jdbcTemplate.queryForObject("SELECT COUNT(*) FROM giveaway_entries WHERE giveaway_id=? AND email_verified_at IS NOT NULL AND instagram_user_id IS NOT NULL",Long.class,id);
        return n!=null && n>0;
    }

    public boolean hasDraw(int id) {
        Long n = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM giveaway_draws WHERE giveaway_id = ?", Long.class, id);
        return n != null && n > 0;
    }

    // Create a new giveaway as a draft.
    public int insert(GiveawayRequest request) {

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO giveaways
                        (title, prize, description,
                         participation_instructions, image_url,
                         start_date, end_date, status)
                    VALUES (?, ?, ?, ?, ?, ?, ?, 'DRAFT')
                    """,
                    Statement.RETURN_GENERATED_KEYS
            );

            ps.setString(1, request.title());
            ps.setString(2, request.prize());
            ps.setString(3, request.description());
            ps.setString(4, request.participationInstructions());
            ps.setString(5, request.imageUrl());
            ps.setDate(6, Date.valueOf(request.startDate()));
            ps.setDate(7, Date.valueOf(request.endDate()));

            return ps;

        }, keyHolder);

        Number generatedId = keyHolder.getKey();

        if (generatedId == null) {
            throw new IllegalStateException("Giveaway ID was not generated");
        }

        return generatedId.intValue();
    }

    // Update an existing giveaway.
    public int update(int id, GiveawayRequest request) {

        return jdbcTemplate.update("""
                UPDATE giveaways
                SET title = ?,
                    prize = ?,
                    description = ?,
                    participation_instructions = ?,
                    image_url = ?,
                    start_date = ?,
                    end_date = ?,
                    status = ?,
                    winner_announcement = ?
                WHERE giveaway_id = ?
                """,
                request.title(),
                request.prize(),
                request.description(),
                request.participationInstructions(),
                request.imageUrl(),
                Date.valueOf(request.startDate()),
                Date.valueOf(request.endDate()),
                request.status(),
                request.winnerAnnouncement(),
                id
        );
    }

    // Hide a giveaway without deleting its database record.
    public int makeDraft(int id) {
        return jdbcTemplate.update("""
                UPDATE giveaways
                SET status = 'DRAFT' 
                WHERE giveaway_id = ?
                """,
                id
        );
    }
}
