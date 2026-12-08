package com.techspree.bakebyapi.catalog.dto;

import java.math.BigDecimal;

/** A store's delivery terms for one pincode; amounts are in INR. */
public record DeliveryZoneResponse(
    String pincode, BigDecimal deliveryFee, BigDecimal minimumOrderAmount) {}
