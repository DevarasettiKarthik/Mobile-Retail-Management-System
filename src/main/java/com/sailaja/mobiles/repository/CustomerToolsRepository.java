package com.sailaja.mobiles.repository;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class CustomerToolsRepository {
    private final JdbcTemplate jdbc;
    public CustomerToolsRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }

    public record CatalogueItem(int productId,String code,String productName,String brand,
            String category,String specifications,BigDecimal price,int stockQuantity,String imageUrl) {}
    public record Accessory(CatalogueItem product,String note,boolean enabled) {}
    public record ExchangeValue(String model,String condition,BigDecimal lowValue,BigDecimal highValue,boolean enabled) {}
    public record Tracking(String requestType,String status) {}
    private static final String COLS="p.product_id,p.product_code,p.product_name,p.brand,p.category,p.specifications,p.price,p.stock_quantity,p.image_url";
    private static final String PHONE="p.category IN ('MOBILE','KEYPAD')";
    private static final String ACCESSORY="p.category IN ('ACCESSORY','CHARGER','CABLE','EARPHONE','EARBUDS','NECKBAND','SCREEN_PROTECTOR','POUCH','POWER_BANK','MEMORY_CARD','SMARTWATCH','SPEAKER','SOUNDBAR')";
    private static final RowMapper<CatalogueItem> PRODUCT=(r,n)->new CatalogueItem(r.getInt("product_id"),r.getString("product_code"),r.getString("product_name"),r.getString("brand"),r.getString("category"),r.getString("specifications"),r.getBigDecimal("price"),r.getInt("stock_quantity"),r.getString("image_url"));
    private static final RowMapper<ExchangeValue> EXCHANGE=(r,n)->new ExchangeValue(r.getString("model_name"),r.getString("device_condition"),r.getBigDecimal("low_value"),r.getBigDecimal("high_value"),r.getBoolean("enabled"));
    private String pattern(String s){return "%"+s.toLowerCase(Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_")+"%";}

    public List<CatalogueItem> catalogue(String kind,String q){
        String where=switch(kind){case "phone"->" AND "+PHONE;case "accessory"->" AND "+ACCESSORY;default->"";};
        return jdbc.query("SELECT "+COLS+" FROM products p WHERE p.is_active=TRUE AND p.is_demo=FALSE"+where+
            " AND LOWER(CONCAT_WS(' ',p.product_name,p.product_code,p.brand)) LIKE ? ESCAPE '!' ORDER BY p.product_name,p.product_id LIMIT 50",PRODUCT,pattern(q));
    }
    public List<CatalogueItem> wishlist(List<Integer> ids){
        if(ids.isEmpty())return List.of();
        return jdbc.query("SELECT "+COLS+" FROM products p WHERE p.is_active=TRUE AND p.is_demo=FALSE AND p.product_id IN ("+
            String.join(",",Collections.nCopies(ids.size(),"?"))+")",PRODUCT,ids.toArray());
    }
    public boolean validProduct(int id,boolean phone){
        Long count=jdbc.queryForObject("SELECT COUNT(*) FROM products p WHERE p.product_id=? AND p.is_active=TRUE AND p.is_demo=FALSE AND "+(phone?PHONE:ACCESSORY),Long.class,id);
        return count!=null&&count==1;
    }
    public boolean mappingExists(int phone,int accessory){
        Long count=jdbc.queryForObject("SELECT COUNT(*) FROM store_accessory_compatibility WHERE phone_id=? AND accessory_id=?",Long.class,phone,accessory);return count!=null&&count==1;
    }
    public List<Accessory> accessories(int phone,boolean admin){
        String active=admin?"":" AND c.enabled=TRUE AND p.is_active=TRUE AND p.is_demo=FALSE AND p.stock_quantity>0 AND "+ACCESSORY+
             " AND EXISTS (SELECT 1 FROM products ph WHERE ph.product_id=c.phone_id AND ph.is_active=TRUE AND ph.is_demo=FALSE AND ph.category IN ('MOBILE','KEYPAD'))";
        return jdbc.query("SELECT "+COLS+",c.compatibility_note,c.enabled FROM store_accessory_compatibility c JOIN products p ON p.product_id=c.accessory_id WHERE c.phone_id=?"+active+
            " ORDER BY p.product_name,p.product_id LIMIT 100",(r,n)->new Accessory(PRODUCT.mapRow(r,n),r.getString("compatibility_note"),r.getBoolean("enabled")),phone);
    }
    public long mappingCount(int phone){Long count=jdbc.queryForObject("SELECT COUNT(*) FROM store_accessory_compatibility WHERE phone_id=?",Long.class,phone);return count==null?0:count;}
    public void setMapping(int phone,int accessory,String note,boolean enabled){
        jdbc.update("""
            INSERT INTO store_accessory_compatibility(phone_id,accessory_id,compatibility_note,enabled)
            VALUES(?,?,?,?) ON DUPLICATE KEY UPDATE compatibility_note=?,enabled=?
            """,phone,accessory,note,enabled,note,enabled);
    }
    public List<ExchangeValue> exchange(String q,String condition,boolean admin){
        String sql="SELECT model_name,device_condition,low_value,high_value,enabled FROM store_exchange_values WHERE LOWER(model_name) LIKE ? ESCAPE '!'";
        List<Object> args=new ArrayList<>();args.add(pattern(q));
        if(!admin)sql+=" AND enabled=TRUE";
        if(!"all".equals(condition)){sql+=" AND device_condition=?";args.add(condition);}
        sql+=" ORDER BY model_name,device_condition LIMIT 50";
        return jdbc.query(sql,EXCHANGE,args.toArray());
    }
    public void setExchange(String key,String model,String condition,BigDecimal low,BigDecimal high,boolean enabled){
        jdbc.update("""
            INSERT INTO store_exchange_values(model_key,model_name,device_condition,low_value,high_value,enabled)
            VALUES(?,?,?,?,?,?) ON DUPLICATE KEY UPDATE model_name=?,low_value=?,high_value=?,enabled=?
            """,key,model,condition,low,high,enabled,model,low,high,enabled);
    }
    // Deliberately return only the two fields safe to show to a bearer of the private reference.
    public Optional<Tracking> tracking(String reference){
        return jdbc.query("SELECT request_type,status FROM store_service_requests WHERE reference=?",(r,n)->new Tracking(r.getString(1),r.getString(2)),reference).stream().findFirst();
    }
}
