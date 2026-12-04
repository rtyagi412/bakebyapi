package com.techspree.bakebyapi.catalog.entity;

import com.techspree.bakebyapi.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "stores")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Store extends BaseEntity {

  @Column(name = "name", length = 150, nullable = false)
  private String name;

  @Column(name = "code", length = 30, nullable = false)
  private String code;

  @Column(name = "address_line_1", length = 255, nullable = false)
  private String addressLine1;

  @Column(name = "address_line_2", length = 255)
  private String addressLine2;

  @Column(name = "city", length = 100, nullable = false)
  private String city;

  @Column(name = "state", length = 100, nullable = false)
  private String state;

  @Column(name = "pincode", length = 10, nullable = false)
  private String pincode;

  @Column(name = "phone", length = 20, nullable = false)
  private String phone;

  @Column(name = "is_active", nullable = false)
  private boolean active;
}
