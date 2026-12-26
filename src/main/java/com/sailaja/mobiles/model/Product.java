
package com.sailaja.mobiles.model;

import java.math.BigDecimal;

public record Product(
        int productId,
        String productCode,
        String productName,
        String brand,
        String category,
        String specifications,
        BigDecimal price,
        int stockQuantity,
        String imageUrl,
        boolean active,
        boolean demo
) {}
