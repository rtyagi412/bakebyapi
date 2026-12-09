package com.techspree.bakebyapi.catalog.entity;

import com.techspree.bakebyapi.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** An allergen that products can contain. Read-only: rows come from seed migrations. */
@Entity
@Table(name = "allergens")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Allergen extends BaseEntity {

  @Column(name = "name", length = 100, nullable = false)
  private String name;

  @Column(name = "description", length = 500)
  private String description;
}
