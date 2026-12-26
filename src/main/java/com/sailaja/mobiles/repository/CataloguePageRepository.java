package com.sailaja.mobiles.repository;

import com.sailaja.mobiles.model.Product;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Repository
public class CataloguePageRepository {

    private final JdbcTemplate jdbc;

    public CataloguePageRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final String COLUMNS =
            "product_id, product_code, product_name, brand, " +
                    "category, specifications, price, stock_quantity, " +
                    "image_url, is_active, is_demo";

    private static final RowMapper<Product> MAPPER =
            (rs, n) -> new Product(
                    rs.getInt("product_id"),
                    rs.getString("product_code"),
                    rs.getString("product_name"),
                    rs.getString("brand"),
                    rs.getString("category"),
                    rs.getString("specifications"),
                    rs.getBigDecimal("price"),
                    rs.getInt("stock_quantity"),
                    rs.getString("image_url"),
                    rs.getBoolean("is_active"),
                    rs.getBoolean("is_demo")
            );

    private static final Set<String> CATEGORIES = Set.of(
            "MOBILE",
            "KEYPAD",
            "TELEVISION",
            "CHARGER",
            "CABLE",
            "EARPHONE",
            "EARBUDS",
            "NECKBAND",
            "SCREEN_PROTECTOR",
            "POUCH",
            "POWER_BANK",
            "MEMORY_CARD",
            "SMARTWATCH",
            "ACCESSORY",
            "SPEAKER",
            "SOUNDBAR"
    );

    private static final Map<String, List<String>> GROUPS =
            Map.of(
                    "charging", List.of("CHARGER", "CABLE"),
                    "earphones", List.of(
                            "EARPHONE", "EARBUDS", "NECKBAND"),
                    "protection", List.of(
                            "SCREEN_PROTECTOR", "POUCH"),
                    "other", List.of(
                            "POWER_BANK", "MEMORY_CARD",
                            "SMARTWATCH", "ACCESSORY"),
                    "sound", List.of("SPEAKER", "SOUNDBAR")
            );

    public record Page(
            List<Product> items,
            int page,
            int size,
            long totalElements,
            long totalPages
    ) {}

    public record Summary(
            long total,
            long active,
            long outOfStock,
            long hidden
    ) {}

    public record AdminPage(
            Page catalogue,
            Summary summary
    ) {}

    @Transactional(readOnly = true)
    public Page publicPage(
            String q,
            String category,
            String brand,
            BigDecimal maxPrice,
            String sort,
            int page,
            int size) {

        return queryPage(
                false, q, category, brand,
                maxPrice, sort, "active", page, size
        );
    }

    @Transactional(readOnly = true)
    public AdminPage adminPage(
            String q,
            String category,
            String visibility,
            int page,
            int size) {

        Page result = queryPage(
                true, q, category, "all",
                null, "default", visibility, page, size
        );

        Summary summary = jdbc.queryForObject("""
                SELECT COUNT(*) AS total,
                COALESCE(SUM(CASE
                    WHEN is_active = TRUE
                    THEN 1 ELSE 0 END), 0) AS active,
                COALESCE(SUM(CASE
                    WHEN is_active = TRUE
                    AND stock_quantity = 0
                    THEN 1 ELSE 0 END), 0) AS out_of_stock,
                COALESCE(SUM(CASE
                    WHEN is_active = FALSE
                    THEN 1 ELSE 0 END), 0) AS hidden
                FROM products
                """, (rs, n) -> new Summary(
                rs.getLong("total"),
                rs.getLong("active"),
                rs.getLong("out_of_stock"),
                rs.getLong("hidden")
        ));

        return new AdminPage(result, summary);
    }

    public List<String> publicBrands() {

        return jdbc.queryForList("""
                SELECT DISTINCT TRIM(brand)
                FROM products
                WHERE is_active = TRUE
                AND TRIM(brand) <> ''
                ORDER BY TRIM(brand)
                """, String.class);
    }

