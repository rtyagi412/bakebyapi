package com.techspree.bakebyapi.catalog.dto;

import java.util.UUID;

/** A category of baked goods; {@code description} and {@code imageUrl} may be null. */
public record CategoryResponse(
    UUID id, String name, String slug, String description, String imageUrl) {}
