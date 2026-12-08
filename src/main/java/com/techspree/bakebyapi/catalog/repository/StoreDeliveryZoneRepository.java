package com.techspree.bakebyapi.catalog.repository;

import com.techspree.bakebyapi.catalog.entity.StoreDeliveryZone;
import com.techspree.bakebyapi.common.persistence.BaseRepository;
import java.util.Optional;
import java.util.UUID;

public interface StoreDeliveryZoneRepository extends BaseRepository<StoreDeliveryZone> {

  /**
   * The active zone of an active store for a pincode; empty for an unknown or inactive store, an
   * unserved pincode or an inactive zone.
   */
  Optional<StoreDeliveryZone> findByStoreIdAndPincodeAndActiveTrueAndStoreActiveTrue(
      UUID storeId, String pincode);
}
