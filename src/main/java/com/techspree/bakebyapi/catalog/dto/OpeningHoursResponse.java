package com.techspree.bakebyapi.catalog.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * One day of a store's opening hours. Times are the store's local time as {@code HH:mm}; both are
 * {@code null} when {@code closed} is {@code true}.
 */
public record OpeningHoursResponse(
    DayOfWeek dayOfWeek,
    boolean closed,
    @JsonFormat(pattern = "HH:mm") LocalTime opensAt,
    @JsonFormat(pattern = "HH:mm") LocalTime closesAt) {}
