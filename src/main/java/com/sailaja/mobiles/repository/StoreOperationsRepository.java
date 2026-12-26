package com.sailaja.mobiles.repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.Instant;
import java.time.LocalDate;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class StoreOperationsRepository {
    private final JdbcTemplate jdbc;
    public StoreOperationsRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record PhoneMatch(int productId, String productName, String brand,
        String specifications, BigDecimal price, int stockQuantity,
        String imageUrl, boolean demo, boolean priorityMatch) {}
    public record StockAlert(int productId, String productCode, String productName,
        String category, int stockQuantity) {}
    public record PickupProduct(int productId, String productName) {}
    public record RequestRow(long requestId, String reference, String requestType,
        String customerName, String phone, Integer productId, String productName,
        String deviceModel, String deviceCondition, String details, LocalDate visitDate,
        String status, String adminNote, Instant createdAt, Instant updatedAt) {}
    public record RequestPage(List<RequestRow> items, int page, int size,
        long totalElements, long totalPages) {}
    public record StockPage(List<StockAlert> items, int page, int size,
        long totalElements, long totalPages, int threshold) {}

    private static final RowMapper<RequestRow> REQUEST = (r,n) -> {
        Date date = r.getDate("visit_date");
        return new RequestRow(r.getLong("request_id"), r.getString("reference"),
            r.getString("request_type"), r.getString("customer_name"),
            r.getString("phone"), (Integer) r.getObject("product_id"),
            r.getString("product_name"), r.getString("device_model"),
            r.getString("device_condition"), r.getString("details"),
            date == null ? null : date.toLocalDate(), r.getString("status"),
            r.getString("admin_note"), r.getTimestamp("created_at").toInstant(),
            r.getTimestamp("updated_at").toInstant());
    };

    public List<PhoneMatch> findPhones(BigDecimal budget, String brand, String keyword, String q) {
        // Prefer actual stocked products; a keyword explicitly mentioned in the
        // catalogue is a match, NOT an independent benchmark or AI evaluation.
        String match = keyword.isEmpty() ? "TRUE" : "LOWER(specifications) LIKE ?";
        List<Object> args = new ArrayList<>();
        if (!keyword.isEmpty()) args.add("%" + keyword + "%");
        String sql = "SELECT product_id,product_name,brand,specifications,price," +
            "stock_quantity,image_url,is_demo, CASE WHEN " + match +
            " THEN TRUE ELSE FALSE END AS priority_match FROM products" +
            " WHERE is_active=TRUE AND category='MOBILE' AND stock_quantity>0 AND price<=?";
        args.add(budget);
        if (!"all".equals(brand)) {
            sql += " AND LOWER(TRIM(brand))=LOWER(?)";
            args.add(brand);
        }
        if (!q.isBlank()) {
            sql += " AND LOWER(CONCAT_WS(' ',product_name,product_code,brand)) LIKE ? ESCAPE '!'";
            args.add("%" + q.toLowerCase(java.util.Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_") + "%");
        }
        sql += " ORDER BY is_demo ASC, priority_match DESC, price ASC, product_id ASC LIMIT 12";
        return jdbc.query(sql, (r,n) -> new PhoneMatch(r.getInt("product_id"),
            r.getString("product_name"),r.getString("brand"),r.getString("specifications"),
            r.getBigDecimal("price"),r.getInt("stock_quantity"),r.getString("image_url"),
            r.getBoolean("is_demo"),r.getBoolean("priority_match")),args.toArray());
    }

    public List<String> brands() {
        return jdbc.queryForList("""
            SELECT DISTINCT TRIM(brand) FROM products
            WHERE is_active=TRUE AND category='MOBILE' AND stock_quantity>0
              AND TRIM(brand)<>''
            ORDER BY TRIM(brand)
            """, String.class);
    }

    public Optional<PickupProduct> availablePhone(int id) {
        return jdbc.query("""
            SELECT product_id,product_name FROM products
            WHERE product_id=? AND category='MOBILE' AND is_active=TRUE
              AND is_demo=FALSE AND stock_quantity>0
            """, (r,n) -> new PickupProduct(r.getInt(1),r.getString(2)),id).stream().findFirst();
    }

    public Optional<RequestRow> byReference(String reference) {
        return jdbc.query("SELECT * FROM store_service_requests WHERE reference=?",REQUEST,reference)
            .stream().findFirst();
    }

    public long recentCount(String phone, Instant since) {
        Long n=jdbc.queryForObject("SELECT COUNT(*) FROM store_service_requests WHERE phone=? AND created_at>=?",
            Long.class,phone,Timestamp.from(since));
        return n==null?0:n;
    }

    public void insert(String reference,String type,String name,String phone,Integer productId,
                       String productName,String model,String condition,String details,LocalDate date) {
        jdbc.update("""
            INSERT INTO store_service_requests
            (reference,request_type,customer_name,phone,product_id,product_name,
             device_model,device_condition,details,visit_date)
            VALUES (?,?,?,?,?,?,?,?,?,?)
            """,reference,type,name,phone,productId,productName,model,condition,details,
            date==null?null:Date.valueOf(date));
    }

    public Optional<RequestRow> lock(long id) {
        return jdbc.query("SELECT * FROM store_service_requests WHERE request_id=? FOR UPDATE",REQUEST,id)
            .stream().findFirst();
    }

    public Optional<RequestRow> byId(long id) {
        return jdbc.query("SELECT * FROM store_service_requests WHERE request_id=?",REQUEST,id)
            .stream().findFirst();
    }

    // Transactional conditional update: only one currently available unit can be held.
    public boolean holdPhone(int id) {
        return jdbc.update("""
            UPDATE products SET stock_quantity=stock_quantity-1
            WHERE product_id=? AND category='MOBILE' AND is_active=TRUE
              AND is_demo=FALSE AND stock_quantity>0
            """,id)==1;
    }

    public boolean releasePhone(int id) {
        return jdbc.update("UPDATE products SET stock_quantity=stock_quantity+1 WHERE product_id=?",
            id)==1;
    }

    public void updateStatus(long id,String status,String note) {
        jdbc.update("""
            UPDATE store_service_requests SET status=?,admin_note=?,
            updated_at=CURRENT_TIMESTAMP(6) WHERE request_id=?
            """,status,note,id);
    }

    public RequestPage listRequests(String type,String status,int page,int size) {
        String where=" WHERE 1=1";
        List<Object> args=new ArrayList<>();
        if(!"all".equals(type)){where+=" AND request_type=?";args.add(type);}
        if(!"all".equals(status)){where+=" AND status=?";args.add(status);}
        Long count=jdbc.queryForObject("SELECT COUNT(*) FROM store_service_requests"+where,Long.class,args.toArray());
        long total=count==null?0:count;
        long pages=total/size+(total%size==0?0:1);
        int actual=(int)Math.min(page,Math.max(0,pages-1));
        args.add(size);args.add((long)actual*size);
        var rows=jdbc.query("SELECT * FROM store_service_requests"+where+
            " ORDER BY request_id DESC LIMIT ? OFFSET ?",REQUEST,args.toArray());
        return new RequestPage(rows,actual,size,total,pages);
    }

    public StockPage lowStock(int threshold,int page,int size) {
        String where=" FROM products WHERE is_active=TRUE AND is_demo=FALSE AND stock_quantity<=?";
        Long count=jdbc.queryForObject("SELECT COUNT(*)"+where,Long.class,threshold);
        long total=count==null?0:count;
        long pages=total/size+(total%size==0?0:1);
        int actual=(int)Math.min(page,Math.max(0,pages-1));
        var items=jdbc.query("SELECT product_id,product_code,product_name,category,stock_quantity"+
            where+" ORDER BY stock_quantity ASC,product_id ASC LIMIT ? OFFSET ?",(r,n)->
            new StockAlert(r.getInt(1),r.getString(2),r.getString(3),r.getString(4),r.getInt(5)),
            threshold,size,(long)actual*size);
        return new StockPage(items,actual,size,total,pages,threshold);
    }
}
