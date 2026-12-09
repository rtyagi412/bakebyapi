package com.techspree.bakebyapi.catalog.entity;

import com.techspree.bakebyapi.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A bakery product in one category. Read-only: rows come from seed migrations. */
@Entity
@Table(name = "products")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "category_id", nullable = false)
  private Category category;

  @Column(name = "name", length = 150, nullable = false)
  private String name;

  @Column(name = "slug", length = 180, nullable = false)
  private String slug;

  @Column(name = "description", length = 1000)
  private String description;

  @Column(name = "image_url", length = 500)
  private String imageUrl;

  @Column(name = "is_vegetarian", nullable = false)
  private boolean vegetarian;

  @Column(name = "is_active", nullable = false)
  private boolean active;
}
