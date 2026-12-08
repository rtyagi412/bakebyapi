package com.techspree.bakebyapi.catalog.repository;

import com.techspree.bakebyapi.catalog.entity.Category;
import com.techspree.bakebyapi.common.persistence.BaseRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends BaseRepository<Category> {

  /** Active categories, ordered by display order then name. */
  List<Category> findByActiveTrueOrderByDisplayOrderAscNameAsc();

  /** The category with this id if it is active; empty for an unknown or inactive category. */
  Optional<Category> findByIdAndActiveTrue(UUID id);
}
