package com.techspree.bakebyapi.common.dto;

/** Paging metadata for list responses. {@code number} is zero-based. */
public record PageInfo(int number, int size, long totalElements, int totalPages) {}
