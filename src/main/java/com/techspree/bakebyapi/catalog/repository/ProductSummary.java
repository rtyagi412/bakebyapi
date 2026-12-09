package com.techspree.bakebyapi.catalog.repository;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A visible product with its category and from-price, the lowest price among its active variants.
 * Query projection, not an API DTO.
 */
public record ProductSummary(
    UUID id,
    String name,
    String slug,
    String description,
    String imageUrl,
    boolean vegetarian,
    UUID categoryId,
    String categoryName,
    String categorySlug,
    BigDecimal fromPrice) {}
