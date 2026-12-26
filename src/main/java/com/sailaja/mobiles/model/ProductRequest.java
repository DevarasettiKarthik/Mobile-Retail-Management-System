
package com.sailaja.mobiles.model;

import java.math.BigDecimal;

public record ProductRequest(
        String productCode,
        String productName,
        String brand,
        String category,
        String specifications,
        BigDecimal price,
        Integer stockQuantity,
        String imageUrl,
        Boolean active,
        Boolean demo
) {}