    private Page queryPage(
            boolean admin,
            String q,
            String category,
            String brand,
            BigDecimal maxPrice,
            String sort,
            String visibility,
            int page,
            int size) {

        if (q.length() > 150 ||
                brand.length() > 50 ||
                page < 0 ||
                page > 1000000 ||
                size < 1 ||
                size > 100 ||
                (maxPrice != null &&
                        maxPrice.signum() < 0)) {

            throw badRequest(
                    "Invalid catalogue filter or page");
        }

        StringBuilder where =
                new StringBuilder(" WHERE 1=1");

        List<Object> args = new ArrayList<>();

        if (!admin || "active".equals(visibility)) {

            where.append(" AND is_active = TRUE");

        } else if ("hidden".equals(visibility)) {

            where.append(" AND is_active = FALSE");

        } else if (!"all".equals(visibility)) {

            throw badRequest("Invalid visibility");
        }

        if (!"all".equals(category)) {

            List<String> group = GROUPS.get(category);

            if (group != null) {

                where.append(" AND category IN (")
                        .append(String.join(",",
                                java.util.Collections.nCopies(
                                        group.size(), "?")))
                        .append(")");

                args.addAll(group);

            } else if (CATEGORIES.contains(category)) {

                where.append(" AND category = ?");
                args.add(category);

            } else {

                throw badRequest("Invalid category");
            }
        }

        if (!"all".equals(brand)) {

            where.append(
                    " AND LOWER(TRIM(brand)) = ?");

            args.add(
                    brand.trim().toLowerCase(Locale.ROOT));
        }

        if (maxPrice != null) {

            where.append(" AND price <= ?");
            args.add(maxPrice);
        }

        for (String word :
                q.strip()
                        .toLowerCase(Locale.ROOT)
                        .split("\\s+")) {

            if (word.isEmpty()) {
                continue;
            }

            where.append("""
                AND LOWER(CONCAT_WS(' ',
                    product_name,
                    brand,
                    product_code,
                    specifications,
                    category,
                    CASE category
                        WHEN 'MOBILE'
                            THEN 'smartphone mobile phone'
                        WHEN 'KEYPAD'
                            THEN 'keypad phone feature phone'
                        WHEN 'TELEVISION'
                            THEN 'tv televisions'
                        WHEN 'SCREEN_PROTECTOR'
                            THEN 'screen guard tempered glass'
                        WHEN 'POUCH'
                            THEN 'case cover pouch'
                        WHEN 'POWER_BANK'
                            THEN 'power bank'
                        ELSE category
                    END
                )) LIKE ? ESCAPE '!'
                """);

            args.add(
                    "%" + word
                            .replace("!", "!!")
                            .replace("%", "!%")
                            .replace("_", "!_")
                            + "%"
            );
        }

        String order = switch (sort) {

            case "default" ->
                    "product_id DESC";

            case "asc" ->
                    "price ASC, product_id DESC";

            case "desc" ->
                    "price DESC, product_id DESC";

            case "name" ->
                    "product_name ASC, product_id DESC";

            default ->
                    throw badRequest("Invalid sort");
        };

        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM products" + where,
                Long.class,
                args.toArray()
        );

        long total = count == null ? 0 : count;

        long pages = total / size +
                (total % size == 0 ? 0 : 1);

        int actualPage = (int) Math.min(
                page, Math.max(0, pages - 1));

        List<Object> pageArgs = new ArrayList<>(args);

        pageArgs.add(size);
        pageArgs.add((long) actualPage * size);

        List<Product> items = jdbc.query(
                "SELECT " + COLUMNS +
                        " FROM products" + where +
                        " ORDER BY " + order +
                        " LIMIT ? OFFSET ?",
                MAPPER,
                pageArgs.toArray()
        );

        return new Page(
                items, actualPage, size, total, pages
        );
    }

    private ResponseStatusException badRequest(
            String message) {

        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST, message);
    }
}