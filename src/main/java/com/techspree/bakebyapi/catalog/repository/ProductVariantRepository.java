package com.techspree.bakebyapi.catalog.repository;

import com.techspree.bakebyapi.catalog.entity.ProductVariant;
import com.techspree.bakebyapi.common.persistence.BaseRepository;
import java.util.List;
import java.util.UUID;

public interface ProductVariantRepository extends BaseRepository<ProductVariant> {

  /** A product's active variants, cheapest first, then by name. Reads the FK, no join. */
  List<ProductVariant> findByProductIdAndActiveTrueOrderByPriceAscNameAsc(UUID productId);
}
