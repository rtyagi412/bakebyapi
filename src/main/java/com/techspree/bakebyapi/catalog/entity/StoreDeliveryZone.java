package com.techspree.bakebyapi.catalog.entity;

import com.techspree.bakebyapi.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * A pincode a store delivers to, with its delivery fee and minimum order amount (INR). Read-only:
 * rows come from seed migrations.
 */
@Entity
@Table(name = "store_delivery_zones")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoreDeliveryZone extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "store_id", nullable = false)
  private Store store;

  @Column(name = "pincode", nullable = false, length = 6)
  private String pincode;

  @Column(name = "delivery_fee", nullable = false, precision = 10, scale = 2)
  private BigDecimal deliveryFee;

  @Column(name = "minimum_order_amount", nullable = false, precision = 10, scale = 2)
  private BigDecimal minimumOrderAmount;

  @Column(name = "is_active", nullable = false)
  private boolean active;
}
