package com.techspree.bakebyapi.catalog.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ProductDetailResponse(
    UUID id,
    String name,
    String slug,
    String description,
    String imageUrl,
    boolean vegetarian,
    ProductCategoryResponse category,
    BigDecimal fromPrice,
    List<ProductVariantResponse> variants,
    List<AllergenResponse> allergens) {}
