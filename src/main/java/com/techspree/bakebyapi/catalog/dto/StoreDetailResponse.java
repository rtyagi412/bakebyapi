package com.techspree.bakebyapi.catalog.dto;

import java.util.List;
import java.util.UUID;

/**
 * One store as the public API shows it, with its opening hours for all 7 days, Monday to Sunday.
 * {@code addressLine2} is {@code null} when absent.
 */
public record StoreDetailResponse(
    UUID id,
    String name,
    String code,
    String addressLine1,
    String addressLine2,
    String city,
    String state,
    String pincode,
    String phone,
    List<OpeningHoursResponse> openingHours) {}
