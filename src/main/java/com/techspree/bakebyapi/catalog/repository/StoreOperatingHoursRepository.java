package com.techspree.bakebyapi.catalog.repository;

import com.techspree.bakebyapi.catalog.entity.StoreOperatingHours;
import com.techspree.bakebyapi.common.persistence.BaseRepository;
import java.util.List;
import java.util.UUID;

public interface StoreOperatingHoursRepository extends BaseRepository<StoreOperatingHours> {

  /** A store's opening-hours rows in ISO day order (Monday first). Reads the FK, no join. */
  List<StoreOperatingHours> findByStoreIdOrderByDayOfWeek(UUID storeId);
}
