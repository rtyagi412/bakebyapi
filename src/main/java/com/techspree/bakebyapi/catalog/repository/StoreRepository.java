package com.techspree.bakebyapi.catalog.repository;

import com.techspree.bakebyapi.catalog.entity.Store;
import com.techspree.bakebyapi.common.persistence.BaseRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface StoreRepository extends BaseRepository<Store> {

  Page<Store> findByActiveTrue(Pageable pageable);
}
