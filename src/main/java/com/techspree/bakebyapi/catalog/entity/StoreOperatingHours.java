package com.techspree.bakebyapi.catalog.entity;

import com.techspree.bakebyapi.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * One day of a store's weekly opening hours. {@code dayOfWeek} is ISO 8601 (1 = Monday ... 7 =
 * Sunday). A closed day has {@code closed == true} and null times. Read-only: rows come from seed
 * migrations.
 */
@Entity
@Table(name = "store_operating_hours")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoreOperatingHours extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "store_id", nullable = false)
  private Store store;

  @Column(name = "day_of_week", nullable = false)
  private short dayOfWeek;

  @Column(name = "opening_time")
  private LocalTime openingTime;

  @Column(name = "closing_time")
  private LocalTime closingTime;

  @Column(name = "is_closed", nullable = false)
  private boolean closed;
}
