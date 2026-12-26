
package com.sailaja.mobiles.controller;

import com.sailaja.mobiles.model.Product;
import com.sailaja.mobiles.service.ProductService;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController
{
    private final ProductService service;

    public ProductController(ProductService service)
    {
        this.service = service;
    }

    @GetMapping
    public List<Product> getProducts()
    {
        return service.getProducts();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Product> getProductById(
            @PathVariable("id") int id
    )
    {
        return ResponseEntity.of(
                service.getProductById(id)
        );
    }
}
