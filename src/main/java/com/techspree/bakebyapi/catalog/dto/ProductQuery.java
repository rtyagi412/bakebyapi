package com.techspree.bakebyapi.catalog.dto;

import com.techspree.bakebyapi.common.validation.SafeText;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Filters, sort order and paging for a product list. A null filter does not filter. */
public record ProductQuery(
    UUID categoryId,
    Boolean vegetarian,
    @Size(max = 150) @SafeText String search,
    ProductSort sort,
    int page,
    int size) {}
