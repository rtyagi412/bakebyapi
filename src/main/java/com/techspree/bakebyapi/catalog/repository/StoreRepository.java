package com.techspree.bakebyapi.catalog.repository;

import com.techspree.bakebyapi.catalog.entity.Store;
import com.techspree.bakebyapi.common.persistence.BaseRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreRepository extends BaseRepository<Store> {

  Page<Store> findByActiveTrue(Pageable pageable);

  /** The store with this id if it is active; empty for an unknown or inactive store. */
  Optional<Store> findByIdAndActiveTrue(UUID id);

  /** True only for an active store. */
  boolean existsByIdAndActiveTrue(UUID id);

  /**
   * Active stores with an active delivery zone for the pincode, ordered by name then code. The
   * order is in the SQL, so callers must pass an unsorted {@link Pageable}.
   */
  @Query(
      value =
          "SELECT s.* FROM stores s WHERE s.is_active AND EXISTS (SELECT 1 FROM"
              + " store_delivery_zones z WHERE z.store_id = s.id AND z.pincode = :pincode AND"
              + " z.is_active) ORDER BY s.name, s.code",
      countQuery =
          "SELECT count(*) FROM stores s WHERE s.is_active AND EXISTS (SELECT 1 FROM"
              + " store_delivery_zones z WHERE z.store_id = s.id AND z.pincode = :pincode AND"
              + " z.is_active)",
      nativeQuery = true)
  Page<Store> findActiveDeliveringTo(@Param("pincode") String pincode, Pageable pageable);
}
