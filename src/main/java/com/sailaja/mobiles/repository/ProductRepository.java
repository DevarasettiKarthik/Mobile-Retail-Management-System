package com.sailaja.mobiles.repository;

import com.sailaja.mobiles.model.Product;
import com.sailaja.mobiles.model.ProductRequest;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class ProductRepository {

    private final JdbcTemplate jdbcTemplate;

    public ProductRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final RowMapper<Product> PRODUCT_MAPPER =
            (rs, rowNum) -> new Product(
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

    public List<Product> findAllActive() {
        return jdbcTemplate.query(
                "SELECT * FROM products WHERE is_active = TRUE ORDER BY product_id",
                PRODUCT_MAPPER
        );
    }

    public Optional<Product> findActiveById(int id) {
        return jdbcTemplate.query(
                "SELECT * FROM products WHERE product_id = ? AND is_active = TRUE",
                PRODUCT_MAPPER,
                id
        ).stream().findFirst();
    }

    public List<Product> findAll() {
        return jdbcTemplate.query(
                "SELECT * FROM products ORDER BY product_id",
                PRODUCT_MAPPER
        );
    }

    public Optional<Product> findById(int id) {
        return jdbcTemplate.query(
                "SELECT * FROM products WHERE product_id = ?",
                PRODUCT_MAPPER,
                id
        ).stream().findFirst();
    }

    public Optional<Product> findByCode(String code) {
        return jdbcTemplate.query(
                "SELECT * FROM products WHERE product_code = ?",
                PRODUCT_MAPPER,
                code
        ).stream().findFirst();
    }

    public int insert(ProductRequest product) {
        return jdbcTemplate.update("""
            INSERT INTO products
            (product_code, product_name, brand, category,
             specifications, price, stock_quantity, image_url,
             is_active, is_demo)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
                product.productCode(),
                product.productName(),
                product.brand(),
                product.category(),
                product.specifications(),
                product.price(),
                product.stockQuantity(),
                product.imageUrl(),
                product.active(),
                product.demo()
        );
    }

    public int update(int id, ProductRequest product) {
        return jdbcTemplate.update("""
            UPDATE products SET
                product_code = ?, product_name = ?,
                brand = ?, category = ?,
                specifications = ?, price = ?,
                stock_quantity = ?, image_url = ?,
                is_active = ?, is_demo = ?
            WHERE product_id = ?
            """,
                product.productCode(),
                product.productName(),
                product.brand(),
                product.category(),
                product.specifications(),
                product.price(),
                product.stockQuantity(),
                product.imageUrl(),
                product.active(),
                product.demo(),
                id
        );
    }

    public int hide(int id) {
        return jdbcTemplate.update(
                "UPDATE products SET is_active = FALSE WHERE product_id = ?",
                id
        );
    }
}