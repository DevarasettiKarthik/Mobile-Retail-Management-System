package com.sailaja.mobiles.repository;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Read-only search of actual, visible, in-stock shop inventory. */
@Repository
public class ProductFinderRepository {
    private final JdbcTemplate jdbc;
    public ProductFinderRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}

    public record Match(int productId,String code,String productName,String brand,String category,
        String specifications,BigDecimal price,int stockQuantity,String imageUrl,boolean priorityMatch) {}
    public record Page(List<Match> items,int page,int size,long totalElements,long totalPages) {}
    private static final String REAL=" FROM products p WHERE p.is_active=TRUE AND p.is_demo=FALSE AND p.stock_quantity>0";
    private String categoryClause(List<String> categories){
        return " AND p.category IN ("+String.join(",",Collections.nCopies(categories.size(),"?"))+")";
    }
    private String pattern(String text){return "%"+text.toLowerCase(Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_")+"%";}

    public List<String> brands(List<String> categories){
        return jdbc.queryForList("SELECT DISTINCT TRIM(p.brand)"+REAL+categoryClause(categories)+
            " AND p.brand IS NOT NULL AND TRIM(p.brand)<>'' ORDER BY TRIM(p.brand)",String.class,categories.toArray());
    }

    public Page find(List<String> categories,BigDecimal budget,String brand,String query,String priority,int page,int size){
        String where=REAL+categoryClause(categories)+" AND p.price<=?";
        List<Object> args=new ArrayList<>(categories);
        args.add(budget);
        if(!brand.isBlank()){where+=" AND LOWER(TRIM(p.brand))=LOWER(?)";args.add(brand);}
        if(!query.isBlank()){where+=" AND LOWER(CONCAT_WS(' ',p.product_name,p.product_code,p.brand,p.specifications)) LIKE ? ESCAPE '!'";args.add(pattern(query));}
        Long count=jdbc.queryForObject("SELECT COUNT(*)"+where,Long.class,args.toArray());
        long total=count==null?0:count;
        String priorityMatch=priority.isEmpty()?"TRUE":"CASE WHEN LOWER(COALESCE(p.specifications,'')) LIKE ? ESCAPE '!' THEN TRUE ELSE FALSE END";
        List<Object> rowArgs=new ArrayList<>();
        if(!priority.isEmpty())rowArgs.add(pattern(priority));
        rowArgs.addAll(args);rowArgs.add(size);rowArgs.add((long)page*size);
        List<Match> items=jdbc.query(
            "SELECT p.product_id,p.product_code,p.product_name,p.brand,p.category,p.specifications,p.price,p.stock_quantity,p.image_url,"+
            priorityMatch+" AS priority_match"+where+" ORDER BY priority_match DESC,p.price ASC,p.product_id ASC LIMIT ? OFFSET ?",
            (r,n)->new Match(r.getInt("product_id"),r.getString("product_code"),r.getString("product_name"),r.getString("brand"),
                r.getString("category"),r.getString("specifications"),r.getBigDecimal("price"),r.getInt("stock_quantity"),r.getString("image_url"),r.getBoolean("priority_match")),
            rowArgs.toArray());
        return new Page(items,page,size,total,(total+size-1)/size);
    }
}
