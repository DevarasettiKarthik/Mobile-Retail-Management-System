package com.sailaja.mobiles.controller;

import com.sailaja.mobiles.model.Product;
import com.sailaja.mobiles.model.ProductRequest;
import com.sailaja.mobiles.service.ProductService;

import java.net.URI;
import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/products")
@ConditionalOnProperty(
        name = "app.local-crud.enabled",
        havingValue = "true"
)
public class AdminProductController {

    private final ProductService service;

    public AdminProductController(ProductService service) {
        this.service = service;
    }

    // READ: get all products
    @GetMapping
    public List<Product> getAllProducts() {
        return service.getAllProducts();
    }

    // READ: get product by ID
    @GetMapping("/{id}")
    public ResponseEntity<Product> getProductById(
            @PathVariable("id") int id) {

        return ResponseEntity.of(
                service.getAnyProductById(id));
    }

    // CREATE: add a new product
    @PostMapping
    public ResponseEntity<Product> addProduct(
            @RequestBody ProductRequest request) {

        Product product = service.addProduct(request);

        return ResponseEntity.created(
                URI.create("/api/admin/products/" +
                        product.productId())
        ).body(product);
    }

    // UPDATE: edit a product
    @PutMapping("/{id}")
    public ResponseEntity<Product> updateProduct(
            @PathVariable("id") int id,
            @RequestBody ProductRequest request) {

        Product product = service.updateProduct(id, request);

        return ResponseEntity.ok(product);
    }

    // DELETE: hide a product
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> hideProduct(
            @PathVariable("id") int id) {

        if (service.hideProduct(id)) {
            return ResponseEntity.noContent().build();
        }

        return ResponseEntity.notFound().build();
    }
}