package com.sailaja.mobiles.service;

import com.sailaja.mobiles.model.Product;
import com.sailaja.mobiles.model.ProductRequest;
import com.sailaja.mobiles.repository.ProductRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductService {

    private final ProductRepository repository;


    // All supported product categories

    private static final Set<String> VALID_CATEGORIES = Set.of(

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
            "SPEAKER",
            "SOUNDBAR",
            "ACCESSORY"

    );


    // Constructor Injection

    public ProductService(ProductRepository repository) {
        this.repository = repository;
    }


    // ================= CUSTOMER OPERATIONS =================


    // Display all visible products

    public List<Product> getProducts() {
        return repository.findAllActive();
    }


    // Display a visible product using its ID

    public Optional<Product> getProductById(int id) {
        return repository.findActiveById(id);
    }


    // ================= ADMIN OPERATIONS =================


    // Display all products, including hidden products

    public List<Product> getAllProducts() {
        return repository.findAll();
    }


    // Get any product using its ID

    public Optional<Product> getAnyProductById(int id) {
        return repository.findById(id);
    }


    // Add a new product

    @Transactional
    public Product addProduct(ProductRequest product) {

        validate(product);

        try {

            repository.insert(product);

        } catch (DuplicateKeyException e) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product code already exists"
            );

        }

        return repository.findByCode(product.productCode())
                .orElseThrow();

    }


    // Update an existing product

    @Transactional
    public Product updateProduct(int id, ProductRequest product) {

        validate(product);

        if (repository.findById(id).isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Product not found"
            );

        }

        try {

            repository.update(id, product);

        } catch (DuplicateKeyException e) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product code already exists"
            );

        }

        return repository.findById(id)
                .orElseThrow();

    }


    // Hide a product without deleting it

    @Transactional
    public boolean hideProduct(int id) {

        if (repository.findById(id).isEmpty()) {
            return false;
        }

        repository.hide(id);

        return true;

    }


    // ================= PRODUCT VALIDATION =================

    private void validate(ProductRequest product) {


        // Check whether product details are available

        if (product == null) {

            throw badRequest("Product details are required");

        }


        // Validate text fields

        checkText(product.productCode(), 30, "Product code");

        checkText(product.productName(), 100, "Product name");

        checkText(product.brand(), 50, "Brand");

        checkText(product.category(), 20, "Category");

        checkText(product.specifications(), 255, "Specifications");

        checkText(product.imageUrl(), 255, "Image URL");


        // Validate all 16 product categories

        if (!VALID_CATEGORIES.contains(product.category())) {

            throw badRequest("Invalid product category");

        }


        // Validate product price

        BigDecimal price = product.price();

        if (price == null
                || price.signum() < 0
                || price.compareTo(
                new BigDecimal("99999999.99")
        ) > 0
                || price.stripTrailingZeros().scale() > 2) {

            throw badRequest("Invalid price");

        }


        // Validate stock quantity

        if (product.stockQuantity() == null
                || product.stockQuantity() < 0) {

            throw badRequest(
                    "Stock quantity cannot be negative or missing"
            );

        }


        // Validate product image path

        if (!product.imageUrl().matches(
                "(?:\\./)?IMAGES/[A-Za-z0-9][A-Za-z0-9._-]*\\.(?i:jpg|jpeg|png|webp)"
        ) || product.imageUrl().contains("..")) {

            throw badRequest(
                    "Use a valid image path such as ./IMAGES/samsung.jpg"
            );

        }


        // Validate visibility and demo status

        if (product.active() == null || product.demo() == null) {

            throw badRequest(
                    "Active and demo status are required"
            );

        }

    }


    // Validate a text field

    private void checkText(
            String value,
            int maxLength,
            String field
    ) {

        if (value == null
                || value.isBlank()
                || value.length() > maxLength) {

            throw badRequest(
                    field + " is invalid or missing"
            );

        }

    }


    // Return HTTP 400 for invalid data

    private ResponseStatusException badRequest(String message) {

        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                message
        );

    }

}