package com.techspree.bakebyapi.catalog.dto;

import java.util.UUID;

/** A store as the public API shows it. {@code addressLine2} is {@code null} when absent. */
public record StoreResponse(
    UUID id,
    String name,
    String code,
    String addressLine1,
    String addressLine2,
    String city,
    String state,
    String pincode,
    String phone) {}
