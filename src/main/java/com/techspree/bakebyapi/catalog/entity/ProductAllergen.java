package com.techspree.bakebyapi.catalog.entity;

import com.techspree.bakebyapi.common.persistence.BaseEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** An allergen recorded for a product. Read-only: rows come from seed migrations. */
@Entity
@Table(name = "product_allergens")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductAllergen extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "product_id", nullable = false)
  private Product product;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "allergen_id", nullable = false)
  private Allergen allergen;
}
