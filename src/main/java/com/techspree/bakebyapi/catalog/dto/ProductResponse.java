package com.techspree.bakebyapi.catalog.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductResponse(
    UUID id,
    String name,
    String slug,
    String description,
    String imageUrl,
    boolean vegetarian,
    ProductCategoryResponse category,
    BigDecimal fromPrice) {}
