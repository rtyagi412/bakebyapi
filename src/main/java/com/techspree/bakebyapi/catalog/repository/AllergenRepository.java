package com.techspree.bakebyapi.catalog.repository;

import com.techspree.bakebyapi.catalog.entity.Allergen;
import com.techspree.bakebyapi.common.persistence.BaseRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AllergenRepository extends BaseRepository<Allergen> {

  /** The allergens recorded for a product, by name. */
  @Query(
      "select a from ProductAllergen pa join pa.allergen a"
          + " where pa.product.id = :productId order by a.name")
  List<Allergen> findByProductId(@Param("productId") UUID productId);
}
