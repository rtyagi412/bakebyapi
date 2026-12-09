package com.techspree.bakebyapi.catalog.dto;

/** The sort orders a product list accepts. Only these values reach the service. */
public enum ProductSort {
  NAME_ASC("name,asc"),
  NAME_DESC("name,desc"),
  PRICE_ASC("price,asc"),
  PRICE_DESC("price,desc");

  private final String value;

  ProductSort(String value) {
    this.value = value;
  }

  public String getValue() {
    return value;
  }

  /** Converts a request value such as {@code price,asc}; the value must already be validated. */
  public static ProductSort fromValue(String value) {
    for (ProductSort sort : values()) {
      if (sort.value.equals(value)) {
        return sort;
      }
    }
    throw new IllegalArgumentException("Unsupported product sort");
  }
}
